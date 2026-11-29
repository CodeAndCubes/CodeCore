package com.mrleonardos.codecore.internal.text;

import net.minecraft.util.ChatComponentText;
import net.minecraft.util.IChatComponent;

public final class LocalizedLine extends ChatComponentText {

    private static final Object[] NONE = new Object[0];

    private final String translationKey;
    private final Object[] arguments;

    public LocalizedLine(String translationKey, Object[] arguments, String text) {
        super(text);
        this.translationKey = translationKey;
        this.arguments = arguments == null ? NONE : arguments.clone();
    }

    public IChatComponent in(String language) {
        String text = Texts.of(language)
            .find(translationKey, arguments)
            .orElse(getUnformattedTextForChat());
        ChatComponentText localized = new ChatComponentText(text);
        localized.setChatStyle(getChatStyle().createShallowCopy());
        return localized;
    }

    @Override
    public ChatComponentText createCopy() {
        LocalizedLine copy = new LocalizedLine(translationKey, arguments, getUnformattedTextForChat());
        copy.setChatStyle(getChatStyle().createShallowCopy());
        for (Object sibling : getSiblings()) {
            copy.appendSibling(((IChatComponent) sibling).createCopy());
        }
        return copy;
    }
}
