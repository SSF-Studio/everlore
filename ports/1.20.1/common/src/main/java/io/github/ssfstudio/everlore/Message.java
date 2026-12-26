package io.github.ssfstudio.everlore;

import net.minecraft.commands.CommandSourceStack;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerPlayer;

import java.util.Locale;
import java.util.function.Function;

enum Message {

    LATEST("Latest memories of this world, newest first:", "Últimos recuerdos de este mundo, del más nuevo al más viejo:"),
    NOTHING("This world has no memories yet.", "Este mundo todavía no tiene recuerdos."),
    AGO("%s ago", "hace %s");

    private static final String SPANISH = "es";

    private static Function<ServerPlayer, String> languageOf = reader -> "";

    private final String english;
    private final String spanish;

    Message(String english, String spanish) {
        this.english = english;
        this.spanish = spanish;
    }

    static void readLanguageWith(Function<ServerPlayer, String> language) {
        languageOf = language;
    }

    MutableComponent inLanguageOf(CommandSourceStack source, Object... arguments) {
        ServerPlayer reader = source.getPlayer();
        boolean readsSpanish = reader != null && languageOf.apply(reader).startsWith(SPANISH);
        return Component.translatableWithFallback("everlore.server_text." + name().toLowerCase(Locale.ROOT),
                readsSpanish ? spanish : english, arguments);
    }
}
