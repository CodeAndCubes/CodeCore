package com.mrleonardos.codecore;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.net.URISyntaxException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Arrays;
import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.mrleonardos.codecore.api.CodeApi;
import com.mrleonardos.codesides.gate.PackageGate;

/**
 * Нейтральные пакеты api достаются обеим сторонам.
 *
 * <p>
 * Серверный jar режется по метке {@code @ClientSide} на package-info, поэтому нейтральный пакет обязан
 * обходиться без пометки и без ссылок на клиентские пакеты: иначе серверному потребителю не хватило бы
 * классов. Заголовки картинок и http-чтение нужны серверам линейки не меньше клиента.
 */
class NeutralApiTest {

    private static final String IMAGE = "com/mrleonardos/codecore/api/image";
    private static final String HTTP = "com/mrleonardos/codecore/api/http";
    private static final String MARKED_CONTROL = "com/mrleonardos/codecore/api/client/image";

    private static final String[] FORBIDDEN = { "net/minecraft", "net/minecraftforge", "cpw/mods", "io/netty",
        "org/lwjgl", "com/mojang", "com/mrleonardos/codecore/internal", "com/mrleonardos/codecore/platform",
        "com/mrleonardos/codecore/api/client" };

    @Test
    @DisplayName("нейтральные пакеты не помечены клиентской меткой")
    void neutralPackagesCarryNoClientMark() throws IOException, URISyntaxException {
        Path classes = classesRoot();

        assertFalse(Files.exists(classes.resolve(IMAGE + "/package-info.class")), "api/image без метки стороны");
        assertFalse(Files.exists(classes.resolve(HTTP + "/package-info.class")), "api/http без метки стороны");
        assertTrue(
            Files.exists(classes.resolve(MARKED_CONTROL + "/package-info.class")),
            "контроль: клиентский пакет помечен");
    }

    @Test
    @DisplayName("нейтральные пакеты не тянут игру, внутренности и клиентское api")
    void neutralPackagesStayClean() throws IOException {
        PackageGate gate = PackageGate.of(CodeApi.class, FORBIDDEN);

        for (String packet : Arrays.asList(IMAGE, HTTP)) {
            List<String> violations = gate.violations(packet);
            assertTrue(
                violations.isEmpty(),
                () -> packet + " собирается у серверного потребителя; лишние ссылки:\n"
                    + String.join("\n", violations));
        }
    }

    private static Path classesRoot() throws URISyntaxException, IOException {
        return Paths.get(
            CodeApi.class.getProtectionDomain()
                .getCodeSource()
                .getLocation()
                .toURI());
    }
}
