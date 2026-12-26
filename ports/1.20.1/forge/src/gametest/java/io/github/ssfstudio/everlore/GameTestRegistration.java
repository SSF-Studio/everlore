package io.github.ssfstudio.everlore;

import io.github.ssfstudio.everlore.api.Everlore;
import net.minecraftforge.event.RegisterGameTestsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = Everlore.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class GameTestRegistration {

    @SubscribeEvent
    public static void onRegister(RegisterGameTestsEvent event) {
        event.register(EverloreGameTests.class);
    }
}
