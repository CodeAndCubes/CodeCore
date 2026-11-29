package com.mrleonardos.codecore.internal.text;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import org.junit.jupiter.api.Test;

class TextsTest {

    @Test
    void theRecipientLanguageHoldsOnlyInsideItsWork() {
        String inside = Texts.within("ru_RU", () -> Texts.current()
            .find("texttest.message.one", "старт")
            .orElse(""));

        assertEquals("Дом старт поставлен", inside);
        assertEquals(Texts.DEFAULT_LANGUAGE, Texts.current()
            .language());
    }

    @Test
    void nestedRecipientsRestoreTheOuterOne() {
        String outer = Texts.within("ru_RU", () -> {
            Texts.within("en_US", () -> {});
            return Texts.current()
                .language();
        });

        assertEquals("ru_RU", outer);
    }

    @Test
    void theChosenLanguageWins() {
        Texts texts = new Texts("ru_RU");

        assertEquals(
            "Дом старт поставлен",
            texts.find("texttest.message.one", "старт")
                .orElse(""));
    }

    @Test
    void aLineWithoutATranslationStaysEnglish() {
        Texts texts = new Texts("ru_RU");

        assertEquals(
            "This line has no translation",
            texts.find("texttest.message.only_english")
                .orElse(""));
    }

    @Test
    void numberSlotsTakeNumbers() {
        Texts texts = new Texts("ru_RU");

        assertEquals(
            "Домов: 3 из 5",
            texts.find("texttest.message.count", Integer.valueOf(3), Integer.valueOf(5))
                .orElse(""));
    }

    @Test
    void numberedSlotsKeepTheirOrder() {
        Texts texts = new Texts(Texts.DEFAULT_LANGUAGE);

        assertEquals(
            "house belongs to Steve",
            texts.find("texttest.message.order", "Steve", "house")
                .orElse(""));
    }

    @Test
    void aDoubledPercentBecomesOne() {
        Texts texts = new Texts(Texts.DEFAULT_LANGUAGE);

        assertEquals(
            "Full by 100%",
            texts.find("texttest.message.percent")
                .orElse(""));
    }

    @Test
    void aMissingArgumentLeavesTheLineAsItIs() {
        Texts texts = new Texts(Texts.DEFAULT_LANGUAGE);

        assertEquals(
            "Home %s is set",
            texts.find("texttest.message.one")
                .orElse(""));
    }

    @Test
    void anUnknownKeyIsLeftToTheCaller() {
        Texts texts = new Texts(Texts.DEFAULT_LANGUAGE);

        assertFalse(
            texts.find("texttest.message.absent")
                .isPresent());
        assertFalse(
            texts.find("nosuchmod.message.one")
                .isPresent(),
            "мода нет на сервере, файла нет, ключа нет");
        assertFalse(
            texts.find("keywithoutamod")
                .isPresent(),
            "по ключу без первого звена искать нечего");
    }

    @Test
    void theCaseOfTheLanguageNameDoesNotMatter() {
        assertEquals("ru_RU", new Texts("RU_ru").language());
        assertEquals("ru_RU", new Texts(" ru_ru ").language());
        assertEquals(Texts.DEFAULT_LANGUAGE, new Texts("").language());
        assertEquals(Texts.DEFAULT_LANGUAGE, new Texts(null).language());
    }

    @Test
    void eachRecipientGetsItsOwnTables() {
        assertEquals(
            "Подставлять нечего",
            Texts.within("ru_RU", () -> Texts.current()
                .find("texttest.message.plain")
                .orElse("")));

        assertEquals(
            "Nothing to fill in",
            Texts.current()
                .find("texttest.message.plain")
                .orElse(""),
            "строка для другого получателя не подмешивает русскую таблицу в английскую");
    }
}
