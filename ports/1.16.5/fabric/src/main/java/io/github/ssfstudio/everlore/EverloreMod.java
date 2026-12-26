package io.github.ssfstudio.everlore;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v1.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.damagesource.DamageSource;

public final class EverloreMod implements ModInitializer {

    @Override
    public void onInitialize() {
        Message.readLanguageWith(player -> ((ClientLanguage) player.connection).everlore$language());
        ServerEntityEvents.ENTITY_LOAD.register((entity, level) -> {
            if (entity instanceof ServerPlayer) {
                PlayerMemories.joined((ServerPlayer) entity);
            }
        });
        ServerLifecycleEvents.SERVER_STOPPING.register(PlayerMemories::serverStopping);
        CommandRegistrationCallback.EVENT.register((dispatcher, dedicated) -> EverloreCommand.register(dispatcher));
    }

    public static void playerDied(ServerPlayer player, DamageSource source) {
        PlayerMemories.died(player, source);
    }

    public static void playerLeft(ServerGamePacketListenerImpl listener) {
        PlayerMemories.left(listener.player, listener.connection);
    }
}
