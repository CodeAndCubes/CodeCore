package com.mrleonardos.codecore.internal.text;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.minecraft.util.ChatComponentText;
import net.minecraft.util.IChatComponent;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.mrleonardos.codecore.platform.ServerTexts;

class ChatLanguagesTest {

    private static final String BACK = "codecore.present.pages.back";

    @Test
    @DisplayName("строка с ключом переводится на язык получателя, общий компонент рассылки не меняется")
    void lineFollowsRecipientLanguage() {
        IChatComponent shared = new ChatComponentText("> ").appendSibling(ServerTexts.line(BACK));

        IChatComponent russian = ChatLanguages.localize(shared, "ru_RU");
        IChatComponent english = ChatLanguages.localize(shared, "en_US");

        assertEquals("> Назад", russian.getUnformattedText());
        assertEquals(
            "> " + Texts.of("en_US")
                .find(BACK)
                .orElse(""),
            english.getUnformattedText());
        assertEquals(english.getUnformattedText(), shared.getUnformattedText());
    }

    @Test
    @DisplayName("пакет без строк с ключом не трогается")
    void plainChatIsLeftAlone() {
        assertFalse(ChatLanguages.mentions(new ChatComponentText("hello").appendText(" world")));
        assertTrue(ChatLanguages.mentions(new ChatComponentText("a").appendSibling(ServerTexts.line(BACK))));
    }

    @Test
    @DisplayName("ключ ищется на языке получателя команды и в строке на потом")
    void formatInsideRecipientWork() {
        String inside = Texts.within("ru_RU", () -> ServerTexts.format(BACK));

        assertEquals("Назад", inside);
        assertEquals(
            "Назад",
            ((LocalizedLine) ServerTexts.line(BACK)).in("ru_RU")
                .getUnformattedText());
    }
}
