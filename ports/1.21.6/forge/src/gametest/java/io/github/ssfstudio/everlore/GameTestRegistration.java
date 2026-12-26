package io.github.ssfstudio.everlore;

import io.github.ssfstudio.everlore.api.Everlore;
import net.minecraft.core.registries.Registries;
import net.minecraftforge.eventbus.api.listener.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.RegisterEvent;

@Mod.EventBusSubscriber(modid = Everlore.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class GameTestRegistration {

    @SubscribeEvent
    public static void onRegister(RegisterEvent event) {
        EverloreGameTests.all().forEach((name, scenario) -> event.register(Registries.TEST_FUNCTION, name, () -> scenario));
    }
}
