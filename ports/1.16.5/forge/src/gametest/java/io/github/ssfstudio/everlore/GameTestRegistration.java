package io.github.ssfstudio.everlore;

import io.github.ssfstudio.everlore.api.Everlore;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.server.FMLServerStartedEvent;

@Mod.EventBusSubscriber(modid = Everlore.MOD_ID)
public final class GameTestRegistration {

    @SubscribeEvent
    public static void onStarted(FMLServerStartedEvent event) {
        EverloreGameTests.runAll(event.getServer());
    }
}
