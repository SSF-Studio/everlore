package io.github.ssfstudio.everlore.api;

import net.minecraft.core.GlobalPos;
import net.minecraft.resources.ResourceLocation;

import java.time.Instant;
import java.util.UUID;
import java.util.function.Predicate;

public final class MemoryQuery {

    private final Predicate<Memory> filter;
    private final int limit;

    private MemoryQuery(Predicate<Memory> filter, int limit) {
        this.filter = filter;
        this.limit = limit;
    }

    public static MemoryQuery all() {
        return new MemoryQuery(memory -> true, Integer.MAX_VALUE);
    }

    public MemoryQuery type(MemoryType type) {
        ResourceLocation id = type.id();
        return where(memory -> memory.type().equals(id));
    }

    public MemoryQuery participant(UUID uuid) {
        return where(memory -> memory.participants().stream().anyMatch(participant -> participant.uuid().equals(uuid)));
    }

    public MemoryQuery near(GlobalPos center, double radius) {
        return where(memory -> memory.place().dimension().equals(center.dimension())
                && memory.place().pos().closerThan(center.pos(), radius));
    }

    public MemoryQuery since(Instant date) {
        return where(memory -> !memory.date().isBefore(date));
    }

    public MemoryQuery where(Predicate<Memory> condition) {
        return new MemoryQuery(filter.and(condition), limit);
    }

    public MemoryQuery limit(int amount) {
        return new MemoryQuery(filter, amount);
    }

    public boolean matches(Memory memory) {
        return filter.test(memory);
    }

    public int limit() {
        return limit;
    }
}
