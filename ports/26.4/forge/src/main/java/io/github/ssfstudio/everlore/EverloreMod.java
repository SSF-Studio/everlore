package io.github.ssfstudio.everlore;

import io.github.ssfstudio.everlore.api.Everlore;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.eventbus.api.listener.Priority;
import net.minecraftforge.fml.common.Mod;

@Mod(Everlore.MOD_ID)
public final class EverloreMod {

    public EverloreMod() {
        PlayerEvent.PlayerLoggedInEvent.BUS.addListener(EverloreMod::onJoin);
        PlayerEvent.PlayerLoggedOutEvent.BUS.addListener(EverloreMod::onLeave);
        ServerStoppingEvent.BUS.addListener(EverloreMod::onServerStopping);
        LivingDeathEvent.BUS.addListener(Priority.LOWEST, EverloreMod::onDeath);
        RegisterCommandsEvent.BUS.addListener(EverloreMod::onRegisterCommands);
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
