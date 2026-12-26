package io.github.ssfstudio.everlore;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import io.github.ssfstudio.everlore.api.Everlore;
import io.github.ssfstudio.everlore.api.Memory;
import io.github.ssfstudio.everlore.api.MemoryQuery;
import io.github.ssfstudio.everlore.api.Participant;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentUtils;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.TextComponent;
import net.minecraft.network.chat.TranslatableComponent;
import net.minecraft.resources.ResourceLocation;

import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;

final class EverloreCommand {

    private static final int OPERATOR_LEVEL = 2;
    private static final int DEFAULT_AMOUNT = 10;
    private static final int MAX_AMOUNT = 50;
    private static final int MAX_DETAILS_LENGTH = 500;
    private static final Component SEPARATOR = new TextComponent(" · ").withStyle(ChatFormatting.DARK_GRAY);
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss").withZone(ZoneId.systemDefault());

    private EverloreCommand() {
    }

    static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal(Everlore.MOD_ID)
                .requires(source -> source.hasPermission(OPERATOR_LEVEL))
                .then(Commands.literal("recent")
                        .executes(context -> showRecent(context.getSource(), DEFAULT_AMOUNT))
                        .then(Commands.argument("amount", IntegerArgumentType.integer(1, MAX_AMOUNT))
                                .executes(context -> showRecent(context.getSource(), IntegerArgumentType.getInteger(context, "amount"))))));
    }

    private static int showRecent(CommandSourceStack source, int amount) {
        List<Memory> recent = Everlore.memories(source.getServer()).recall(MemoryQuery.all().limit(amount));
        Message heading = recent.isEmpty() ? Message.NOTHING : Message.LATEST;
        source.sendSuccess(heading.inLanguageOf(source), false);
        for (Memory memory : recent) {
            source.sendSuccess(describe(memory, source), false);
        }
        return recent.size();
    }

    static Component describe(Memory memory, CommandSourceStack source) {
        MutableComponent when = Message.AGO.inLanguageOf(source, age(memory)).withStyle(ChatFormatting.GRAY);
        MutableComponent description = new TextComponent("").append(when).append(SEPARATOR).append(type(memory));
        if (!memory.participants().isEmpty()) {
            description.append(SEPARATOR).append(ComponentUtils.formatList(memory.participants(), EverloreCommand::participant));
        }
        return description.append(SEPARATOR).append(place(memory.place()));
    }

    private static String age(Memory memory) {
        Duration age = Duration.between(memory.date(), Instant.now());
        if (age.toDays() > 0) {
            return age.toDays() + " d";
        }
        if (age.toHours() > 0) {
            return age.toHours() + " h";
        }
        if (age.toMinutes() > 0) {
            return age.toMinutes() + " min";
        }
        return Math.max(0, age.getSeconds()) + " s";
    }

    private static Component type(Memory memory) {
        MutableComponent details = new TextComponent(DATE.format(memory.date()));
        if (!memory.data().isEmpty()) {
            details.append("\n" + shorten(memory.data().toString()));
        }
        return new TextComponent(memory.type().toString()).withStyle(style -> style
                .withColor(ChatFormatting.GOLD)
                .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, details)));
    }

    private static String shorten(String details) {
        return details.length() <= MAX_DETAILS_LENGTH ? details : details.substring(0, MAX_DETAILS_LENGTH - 3) + "...";
    }

    private static Component participant(Participant participant) {
        return new TextComponent("").append(participant.displayName()).append(" (" + participant.role() + ")");
    }

    private static Component place(GlobalPos place) {
        ResourceLocation dimension = place.dimension().location();
        BlockPos pos = place.pos();
        String coordinates = pos.getX() + " " + pos.getY() + " " + pos.getZ();
        return new TextComponent(dimension + " [" + coordinates + "]").withStyle(style -> style
                .withColor(ChatFormatting.GREEN)
                .withClickEvent(new ClickEvent(ClickEvent.Action.SUGGEST_COMMAND, "/execute in " + dimension + " run tp @s " + coordinates))
                .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, new TranslatableComponent("chat.coordinates.tooltip"))));
    }
}
