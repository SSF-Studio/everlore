package io.github.ssfstudio.everlore;

import io.github.ssfstudio.everlore.api.Everlore;
import io.github.ssfstudio.everlore.api.MemoryType;
import io.github.ssfstudio.everlore.api.Participant;
import net.minecraft.core.GlobalPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.network.DisconnectionDetails;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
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
        if (WorldMemories.of(player.level().getServer()).enter(player.getUUID())) {
            remember(Everlore.JOIN, player, List.of(Participant.of(Participant.PLAYER, player)), new CompoundTag());
        }
    }

    static void left(ServerPlayer player, Connection connection) {
        DisconnectionDetails details = connection.getDisconnectionDetails();
        left(player, details == null ? UNKNOWN_REASON : keyOrText(details.reason()));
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
                ? List.of(victim)
                : List.of(victim, Participant.of(Participant.KILLER, killer));
        CompoundTag data = new CompoundTag();
        data.putString(Everlore.DEATH_CAUSE, source.typeHolder().getRegisteredName());
        remember(Everlore.DEATH, player, participants, data);
    }

    private static void left(ServerPlayer player, String reason) {
        if (WorldMemories.of(player.level().getServer()).exit(player.getUUID())) {
            CompoundTag data = new CompoundTag();
            data.putString(Everlore.LEAVE_REASON, reason);
            remember(Everlore.LEAVE, player, List.of(Participant.of(Participant.PLAYER, player)), data);
        }
    }

    private static void remember(MemoryType type, ServerPlayer player, List<Participant> participants, CompoundTag data) {
        GlobalPos place = GlobalPos.of(player.level().dimension(), player.blockPosition());
        WorldMemories.of(player.level().getServer()).remember(type, place, participants, data);
    }

    private static String keyOrText(Component reason) {
        return reason.getContents() instanceof TranslatableContents text ? text.getKey() : reason.getString();
    }
}
