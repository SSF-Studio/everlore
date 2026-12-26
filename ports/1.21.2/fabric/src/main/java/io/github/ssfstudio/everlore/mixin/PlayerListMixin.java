package io.github.ssfstudio.everlore.mixin;

import io.github.ssfstudio.everlore.EverloreMod;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.PlayerList;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PlayerList.class)
abstract class PlayerListMixin {

    @Inject(method = "remove", at = @At("HEAD"))
    private void everlore$rememberLeave(ServerPlayer player, CallbackInfo callback) {
        EverloreMod.playerLeft(player);
    }
}
