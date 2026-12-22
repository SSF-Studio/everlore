package io.github.ssfstudio.everlore;

import io.github.ssfstudio.everlore.api.Everlore;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;

@EventBusSubscriber(modid = Everlore.MOD_ID, bus = EventBusSubscriber.Bus.MOD)
public final class GameTestRegistration {

    @SubscribeEvent
    public static void onRegister(RegisterGameTestsEvent event) {
        event.register(EverloreGameTests.class);
    }
}
