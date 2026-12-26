package io.github.ssfstudio.everlore.mixin;

import net.minecraft.network.protocol.game.ServerboundClientInformationPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(ServerboundClientInformationPacket.class)
interface ClientInformationAccessor {

    @Accessor("language")
    String everlore$language();
}
