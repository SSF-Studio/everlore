package io.github.ssfstudio.everlore;

import com.google.common.collect.ImmutableList;
import io.github.ssfstudio.everlore.api.Everlore;
import io.github.ssfstudio.everlore.api.MemoryType;
import io.github.ssfstudio.everlore.api.Participant;
import net.minecraft.core.GlobalPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.TranslatableComponent;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.PlayerList;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;

import java.util.List;

final class PlayerMemories {

    private static final String UNKNOWN_REASON = "multiplayer.disconnect.generic";
    private static final String SERVER_CLOSED = "multiplayer.disconnect.server_shutdown";

    private PlayerMemories() {
    }

    static void joined(ServerPlayer player) {
        if (WorldMemories.of(player.server).enter(player.getUUID())) {
            remember(Everlore.JOIN, player, ImmutableList.of(Participant.of(Participant.PLAYER, player)), new CompoundTag());
        }
    }

    static void left(ServerPlayer player, Connection connection) {
        Component reason = connection.getDisconnectedReason();
        left(player, reason == null ? UNKNOWN_REASON : keyOrText(reason));
    }

    static void serverStopping(MinecraftServer server) {
        PlayerList playersOrNullIfStartupFailed = server.getPlayerList();
        if (playersOrNullIfStartupFailed != null) {
            playersOrNullIfStartupFailed.getPlayers().forEach(player -> left(player, SERVER_CLOSED));
        }
    }

    static void died(ServerPlayer player, DamageSource source) {
        Participant victim = Participant.of(Participant.VICTIM, player);
        Entity killer = source.getEntity();
        List<Participant> participants = killer == null || killer == player
                ? ImmutableList.of(victim)
                : ImmutableList.of(victim, Participant.of(Participant.KILLER, killer));
        CompoundTag data = new CompoundTag();
        data.putString(Everlore.DEATH_CAUSE, source.getMsgId());
        remember(Everlore.DEATH, player, participants, data);
    }

    private static void left(ServerPlayer player, String reason) {
        if (WorldMemories.of(player.server).exit(player.getUUID())) {
            CompoundTag data = new CompoundTag();
            data.putString(Everlore.LEAVE_REASON, reason);
            remember(Everlore.LEAVE, player, ImmutableList.of(Participant.of(Participant.PLAYER, player)), data);
        }
    }

    private static void remember(MemoryType type, ServerPlayer player, List<Participant> participants, CompoundTag data) {
        GlobalPos place = GlobalPos.of(player.getLevel().dimension(), player.blockPosition());
        WorldMemories.of(player.server).remember(type, place, participants, data);
    }

    private static String keyOrText(Component reason) {
        return reason instanceof TranslatableComponent ? ((TranslatableComponent) reason).getKey() : reason.getString();
    }
}
