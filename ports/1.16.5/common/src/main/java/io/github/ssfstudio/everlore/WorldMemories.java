package io.github.ssfstudio.everlore;

import io.github.ssfstudio.everlore.api.Memories;
import io.github.ssfstudio.everlore.api.Memory;
import io.github.ssfstudio.everlore.api.MemoryListener;
import io.github.ssfstudio.everlore.api.MemoryQuery;
import io.github.ssfstudio.everlore.api.MemoryType;
import io.github.ssfstudio.everlore.api.Participant;
import net.minecraft.core.GlobalPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.storage.DimensionDataStorage;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;

public final class WorldMemories extends SavedData implements Memories {

    private static final Logger LOGGER = LogManager.getLogger();
    private static final String FILE_NAME = "everlore";
    private static final String MEMORIES = "memories";
    private static final int COMPOUND_TAG = 10;
    private static final List<MemoryListener> LISTENERS = new CopyOnWriteArrayList<>();

    private final MinecraftServer server;
    private final List<Stored> oldestToNewest = new ArrayList<>();
    private final List<Tag> unreadable = new ArrayList<>();
    private final Set<UUID> playersInside = new HashSet<>();

    private static final class Stored {

        private final Memory memory;
        private final Tag onDisk;

        private Stored(Memory memory, Tag onDisk) {
            this.memory = memory;
            this.onDisk = onDisk;
        }
    }

    private WorldMemories(MinecraftServer server) {
        super(FILE_NAME);
        this.server = server;
    }

    public static WorldMemories of(MinecraftServer server) {
        return in(server.overworld().getDataStorage(), server);
    }

    static WorldMemories in(DimensionDataStorage storage, MinecraftServer server) {
        return storage.computeIfAbsent(() -> new WorldMemories(server), FILE_NAME);
    }

    static WorldMemories load(CompoundTag tag, MinecraftServer server) {
        WorldMemories world = new WorldMemories(server);
        world.load(tag);
        return world;
    }

    @Override
    public void load(CompoundTag tag) {
        for (Tag entry : tag.getList(MEMORIES, COMPOUND_TAG)) {
            Optional<Memory> readable = Memory.CODEC.parse(NbtOps.INSTANCE, entry).result();
            if (readable.isPresent()) {
                oldestToNewest.add(new Stored(readable.get(), entry));
            } else {
                unreadable.add(entry);
            }
        }
        if (!unreadable.isEmpty()) {
            LOGGER.warn("Kept {} memories that this version of Everlore Lib cannot read", unreadable.size());
        }
    }

    public static void addListener(MemoryListener listener) {
        LISTENERS.add(Objects.requireNonNull(listener, "listener"));
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        ListTag entries = new ListTag();
        entries.addAll(unreadable);
        oldestToNewest.forEach(stored -> entries.add(stored.onDisk));
        tag.put(MEMORIES, entries);
        return tag;
    }

    @Override
    public Memory remember(MemoryType type, GlobalPos place, List<Participant> participants, CompoundTag data) {
        requireServerThread();
        Instant date = Instant.ofEpochMilli(System.currentTimeMillis());
        Memory memory = new Memory(type.id(), gameTime(), date, place, participants, data);
        oldestToNewest.add(new Stored(memory, Memory.CODEC.encodeStart(NbtOps.INSTANCE, memory).getOrThrow(false, LOGGER::error)));
        applyLimits(type);
        setDirty();
        tellListeners(memory);
        return memory;
    }

    @Override
    public List<Memory> recall(MemoryQuery query) {
        requireServerThread();
        long now = gameTime();
        List<Memory> newestToOldest = new ArrayList<>();
        for (int i = oldestToNewest.size() - 1; i >= 0 && newestToOldest.size() < query.limit(); i--) {
            Memory memory = oldestToNewest.get(i).memory;
            if (!MemoryType.hasExpired(memory, now) && query.matches(memory)) {
                newestToOldest.add(memory);
            }
        }
        return newestToOldest;
    }

    @Override
    public int forget(MemoryQuery query) {
        Set<Memory> forgotten = Collections.newSetFromMap(new IdentityHashMap<>());
        forgotten.addAll(recall(query));
        if (oldestToNewest.removeIf(stored -> forgotten.contains(stored.memory))) {
            setDirty();
        }
        return forgotten.size();
    }

    boolean enter(UUID player) {
        return playersInside.add(player);
    }

    boolean exit(UUID player) {
        return playersInside.remove(player);
    }

    private void applyLimits(MemoryType type) {
        long now = gameTime();
        int kept = 0;
        for (int i = oldestToNewest.size() - 1; i >= 0; i--) {
            Memory memory = oldestToNewest.get(i).memory;
            if (memory.type().equals(type.id()) && (MemoryType.hasExpired(memory, now) || ++kept > type.maxAmount())) {
                oldestToNewest.remove(i);
            }
        }
    }

    private void tellListeners(Memory memory) {
        for (MemoryListener listener : LISTENERS) {
            try {
                listener.onRemember(server, memory);
            } catch (Exception | LinkageError failure) {
                LOGGER.error("{} failed while receiving a memory of type {}", listener.getClass().getName(), memory.type(), failure);
            }
        }
    }

    private long gameTime() {
        return server.overworld().getGameTime();
    }

    private void requireServerThread() {
        if (!server.isSameThread()) {
            throw new IllegalStateException("Everlore Lib can only be used from the server thread");
        }
    }
}
