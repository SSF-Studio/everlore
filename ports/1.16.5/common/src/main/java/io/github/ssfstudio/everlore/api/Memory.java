package io.github.ssfstudio.everlore.api;

import com.google.common.collect.ImmutableList;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.GlobalPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;

import java.time.Instant;
import java.util.List;
import java.util.Objects;

public final class Memory {

    public static final Codec<Memory> CODEC = RecordCodecBuilder.create(fields -> fields.group(
            ResourceLocation.CODEC.fieldOf("type").forGetter(Memory::type),
            Codec.LONG.fieldOf("game_time").forGetter(Memory::gameTime),
            Codec.LONG.xmap(Instant::ofEpochMilli, Instant::toEpochMilli).fieldOf("date").forGetter(Memory::date),
            GlobalPos.CODEC.fieldOf("place").forGetter(Memory::place),
            Participant.CODEC.listOf().fieldOf("participants").forGetter(Memory::participants),
            CompoundTag.CODEC.fieldOf("data").forGetter(Memory::data)
    ).apply(fields, Memory::new));

    private final ResourceLocation type;
    private final long gameTime;
    private final Instant date;
    private final GlobalPos place;
    private final List<Participant> participants;
    private final CompoundTag data;

    public Memory(ResourceLocation type, long gameTime, Instant date, GlobalPos place, List<Participant> participants, CompoundTag data) {
        this.type = Objects.requireNonNull(type, "type");
        this.gameTime = gameTime;
        this.date = Objects.requireNonNull(date, "date");
        this.place = Objects.requireNonNull(place, "place");
        this.participants = ImmutableList.copyOf(participants);
        this.data = data.copy();
    }

    public ResourceLocation type() {
        return type;
    }

    public long gameTime() {
        return gameTime;
    }

    public Instant date() {
        return date;
    }

    public GlobalPos place() {
        return place;
    }

    public List<Participant> participants() {
        return participants;
    }

    public CompoundTag data() {
        return data.copy();
    }

    @Override
    public boolean equals(Object other) {
        if (!(other instanceof Memory)) {
            return false;
        }
        Memory memory = (Memory) other;
        return gameTime == memory.gameTime && type.equals(memory.type) && date.equals(memory.date) && place.equals(memory.place)
                && participants.equals(memory.participants) && data.equals(memory.data);
    }

    @Override
    public int hashCode() {
        return Objects.hash(type, gameTime, date, place, participants, data);
    }

    @Override
    public String toString() {
        return "Memory[type=" + type + ", gameTime=" + gameTime + ", date=" + date + ", place=" + place
                + ", participants=" + participants + ", data=" + data + "]";
    }
}
