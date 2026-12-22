package io.github.ssfstudio.everlore.api;

import io.github.ssfstudio.everlore.WorldMemories;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;

public final class Everlore {

    public static final String MOD_ID = "everlore";

    public static final MemoryType DEATH = MemoryType.keepNewest(id("death"), 1000);
    public static final MemoryType JOIN = MemoryType.keepNewest(id("join"), 1000);
    public static final MemoryType LEAVE = MemoryType.keepNewest(id("leave"), 1000);

    public static final String DEATH_CAUSE = "cause";
    public static final String LEAVE_REASON = "reason";

    private Everlore() {
    }

    public static Memories memories(MinecraftServer server) {
        return WorldMemories.of(server);
    }

    public static void onRemember(MemoryListener listener) {
        WorldMemories.addListener(listener);
    }

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(MOD_ID, path);
    }
}
