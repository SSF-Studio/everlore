package io.github.ssfstudio.everlore.mixin;

import io.github.ssfstudio.everlore.EverloreMod;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerPlayer.class)
abstract class ServerPlayerMixin {

    @Inject(method = "die", at = @At("TAIL"))
    private void everlore$rememberDeath(DamageSource source, CallbackInfo callback) {
        EverloreMod.playerDied((ServerPlayer) (Object) this, source);
    }
}
