package com.mrleonardos.codecore.neoforge;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

import com.mrleonardos.codecore.api.command.CommandNode;
import com.mrleonardos.codecore.api.command.CommandService;

public final class NeoCommands implements CommandService {

    private final List<CommandNode> roots = new CopyOnWriteArrayList<>();

    @Override
    public void register(CommandNode root) {
        roots.add(root);
    }

    public int waiting() {
        return roots.size();
    }
}
