package io.github.ssfstudio.everlore;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;

public final class EverloreMod implements ModInitializer {

    @Override
    public void onInitialize() {
        Message.readLanguageWith(player -> ((ClientLanguage) player.connection).everlore$language());
        ServerEntityEvents.ENTITY_LOAD.register((entity, level) -> {
            if (entity instanceof ServerPlayer player) {
                PlayerMemories.joined(player);
            }
        });
        ServerLifecycleEvents.SERVER_STOPPING.register(PlayerMemories::serverStopping);
        ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
            if (entity instanceof ServerPlayer player) {
                PlayerMemories.died(player, source);
            }
        });
        CommandRegistrationCallback.EVENT.register((dispatcher, registries, environment) -> EverloreCommand.register(dispatcher));
    }

    public static void playerLeft(ServerGamePacketListenerImpl listener) {
        PlayerMemories.left(listener.player, listener.connection);
    }
}
