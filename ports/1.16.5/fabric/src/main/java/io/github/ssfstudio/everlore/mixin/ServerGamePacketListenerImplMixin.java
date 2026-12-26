package io.github.ssfstudio.everlore.mixin;

import io.github.ssfstudio.everlore.ClientLanguage;
import io.github.ssfstudio.everlore.EverloreMod;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ServerboundClientInformationPacket;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerGamePacketListenerImpl.class)
abstract class ServerGamePacketListenerImplMixin implements ClientLanguage {

    @Unique
    private String everlore$language = "";

    @Inject(method = "handleClientInformation", at = @At("TAIL"))
    private void everlore$rememberLanguage(ServerboundClientInformationPacket packet, CallbackInfo callback) {
        everlore$language = ((ClientInformationAccessor) packet).everlore$language();
    }

    @Inject(method = "onDisconnect", at = @At("HEAD"))
    private void everlore$rememberLeave(Component reason, CallbackInfo callback) {
        EverloreMod.playerLeft((ServerGamePacketListenerImpl) (Object) this);
    }

    @Override
    public String everlore$language() {
        return everlore$language;
    }
}
