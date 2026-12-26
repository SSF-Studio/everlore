package io.github.ssfstudio.everlore;

import net.fabricmc.api.ModInitializer;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;

public final class GameTestRegistration implements ModInitializer {

    @Override
    public void onInitialize() {
        EverloreGameTests.all().forEach((name, scenario) -> Registry.register(BuiltInRegistries.TEST_FUNCTION, name, scenario));
    }
}
