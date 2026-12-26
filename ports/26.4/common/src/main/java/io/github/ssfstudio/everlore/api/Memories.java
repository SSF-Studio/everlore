package io.github.ssfstudio.everlore.api;

import net.minecraft.core.GlobalPos;
import net.minecraft.nbt.CompoundTag;

import java.util.List;

public interface Memories {

    Memory remember(MemoryType type, GlobalPos place, List<Participant> participants, CompoundTag data);

    List<Memory> recall(MemoryQuery query);

    int forget(MemoryQuery query);
}
