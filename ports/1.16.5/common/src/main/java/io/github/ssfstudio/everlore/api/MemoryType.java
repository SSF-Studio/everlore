package io.github.ssfstudio.everlore.api;

import net.minecraft.resources.ResourceLocation;

import java.time.Duration;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;

public final class MemoryType {

    private static final long TICKS_PER_SECOND = 20;
    private static final Map<ResourceLocation, MemoryType> REGISTERED = new ConcurrentHashMap<>();

    private final ResourceLocation id;
    private final int maxAmount;
    private final long maxAgeInTicks;

    private MemoryType(ResourceLocation id, int maxAmount, long maxAgeInTicks) {
        this.id = Objects.requireNonNull(id, "id");
        this.maxAmount = maxAmount;
        this.maxAgeInTicks = maxAgeInTicks;
    }

    public static MemoryType keepNewest(ResourceLocation id, int amount) {
        if (amount < 1) {
            throw new IllegalArgumentException("Memory type " + id + " must keep at least one memory");
        }
        return register(new MemoryType(id, amount, Long.MAX_VALUE));
    }

    public static MemoryType keepFor(ResourceLocation id, Duration timePlayed) {
        long ticks = Math.multiplyExact(timePlayed.getSeconds(), TICKS_PER_SECOND);
        if (ticks < 1) {
            throw new IllegalArgumentException("Memory type " + id + " must keep memories for at least one second");
        }
        return register(new MemoryType(id, Integer.MAX_VALUE, ticks));
    }

    private static MemoryType register(MemoryType type) {
        if (REGISTERED.putIfAbsent(type.id, type) != null) {
            throw new IllegalStateException("Memory type " + type.id + " is already registered");
        }
        return type;
    }

    public static boolean hasExpired(Memory memory, long gameTime) {
        MemoryType type = REGISTERED.get(memory.type());
        return type != null && gameTime - memory.gameTime() > type.maxAgeInTicks;
    }

    public ResourceLocation id() {
        return id;
    }

    public int maxAmount() {
        return maxAmount;
    }
}
