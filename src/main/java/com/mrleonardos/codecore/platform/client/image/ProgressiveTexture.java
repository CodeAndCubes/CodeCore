package com.mrleonardos.codecore.platform.client.image;

import java.nio.IntBuffer;

import net.minecraft.client.renderer.GLAllocation;

import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;

/**
 * Большая текстура, заливаемая по частям.
 *
 * <p>
 * Картинка в пару тысяч пикселей стороной занимает в памяти десятки мегабайт, и одна команда заливки
 * отнимает заметную часть кадра. Здесь за один шаг уезжает не больше полумегапикселя, и сколько шагов
 * осталось, спрашивает {@link #uploadProgress()}.
 *
 * <p>
 * Мипмапы считаются на процессоре и заливаются той же цепочкой: без них уменьшенная картинка
 * перестраивается из пикселей первого уровня и мерцает. Заливать можно только из главного потока
 * клиента, контекст OpenGL принадлежит ему.
 */
public final class ProgressiveTexture {

    private static final int UPLOAD_PIXELS_PER_STEP = 512 * 1024;

    private final int[][] levels;
    private final int baseWidth;
    private final int baseHeight;
    private final boolean smooth;
    private final long totalPixels;

    private int textureId = -1;
    private int uploadLevel;
    private int uploadRow;
    private long uploadedPixels;
    private boolean complete;
    private boolean disposed;

    public ProgressiveTexture(int[] pixels, int width, int height, boolean smooth) {
        this(ImageMipmaps.chain(pixels, width, height), width, height, smooth);
    }

    /**
     * Текстура с готовой цепочкой уровней: {@code levels[0]} это исходные пиксели, дальше половинные
     * уровни. Одноуровневая цепочка подходит атласу кадров анимации: мипмапы усредняли бы соседние кадры
     * в один мусор.
     *
     * @throws IllegalArgumentException если уровней нет или длина уровня не сходится с половинным делением
     *                                  сторон
     */
    public ProgressiveTexture(int[][] levels, int width, int height, boolean smooth) {
        if (levels.length == 0) {
            throw new IllegalArgumentException("Texture needs at least one level");
        }
        long counted = 0L;
        for (int level = 0; level < levels.length; level++) {
            int levelPixels = ImageMipmaps.width(level, width) * ImageMipmaps.height(level, height);
            if (levels[level].length != levelPixels) {
                throw new IllegalArgumentException(
                    "Level " + level + " holds " + levels[level].length + " pixels instead of " + levelPixels);
            }
            counted += levelPixels;
        }
        this.levels = levels;
        this.baseWidth = width;
        this.baseHeight = height;
        this.smooth = smooth;
        this.totalPixels = Math.max(1L, counted);
    }

    /**
     * Залить очередную порцию. Звать из главного потока клиента, пока {@link #isReady()} не станет истинным.
     *
     * @throws IllegalStateException если текстура уже освобождена
     */
    public void uploadStep() {
        if (disposed) {
            throw new IllegalStateException("Texture is disposed, create a new one for another upload");
        }
        if (complete) {
            return;
        }
        if (textureId == -1) {
            allocate();
        }
        int budget = UPLOAD_PIXELS_PER_STEP;
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, textureId);
        while (budget > 0 && uploadLevel < levels.length) {
            int width = ImageMipmaps.width(uploadLevel, baseWidth);
            int height = ImageMipmaps.height(uploadLevel, baseHeight);
            int rows = Math.max(1, Math.min(height - uploadRow, budget / Math.max(1, width)));
            uploadRows(uploadLevel, uploadRow, rows, width);
            budget -= rows * width;
            uploadedPixels += (long) rows * width;
            uploadRow += rows;
            if (uploadRow >= height) {
                uploadLevel++;
                uploadRow = 0;
            }
        }
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, 0);
        if (uploadLevel >= levels.length) {
            complete = true;
            for (int level = 0; level < levels.length; level++) {
                levels[level] = null;
            }
        }
    }

    /**
     * Подключить текстуру. Осмысленно после первого {@link #uploadStep()}: до него текстуры у видеокарты
     * ещё нет.
     *
     * @throws IllegalStateException если заливка ещё не начиналась или текстура уже освобождена
     */
    public void bind() {
        if (textureId == -1) {
            throw new IllegalStateException("Texture is not uploaded yet, call uploadStep first");
        }
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, textureId);
    }

    /** Отпустить текстуру: видеокарта её забывает. После этого заливать снова нельзя, заводится новая. */
    public void dispose() {
        if (textureId != -1) {
            GL11.glDeleteTextures(textureId);
            textureId = -1;
        }
        disposed = true;
        complete = false;
        uploadedPixels = 0L;
        uploadLevel = 0;
        uploadRow = 0;
    }

    public boolean isReady() {
        return complete;
    }

    /** Какая доля пикселей уже уехала в видеокарту. */
    public float uploadProgress() {
        return complete ? 1.0F : (float) ((double) uploadedPixels / totalPixels);
    }

    private void allocate() {
        textureId = GL11.glGenTextures();
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, textureId);
        boolean mipmapped = levels.length > 1;
        int magFilter = smooth ? GL11.GL_LINEAR : GL11.GL_NEAREST;
        int minFilter = mipmapped ? (smooth ? GL11.GL_LINEAR_MIPMAP_LINEAR : GL11.GL_NEAREST_MIPMAP_LINEAR) : magFilter;
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, minFilter);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, magFilter);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL12.GL_CLAMP_TO_EDGE);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL12.GL_CLAMP_TO_EDGE);
        if (mipmapped) {
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL12.GL_TEXTURE_MAX_LEVEL, levels.length - 1);
            GL11.glTexParameterf(GL11.GL_TEXTURE_2D, GL12.GL_TEXTURE_MIN_LOD, 0.0F);
            GL11.glTexParameterf(GL11.GL_TEXTURE_2D, GL12.GL_TEXTURE_MAX_LOD, levels.length - 1);
        }
        for (int level = 0; level < levels.length; level++) {
            GL11.glTexImage2D(
                GL11.GL_TEXTURE_2D,
                level,
                GL11.GL_RGBA,
                ImageMipmaps.width(level, baseWidth),
                ImageMipmaps.height(level, baseHeight),
                0,
                GL12.GL_BGRA,
                GL12.GL_UNSIGNED_INT_8_8_8_8_REV,
                (IntBuffer) null);
        }
    }

    private void uploadRows(int level, int row, int rows, int width) {
        int[] pixels = levels[level];
        if (pixels == null) {
            return;
        }
        IntBuffer buffer = GLAllocation.createDirectIntBuffer(rows * width);
        buffer.put(pixels, row * width, rows * width);
        buffer.flip();
        GL11.glTexSubImage2D(
            GL11.GL_TEXTURE_2D,
            level,
            0,
            row,
            width,
            rows,
            GL12.GL_BGRA,
            GL12.GL_UNSIGNED_INT_8_8_8_8_REV,
            buffer);
    }
}
