package com.mrleonardos.codecore;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.mrleonardos.codesides.gate.PackageGate;

class ListenerVisibilityTest {

    @Test
    @DisplayName("классы со слушателями событий объявлены публично")
    void eventListenersArePublic() throws IOException {
        List<String> hidden = PackageGate.of(CodeCoreMod.class, "net/minecraft")
            .hiddenListeners();

        assertTrue(hidden.isEmpty(), () -> "классы с @SubscribeEvent обязаны быть public: " + hidden);
    }
}
