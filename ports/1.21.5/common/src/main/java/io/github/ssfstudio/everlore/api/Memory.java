package io.github.ssfstudio.everlore.api;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.GlobalPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;

import java.time.Instant;
import java.util.List;
import java.util.Objects;

public record Memory(ResourceLocation type, long gameTime, Instant date, GlobalPos place, List<Participant> participants, CompoundTag data) {

    public static final Codec<Memory> CODEC = RecordCodecBuilder.create(fields -> fields.group(
            ResourceLocation.CODEC.fieldOf("type").forGetter(Memory::type),
            Codec.LONG.fieldOf("game_time").forGetter(Memory::gameTime),
            Codec.LONG.xmap(Instant::ofEpochMilli, Instant::toEpochMilli).fieldOf("date").forGetter(Memory::date),
            GlobalPos.CODEC.fieldOf("place").forGetter(Memory::place),
            Participant.CODEC.listOf().fieldOf("participants").forGetter(Memory::participants),
            CompoundTag.CODEC.fieldOf("data").forGetter(Memory::data)
    ).apply(fields, Memory::new));

    public Memory {
        Objects.requireNonNull(type, "type");
        Objects.requireNonNull(date, "date");
        Objects.requireNonNull(place, "place");
        participants = List.copyOf(participants);
        data = data.copy();
    }

    @Override
    public CompoundTag data() {
        return data.copy();
    }
}
