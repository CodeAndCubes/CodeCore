package com.mrleonardos.codecore.internal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.mrleonardos.codecore.api.CorePhase;
import com.mrleonardos.codecore.api.actor.PlayerDirectory;
import com.mrleonardos.codecore.api.actor.PlayerRef;
import com.mrleonardos.codecore.api.command.CommandNode;
import com.mrleonardos.codecore.api.command.CommandService;
import com.mrleonardos.codecore.internal.net.ChannelFactory;

class CoreRuntimePhaseTest {

    private static final Logger LOG = LogManager.getLogger(CoreRuntimePhaseTest.class);

    @TempDir
    Path config;

    @Test
    @DisplayName("ядро стартует в фазе объявления и идёт по фазам вперёд")
    void phasesMoveForward() {
        CoreRuntimeImpl runtime = new CoreRuntimeImpl(config, new QuietPlatform(), LOG);

        assertEquals(CorePhase.DECLARE, runtime.phase());
        runtime.enter(CorePhase.OFFER);
        runtime.freeze();
        assertEquals(CorePhase.RESOLVE, runtime.phase());
        runtime.enter(CorePhase.SERVER_START);
        runtime.enter(CorePhase.SERVER_START);
        assertEquals(CorePhase.SERVER_START, runtime.phase());
    }

    @Test
    @DisplayName("назад по фазам нельзя, и отказ называет обе фазы")
    void phasesDoNotGoBack() {
        CoreRuntimeImpl runtime = new CoreRuntimeImpl(config, new QuietPlatform(), LOG);
        runtime.enter(CorePhase.OFFER);
        runtime.freeze();

        IllegalStateException refused = assertThrows(IllegalStateException.class, () -> runtime.enter(CorePhase.OFFER));

        assertTrue(
            refused.getMessage()
                .contains("resolve phase")
                && refused.getMessage()
                    .contains("offer phase"),
            refused.getMessage());
    }

    private static final class QuietPlatform implements CorePlatform {

        @Override
        public PlayerDirectory players() {
            return new PlayerDirectory() {

                @Override
                public Optional<PlayerRef> byName(String name) {
                    return Optional.empty();
                }

                @Override
                public Optional<PlayerRef> byId(UUID id) {
                    return Optional.empty();
                }

                @Override
                public List<PlayerRef> online() {
                    return Collections.emptyList();
                }

                @Override
                public List<String> onlineNames() {
                    return Collections.emptyList();
                }
            };
        }

        @Override
        public CommandService commands() {
            return new CommandService() {

                @Override
                public void register(CommandNode root) {}
            };
        }

        @Override
        public ChannelFactory channels() {
            return (name, scheduler, log) -> {
                throw new UnsupportedOperationException(name);
            };
        }

        @Override
        public boolean isOperator(UUID playerId) {
            return false;
        }

        @Override
        public boolean serverBound() {
            return true;
        }
    }
}
