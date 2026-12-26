package io.github.ssfstudio.everlore;

import io.github.ssfstudio.everlore.api.Everlore;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.fml.IExtensionPoint;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.util.ObfuscationReflectionHelper;
import net.minecraftforge.network.NetworkConstants;

@Mod(Everlore.MOD_ID)
public final class EverloreMod {

    public EverloreMod() {
        ModLoadingContext.get().registerExtensionPoint(IExtensionPoint.DisplayTest.class,
                () -> new IExtensionPoint.DisplayTest(() -> NetworkConstants.IGNORESERVERONLY, (remote, isServer) -> true));
        Message.readLanguageWith(ServerPlayer::getLanguage);
        MinecraftForge.EVENT_BUS.addListener(EverloreMod::onJoin);
        MinecraftForge.EVENT_BUS.addListener(EverloreMod::onLeave);
        MinecraftForge.EVENT_BUS.addListener(EverloreMod::onRespawn);
        MinecraftForge.EVENT_BUS.addListener(EverloreMod::onServerStopping);
        MinecraftForge.EVENT_BUS.addListener(EventPriority.LOWEST, EverloreMod::onDeath);
        MinecraftForge.EVENT_BUS.addListener(EverloreMod::onRegisterCommands);
    }

    private static void onJoin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            PlayerMemories.joined(player);
        }
    }

    private static void onLeave(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            PlayerMemories.left(player, player.connection.connection);
        }
    }

    private static void onRespawn(PlayerEvent.Clone event) {
        if (event.getOriginal() instanceof ServerPlayer before && event.getEntity() instanceof ServerPlayer after) {
            keepLanguage(before, after);
        }
    }

    private static void keepLanguage(ServerPlayer before, ServerPlayer after) {
        ObfuscationReflectionHelper.setPrivateValue(ServerPlayer.class, after, before.getLanguage(), "language");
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
