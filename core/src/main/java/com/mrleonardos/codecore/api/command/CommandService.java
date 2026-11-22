package com.mrleonardos.codecore.api.command;

import com.mrleonardos.codecore.api.CorePhase;

/**
 * Регистрация команд.
 *
 * <p>
 * Объявлять команды можно в фазе {@link CorePhase#OFFER}: ядро само отдаст их серверу в нужный момент и сделает то
 * же самое при перезапуске мира.
 */
public interface CommandService {

    /** Добавить команду с её деревом подкоманд. */
    void register(CommandNode root);
}
