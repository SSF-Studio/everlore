package io.github.ssfstudio.everlore;

import io.github.ssfstudio.everlore.api.Everlore;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;

@Mod(Everlore.MOD_ID)
public final class EverloreMod {

    public EverloreMod() {
        NeoForge.EVENT_BUS.addListener(EverloreMod::onJoin);
        NeoForge.EVENT_BUS.addListener(EverloreMod::onLeave);
        NeoForge.EVENT_BUS.addListener(EverloreMod::onServerStopping);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, EverloreMod::onDeath);
        NeoForge.EVENT_BUS.addListener(EverloreMod::onRegisterCommands);
    }

    private static void onJoin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            PlayerMemories.joined(player);
        }
    }

    private static void onLeave(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            PlayerMemories.left(player, player.connection.getConnection());
        }
    }

    private static void onServerStopping(ServerStoppingEvent event) {
        PlayerMemories.serverStopping(event.getServer());
    }

    private static void onDeath(LivingDeathEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            PlayerMemories.died(player, event.getSource());
        }
    }

    private static void onRegisterCommands(RegisterCommandsEvent event) {
        EverloreCommand.register(event.getDispatcher());
    }
}
