package com.mrleonardos.codecore.platform;

import java.lang.reflect.Field;
import java.util.function.Supplier;

import net.minecraft.command.ICommandSender;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.util.IChatComponent;
import net.minecraft.util.StatCollector;

import com.mrleonardos.codecore.internal.text.LocalizedLine;
import com.mrleonardos.codecore.internal.text.Texts;

import cpw.mods.fml.relauncher.ReflectionHelper;

/**
 * Готовая строка вместо ключа перевода, на языке игры того, кому она уходит.
 *
 * <p>
 * Серверный мод раздаётся только серверу, поэтому его файла перевода на клиенте нет, и
 * {@link net.minecraft.util.ChatComponentTranslation} доехал бы до игрока строкой
 * {@code codeessentials.message.kit_saved}. Строку собирает сервер, а язык берёт из настроек клиента,
 * которые клиент шлёт при входе и при каждой смене языка. Во время команды игрока строки собираются на
 * его языке; сообщение из {@link #line} переводится заново перед отправкой в канал каждого игрока.
 * Без получателя (консоль, лог) строка английская.
 *
 * <p>
 * Ключа нет ни в одном файле линейки, спрашивается таблица самой игры: ванильные ключи и то, что чужой
 * мод завёл в рантайме, лежат там. Нет и там, показывается сам ключ, как это делает игра.
 */
public final class ServerTexts {

    private static final Field LANGUAGE = ReflectionHelper
        .findField(EntityPlayerMP.class, "translator", "field_71148_cg");

    private ServerTexts() {}

    /** Строка по ключу на языке текущего получателя. */
    public static String format(String translationKey, Object... arguments) {
        return Texts.current()
            .find(translationKey, arguments)
            .orElseGet(() -> game(translationKey, arguments));
    }

    public static String formatFor(EntityPlayerMP player, String translationKey, Object... arguments) {
        return Texts.within(languageOf(player), () -> format(translationKey, arguments));
    }

    /** Сообщение чата: текст подставится на языке каждого игрока, которому оно уйдёт. */
    public static IChatComponent line(String translationKey, Object... arguments) {
        return new LocalizedLine(translationKey, arguments, format(translationKey, arguments));
    }

    public static <T> T as(ICommandSender sender, Supplier<T> work) {
        return sender instanceof EntityPlayerMP ? Texts.within(languageOf((EntityPlayerMP) sender), work)
            : Texts.within(Texts.DEFAULT_LANGUAGE, work);
    }

    public static String languageOf(EntityPlayerMP player) {
        try {
            Object language = LANGUAGE.get(player);
            return language instanceof String ? (String) language : Texts.DEFAULT_LANGUAGE;
        } catch (IllegalAccessException unreachable) {
            return Texts.DEFAULT_LANGUAGE;
        }
    }

    private static String game(String translationKey, Object... arguments) {
        return arguments == null || arguments.length == 0 ? StatCollector.translateToLocal(translationKey)
            : StatCollector.translateToLocalFormatted(translationKey, arguments);
    }
}
