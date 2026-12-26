package io.github.ssfstudio.everlore;

import io.github.ssfstudio.everlore.api.Everlore;
import net.minecraft.core.registries.Registries;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.registries.RegisterEvent;

@EventBusSubscriber(modid = Everlore.MOD_ID, bus = EventBusSubscriber.Bus.MOD)
public final class GameTestRegistration {

    @SubscribeEvent
    public static void onRegister(RegisterEvent event) {
        EverloreGameTests.all().forEach((name, scenario) -> event.register(Registries.TEST_FUNCTION, name, () -> scenario));
    }
}
