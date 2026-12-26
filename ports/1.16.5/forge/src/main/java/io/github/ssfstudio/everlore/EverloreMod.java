package io.github.ssfstudio.everlore;

import io.github.ssfstudio.everlore.api.Everlore;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.fml.ExtensionPoint;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.ObfuscationReflectionHelper;
import net.minecraftforge.fml.event.server.FMLServerStoppingEvent;
import net.minecraftforge.fml.network.FMLNetworkConstants;
import org.apache.commons.lang3.tuple.Pair;

@Mod(Everlore.MOD_ID)
public final class EverloreMod {

    public EverloreMod() {
        ModLoadingContext.get().registerExtensionPoint(ExtensionPoint.DISPLAYTEST,
                () -> Pair.of(() -> FMLNetworkConstants.IGNORESERVERONLY, (remote, isServer) -> true));
        Message.readLanguageWith(ServerPlayer::getLanguage);
        MinecraftForge.EVENT_BUS.addListener(EverloreMod::onJoin);
        MinecraftForge.EVENT_BUS.addListener(EverloreMod::onLeave);
        MinecraftForge.EVENT_BUS.addListener(EverloreMod::onRespawn);
        MinecraftForge.EVENT_BUS.addListener(EverloreMod::onServerStopping);
        MinecraftForge.EVENT_BUS.addListener(EventPriority.LOWEST, EverloreMod::onDeath);
        MinecraftForge.EVENT_BUS.addListener(EverloreMod::onRegisterCommands);
    }

    private static void onJoin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer) {
            ServerPlayer player = (ServerPlayer) event.getEntity();
            PlayerMemories.joined(player);
        }
    }

    private static void onLeave(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer) {
            ServerPlayer player = (ServerPlayer) event.getEntity();
            PlayerMemories.left(player, player.connection.connection);
        }
    }

    private static void onRespawn(PlayerEvent.Clone event) {
        if (event.getOriginal() instanceof ServerPlayer && event.getEntity() instanceof ServerPlayer) {
            keepLanguage((ServerPlayer) event.getOriginal(), (ServerPlayer) event.getEntity());
        }
    }

    private static void keepLanguage(ServerPlayer before, ServerPlayer after) {
        ObfuscationReflectionHelper.setPrivateValue(ServerPlayer.class, after, before.getLanguage(), "language");
    }

    private static void onServerStopping(FMLServerStoppingEvent event) {
        PlayerMemories.serverStopping(event.getServer());
    }

    private static void onDeath(LivingDeathEvent event) {
        if (event.getEntity() instanceof ServerPlayer) {
            ServerPlayer player = (ServerPlayer) event.getEntity();
            PlayerMemories.died(player, event.getSource());
        }
    }

    private static void onRegisterCommands(RegisterCommandsEvent event) {
        EverloreCommand.register(event.getDispatcher());
    }
}
