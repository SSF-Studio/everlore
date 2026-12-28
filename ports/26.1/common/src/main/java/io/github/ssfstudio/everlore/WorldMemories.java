package io.github.ssfstudio.everlore;

import com.mojang.logging.LogUtils;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.DynamicOps;
import io.github.ssfstudio.everlore.api.Everlore;
import io.github.ssfstudio.everlore.api.Memories;
import io.github.ssfstudio.everlore.api.Memory;
import io.github.ssfstudio.everlore.api.MemoryListener;
import io.github.ssfstudio.everlore.api.MemoryQuery;
import io.github.ssfstudio.everlore.api.MemoryType;
import io.github.ssfstudio.everlore.api.Participant;
import net.minecraft.core.GlobalPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import net.minecraft.world.level.storage.LevelResource;
import org.slf4j.Logger;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;

public final class WorldMemories extends SavedData implements Memories {

    private static final Logger LOGGER = LogUtils.getLogger();
    private static final Identifier FILE = Identifier.fromNamespaceAndPath(Everlore.MOD_ID, "memories");
    private static final String FILE_BEFORE_MINECRAFT_26 = "everlore.dat";
    private static final String MEMORIES = "memories";
    private static final List<MemoryListener> LISTENERS = new CopyOnWriteArrayList<>();

    private final MinecraftServer server;
    private final List<Stored> oldestToNewest = new ArrayList<>();
    private final List<Tag> unreadable = new ArrayList<>();
    private final Set<UUID> playersInside = new HashSet<>();

    private record Stored(Memory memory, Tag onDisk) {
    }

    private WorldMemories(MinecraftServer server) {
        this.server = server;
    }

    public static WorldMemories of(MinecraftServer server) {
        return server.getDataStorage().computeIfAbsent(new SavedDataType<>(FILE, () -> fromOlderMinecraft(server), codec(server), null));
    }

    static Codec<WorldMemories> codec(MinecraftServer server) {
        return Codec.of(WorldMemories::encode, CompoundTag.CODEC.map(tag -> load(tag, server)));
    }

    @SuppressWarnings("unchecked")
    private static <T> DataResult<T> encode(WorldMemories world, DynamicOps<T> format, T prefix) {
        boolean alreadyInFormat = prefix instanceof Tag && prefix == format.empty();
        return alreadyInFormat ? DataResult.success((T) world.save()) : CompoundTag.CODEC.encode(world.save(), format, prefix);
    }

    private static WorldMemories fromOlderMinecraft(MinecraftServer server) {
        return fromOlderMinecraft(server.getWorldPath(LevelResource.DATA).resolve(FILE_BEFORE_MINECRAFT_26), server);
    }

    static WorldMemories fromOlderMinecraft(Path file, MinecraftServer server) {
        if (Files.exists(file)) {
            try {
                WorldMemories world = load(NbtIo.readCompressed(file, NbtAccounter.unlimitedHeap()).getCompoundOrEmpty("data"), server);
                world.setDirty();
                return world;
            } catch (IOException failure) {
                LOGGER.error("Could not read the memories saved by an older Minecraft in {}", file, failure);
            }
        }
        return new WorldMemories(server);
    }

    static WorldMemories load(CompoundTag tag, MinecraftServer server) {
        WorldMemories world = new WorldMemories(server);
        for (Tag entry : tag.getListOrEmpty(MEMORIES)) {
            Memory.CODEC.parse(NbtOps.INSTANCE, entry).result().ifPresentOrElse(
                    memory -> world.oldestToNewest.add(new Stored(memory, entry)),
                    () -> world.unreadable.add(entry));
        }
        if (!world.unreadable.isEmpty()) {
            LOGGER.warn("Kept {} memories that this version of Everlore Lib cannot read", world.unreadable.size());
        }
        return world;
    }

    public static void addListener(MemoryListener listener) {
        LISTENERS.add(Objects.requireNonNull(listener, "listener"));
    }

    CompoundTag save() {
        ListTag entries = new ListTag();
        entries.addAll(unreadable);
        oldestToNewest.forEach(stored -> entries.add(stored.onDisk()));
        CompoundTag tag = new CompoundTag();
        tag.put(MEMORIES, entries);
        return tag;
    }

    @Override
    public Memory remember(MemoryType type, GlobalPos place, List<Participant> participants, CompoundTag data) {
        requireServerThread();
        Instant date = Instant.ofEpochMilli(System.currentTimeMillis());
        Memory memory = new Memory(type.id(), gameTime(), date, place, participants, data);
        oldestToNewest.add(new Stored(memory, Memory.CODEC.encodeStart(NbtOps.INSTANCE, memory).getOrThrow()));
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
            Memory memory = oldestToNewest.get(i).memory();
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
        if (oldestToNewest.removeIf(stored -> forgotten.contains(stored.memory()))) {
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
            Memory memory = oldestToNewest.get(i).memory();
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
