package io.github.ssfstudio.everlore.api;

import net.minecraft.server.MinecraftServer;

@FunctionalInterface
public interface MemoryListener {

    void onRemember(MinecraftServer server, Memory memory);
}
