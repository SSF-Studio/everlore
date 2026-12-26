package io.github.ssfstudio.everlore;

import com.google.common.collect.ImmutableList;
import com.mojang.authlib.GameProfile;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import io.github.ssfstudio.everlore.api.Everlore;
import io.github.ssfstudio.everlore.api.Memory;
import io.github.ssfstudio.everlore.api.MemoryQuery;
import io.github.ssfstudio.everlore.api.MemoryType;
import io.github.ssfstudio.everlore.api.Participant;
import io.netty.buffer.Unpooled;
import io.netty.channel.Channel;
import io.netty.channel.ChannelInitializer;
import io.netty.channel.embedded.EmbeddedChannel;
import io.netty.util.AttributeKey;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.Connection;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.TranslatableComponent;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.game.ServerboundClientInformationPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerPlayerGameMode;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.player.ChatVisiblity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.DimensionDataStorage;
import net.minecraft.world.level.storage.ServerLevelData;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.stream.Collectors;

public final class EverloreGameTests {

    private static final Logger LOGGER = LogManager.getLogger();
    private static final int COMPOUND_TAG = 10;
    private static final String NUMBER = "number";
    private static final BlockPos SPAWN = new BlockPos(10, 64, -20);
    private static final GlobalPos OVERWORLD_SPAWN = GlobalPos.of(Level.OVERWORLD, SPAWN);

    private static final MemoryType NOTE = MemoryType.keepNewest(id("note"), 100);
    private static final MemoryType LAST_THREE = MemoryType.keepNewest(id("last_three"), 3);
    private static final MemoryType ONE_SECOND = MemoryType.keepFor(id("one_second"), Duration.ofSeconds(1));
    private static final MemoryType ANNOUNCED = MemoryType.keepNewest(id("announced"), 10);

    public static void runAll(MinecraftServer server) {
        Map<String, Consumer<MinecraftServer>> tests = new LinkedHashMap<>();
        tests.put("memories_survive_save_and_load", EverloreGameTests::memoriesSurviveSaveAndLoad);
        tests.put("memories_of_removed_mods_are_kept", EverloreGameTests::memoriesOfRemovedModsAreKept);
        tests.put("amount_limit_keeps_the_newest", EverloreGameTests::amountLimitKeepsTheNewest);
        tests.put("age_limit_forgets_the_oldest", EverloreGameTests::ageLimitForgetsTheOldest);
        tests.put("near_does_not_mix_dimensions", EverloreGameTests::nearDoesNotMixDimensions);
        tests.put("queries_combine_filters_newest_first", EverloreGameTests::queriesCombineFiltersNewestFirst);
        tests.put("forget_removes_only_matches", EverloreGameTests::forgetRemovesOnlyMatches);
        tests.put("stored_data_cannot_be_changed_from_outside", EverloreGameTests::storedDataCannotBeChangedFromOutside);
        tests.put("failing_listener_does_not_stop_the_rest", EverloreGameTests::failingListenerDoesNotStopTheRest);
        tests.put("repeated_type_is_rejected", EverloreGameTests::repeatedTypeIsRejected);
        tests.put("player_death_is_remembered", EverloreGameTests::playerDeathIsRemembered);
        tests.put("join_and_leave_are_remembered", EverloreGameTests::joinAndLeaveAreRemembered);
        tests.put("command_lists_memories_for_operators", EverloreGameTests::commandListsMemoriesForOperators);
        tests.put("command_shortens_huge_details", EverloreGameTests::commandShortensHugeDetails);
        tests.put("command_speaks_the_language_of_the_player", EverloreGameTests::commandSpeaksTheLanguageOfThePlayer);
        List<String> failed = new ArrayList<>();
        tests.forEach((name, test) -> {
            try {
                test.accept(server);
            } catch (Throwable failure) {
                LOGGER.error("{} FAILED", name, failure);
                failed.add(name);
            }
        });
        if (failed.isEmpty()) {
            LOGGER.info("All {} required tests passed", tests.size());
        }
        server.halt(false);
    }

    private static void memoriesSurviveSaveAndLoad(MinecraftServer server) {
        Path folder = temporaryFolder();
        CompoundTag data = numbered(7);
        data.putByte("small", (byte) 1);
        data.putFloat("decimal", 2.5F);
        DimensionDataStorage beforeRestart = storage(folder, server);
        WorldMemories saved = WorldMemories.in(beforeRestart, server);
        Memory first = saved.remember(NOTE, OVERWORLD_SPAWN, ImmutableList.of(alex(UUID.randomUUID())), data);
        Memory second = saved.remember(NOTE, GlobalPos.of(Level.NETHER, SPAWN), ImmutableList.of(), new CompoundTag());
        beforeRestart.save();
        WorldMemories loaded = WorldMemories.in(storage(folder, server), server);
        assertTrue(loaded.recall(MemoryQuery.all()).equals(ImmutableList.of(second, first)), "both memories come back identical");
    }

    private static void memoriesOfRemovedModsAreKept(MinecraftServer server) {
        CompoundTag place = new CompoundTag();
        place.putString("dimension", "removed_mod:void");
        place.putIntArray("pos", new int[]{1, 2, 3});
        CompoundTag data = numbered(4);
        data.putByte("small", (byte) 1);
        data.put("nested", numbered(5));
        CompoundTag ritual = new CompoundTag();
        ritual.putString("type", "removed_mod:ritual");
        ritual.putLong("game_time", -5_000_000L);
        ritual.putLong("date", 1_700_000_000_000L);
        ritual.put("place", place);
        ritual.put("participants", new ListTag());
        ritual.put("data", data);
        CompoundTag unreadable = new CompoundTag();
        unreadable.putString("type", "removed_mod:unfinished");
        ListTag entries = new ListTag();
        entries.add(ritual);
        entries.add(unreadable);
        CompoundTag file = new CompoundTag();
        file.put("memories", entries);

        WorldMemories world = WorldMemories.load(file, server);
        for (int number = 0; number < 5; number++) {
            world.remember(LAST_THREE, OVERWORLD_SPAWN, ImmutableList.of(), numbered(number));
        }
        ListTag saved = world.save(new CompoundTag()).getList("memories", COMPOUND_TAG);
        assertTrue(saved.contains(ritual), "a memory of a removed mod is saved untouched");
        assertTrue(saved.contains(unreadable), "an unreadable memory is saved untouched");
        assertTrue(saved.size() == 5, "only the limited type was trimmed, found " + saved.size());
    }

    private static void amountLimitKeepsTheNewest(MinecraftServer server) {
        WorldMemories world = emptyWorld(server);
        world.remember(NOTE, OVERWORLD_SPAWN, ImmutableList.of(), numbered(99));
        for (int number = 0; number < 5; number++) {
            world.remember(LAST_THREE, OVERWORLD_SPAWN, ImmutableList.of(), numbered(number));
        }
        assertNumbers(world.recall(MemoryQuery.all().type(LAST_THREE)), 4, 3, 2);
        assertNumbers(world.recall(MemoryQuery.all().type(NOTE)), 99);
    }

    private static void ageLimitForgetsTheOldest(MinecraftServer server) {
        WorldMemories world = emptyWorld(server);
        world.remember(NOTE, OVERWORLD_SPAWN, ImmutableList.of(), numbered(1));
        world.remember(ONE_SECOND, OVERWORLD_SPAWN, ImmutableList.of(), numbered(2));
        assertNumbers(world.recall(MemoryQuery.all()), 2, 1);
        ServerLevelData clock = (ServerLevelData) server.overworld().getLevelData();
        clock.setGameTime(clock.getGameTime() + 30);
        assertNumbers(world.recall(MemoryQuery.all()), 1);
        world.remember(ONE_SECOND, OVERWORLD_SPAWN, ImmutableList.of(), numbered(3));
        int stored = world.save(new CompoundTag()).getList("memories", COMPOUND_TAG).size();
        assertTrue(stored == 2, "the expired memory leaves the file, found " + stored);
    }

    private static void nearDoesNotMixDimensions(MinecraftServer server) {
        WorldMemories world = emptyWorld(server);
        world.remember(NOTE, OVERWORLD_SPAWN, ImmutableList.of(), numbered(1));
        world.remember(NOTE, GlobalPos.of(Level.NETHER, SPAWN), ImmutableList.of(), numbered(2));
        world.remember(NOTE, GlobalPos.of(Level.OVERWORLD, SPAWN.east(5)), ImmutableList.of(), numbered(3));
        world.remember(NOTE, GlobalPos.of(Level.OVERWORLD, SPAWN.east(50)), ImmutableList.of(), numbered(4));
        assertNumbers(world.recall(MemoryQuery.all().near(OVERWORLD_SPAWN, 16)), 3, 1);
        assertNumbers(world.recall(MemoryQuery.all().near(GlobalPos.of(Level.NETHER, SPAWN), 16)), 2);
    }

    private static void queriesCombineFiltersNewestFirst(MinecraftServer server) {
        WorldMemories world = emptyWorld(server);
        UUID alex = UUID.randomUUID();
        world.remember(NOTE, OVERWORLD_SPAWN, ImmutableList.of(alex(alex)), numbered(1));
        world.remember(NOTE, OVERWORLD_SPAWN, ImmutableList.of(alex(UUID.randomUUID())), numbered(2));
        world.remember(LAST_THREE, OVERWORLD_SPAWN, ImmutableList.of(alex(alex)), numbered(3));
        Memory last = world.remember(NOTE, OVERWORLD_SPAWN, ImmutableList.of(alex(alex)), numbered(4));
        assertNumbers(world.recall(MemoryQuery.all()), 4, 3, 2, 1);
        assertNumbers(world.recall(MemoryQuery.all().participant(alex)), 4, 3, 1);
        assertNumbers(world.recall(MemoryQuery.all().participant(alex).type(NOTE)), 4, 1);
        assertNumbers(world.recall(MemoryQuery.all().participant(alex).type(NOTE).limit(1)), 4);
        assertNumbers(world.recall(MemoryQuery.all().where(memory -> memory.data().getInt(NUMBER) < 3)), 2, 1);
        assertNumbers(world.recall(MemoryQuery.all().type(NOTE).since(last.date())).subList(0, 1), 4);
        assertNumbers(world.recall(MemoryQuery.all().since(Instant.now().plusSeconds(60))));
    }

    private static void forgetRemovesOnlyMatches(MinecraftServer server) {
        WorldMemories world = emptyWorld(server);
        UUID alex = UUID.randomUUID();
        world.remember(NOTE, OVERWORLD_SPAWN, ImmutableList.of(alex(alex)), numbered(1));
        world.remember(NOTE, OVERWORLD_SPAWN, ImmutableList.of(), numbered(2));
        world.remember(NOTE, OVERWORLD_SPAWN, ImmutableList.of(alex(alex)), numbered(3));
        assertTrue(world.forget(MemoryQuery.all().participant(alex)) == 2, "two memories are forgotten");
        assertNumbers(world.recall(MemoryQuery.all()), 2);
        assertTrue(world.forget(MemoryQuery.all().participant(alex)) == 0, "nothing is left to forget");
    }

    private static void storedDataCannotBeChangedFromOutside(MinecraftServer server) {
        WorldMemories world = emptyWorld(server);
        CompoundTag data = numbered(1);
        Memory memory = world.remember(NOTE, OVERWORLD_SPAWN, ImmutableList.of(), data);
        data.putInt(NUMBER, 2);
        memory.data().putInt(NUMBER, 3);
        assertNumbers(world.recall(MemoryQuery.all()), 1);
    }

    private static void failingListenerDoesNotStopTheRest(MinecraftServer server) {
        List<Memory> heard = new ArrayList<>();
        Everlore.onRemember((owner, memory) -> {
            if (memory.type().equals(ANNOUNCED.id())) {
                throw new IllegalStateException("expected failure of a test listener");
            }
        });
        Everlore.onRemember((owner, memory) -> {
            if (memory.type().equals(ANNOUNCED.id())) {
                heard.add(memory);
            }
        });
        Memory memory = emptyWorld(server).remember(ANNOUNCED, OVERWORLD_SPAWN, ImmutableList.of(), numbered(1));
        assertTrue(heard.equals(ImmutableList.of(memory)), "the second listener still hears the memory");
    }

    private static void repeatedTypeIsRejected(MinecraftServer server) {
        try {
            MemoryType.keepNewest(NOTE.id(), 1);
        } catch (IllegalStateException expected) {
            return;
        }
        throw new AssertionError("two mods must not share a memory type");
    }

    private static void playerDeathIsRemembered(MinecraftServer server) {
        ServerPlayer player = join(server);
        Zombie zombie = EntityType.ZOMBIE.create(server.overworld());
        player.die(DamageSource.mobAttack(zombie));
        List<Memory> deaths = memoriesOf(server, player, Everlore.DEATH);
        assertTrue(deaths.size() == 1, "one death is remembered, found " + deaths.size());
        Memory death = deaths.get(0);
        Participant victim = death.participants().get(0);
        Participant killer = death.participants().get(1);
        assertTrue(victim.role().equals(Participant.VICTIM) && victim.uuid().equals(player.getUUID()), "the player is the victim");
        assertTrue(victim.name().equals(Optional.of("test-mock-player")), "the victim keeps the player name");
        assertTrue(killer.role().equals(Participant.KILLER) && killer.uuid().equals(zombie.getUUID()), "the zombie is the killer");
        assertTrue(killer.entityType().equals(new ResourceLocation("zombie")), "the killer keeps its entity type");
        assertTrue(death.data().getString(Everlore.DEATH_CAUSE).equals("mob"), "the cause is the damage type");
        assertTrue(death.place().equals(GlobalPos.of(server.overworld().dimension(), player.blockPosition())), "the place is where the player died");
    }

    private static void joinAndLeaveAreRemembered(MinecraftServer server) {
        ServerPlayer player = join(server);
        assertTrue(memoriesOf(server, player, Everlore.JOIN).size() == 1, "the join is remembered");
        assertTrue(memoriesOf(server, player, Everlore.LEAVE).isEmpty(), "nobody left yet");
        player.connection.disconnect(new TranslatableComponent("disconnect.timeout"));
        List<Memory> leaves = memoriesOf(server, player, Everlore.LEAVE);
        assertTrue(leaves.size() == 1, "one leave is remembered, found " + leaves.size());
        String reason = leaves.get(0).data().getString(Everlore.LEAVE_REASON);
        assertTrue(reason.equals("disconnect.timeout"), "the reason is kept, found " + reason);
    }

    private static void commandListsMemoriesForOperators(MinecraftServer server) {
        CommandDispatcher<CommandSourceStack> dispatcher = server.getCommands().getDispatcher();
        CommandSourceStack operator = server.createCommandSourceStack();
        Everlore.memories(server).remember(NOTE, OVERWORLD_SPAWN, ImmutableList.of(alex(UUID.randomUUID())), numbered(1));
        Everlore.memories(server).remember(NOTE, OVERWORLD_SPAWN, ImmutableList.of(), new CompoundTag());
        try {
            assertTrue(dispatcher.execute("everlore recent 2", operator) == 2, "the command lists two memories");
        } catch (CommandSyntaxException failure) {
            throw new AssertionError("operators can use the command: " + failure.getMessage());
        }
        try {
            dispatcher.execute("everlore recent", operator.withPermission(0));
        } catch (CommandSyntaxException expected) {
            return;
        }
        throw new AssertionError("only operators can use the command");
    }

    private static void commandShortensHugeDetails(MinecraftServer server) {
        CompoundTag data = new CompoundTag();
        data.putString("text", String.join("", Collections.nCopies(100_000, "x")));
        Memory memory = emptyWorld(server).remember(NOTE, OVERWORLD_SPAWN, ImmutableList.of(), data);
        Component line = EverloreCommand.describe(memory, server.createCommandSourceStack());
        int sent = Component.Serializer.toJson(line).length();
        assertTrue(sent < 3_000, "huge details never reach the client, found " + sent);
    }

    private static void commandSpeaksTheLanguageOfThePlayer(MinecraftServer server) {
        ServerPlayer player = join(server);
        String english = Message.NOTHING.inLanguageOf(player.createCommandSourceStack()).getString();
        player.connection.handleClientInformation(spanishClient());
        String spanish = Message.NOTHING.inLanguageOf(player.createCommandSourceStack()).getString();
        String ago = Message.AGO.inLanguageOf(player.createCommandSourceStack(), "2 min").getString();
        ServerPlayer respawned = player.server.getPlayerList().respawn(player, false);
        String afterRespawn = Message.NOTHING.inLanguageOf(respawned.createCommandSourceStack()).getString();
        assertTrue(english.equals("This world has no memories yet."), "English by default, found " + english);
        assertTrue(spanish.equals("Este mundo todavía no tiene recuerdos."), "Spanish for Spanish clients, found " + spanish);
        assertTrue(ago.equals("hace 2 min"), "arguments are filled in, found " + ago);
        assertTrue(afterRespawn.equals(spanish), "the language survives a respawn, found " + afterRespawn);
    }

    private static ServerboundClientInformationPacket spanishClient() {
        FriendlyByteBuf options = new FriendlyByteBuf(Unpooled.buffer());
        options.writeUtf("es_mx");
        options.writeByte(2);
        options.writeEnum(ChatVisiblity.FULL);
        options.writeBoolean(true);
        options.writeByte(0);
        options.writeEnum(HumanoidArm.RIGHT);
        ServerboundClientInformationPacket packet = new ServerboundClientInformationPacket();
        try {
            packet.read(options);
        } catch (IOException failure) {
            throw new UncheckedIOException(failure);
        }
        return packet;
    }

    private static ServerPlayer join(MinecraftServer server) {
        ServerPlayer player = new ServerPlayer(server, server.overworld(), new GameProfile(UUID.randomUUID(), "test-mock-player"), new ServerPlayerGameMode(server.overworld()));
        Connection connection = new Connection(PacketFlow.SERVERBOUND);
        EmbeddedChannel channel = new EmbeddedChannel(new ChannelInitializer<Channel>() {
            @Override
            protected void initChannel(Channel channel) {
                channel.pipeline().addLast("packet_handler", connection);
            }
        });
        channel.attr(AttributeKey.<String>valueOf("fml:netversion")).set("NONE");
        server.getPlayerList().placeNewPlayer(connection, player);
        return player;
    }

    private static List<Memory> memoriesOf(MinecraftServer server, ServerPlayer player, MemoryType type) {
        return Everlore.memories(server).recall(MemoryQuery.all().type(type).participant(player.getUUID()));
    }

    private static void assertNumbers(List<Memory> memories, Integer... expected) {
        List<Integer> found = memories.stream().map(memory -> memory.data().getInt(NUMBER)).collect(Collectors.toList());
        assertTrue(found.equals(ImmutableList.copyOf(expected)), "expected " + ImmutableList.copyOf(expected) + ", found " + found);
    }

    private static void assertTrue(boolean condition, String expectation) {
        if (!condition) {
            throw new AssertionError(expectation);
        }
    }

    private static CompoundTag numbered(int number) {
        CompoundTag data = new CompoundTag();
        data.putInt(NUMBER, number);
        return data;
    }

    private static Participant alex(UUID uuid) {
        return new Participant(Participant.PLAYER, uuid, new ResourceLocation("player"), Optional.of("Alex"));
    }

    private static WorldMemories emptyWorld(MinecraftServer server) {
        return WorldMemories.load(new CompoundTag(), server);
    }

    private static DimensionDataStorage storage(Path folder, MinecraftServer server) {
        return new DimensionDataStorage(folder.toFile(), server.getFixerUpper());
    }

    private static Path temporaryFolder() {
        try {
            return Files.createTempDirectory("everlore");
        } catch (IOException failure) {
            throw new UncheckedIOException(failure);
        }
    }

    private static ResourceLocation id(String path) {
        return new ResourceLocation("everlore_test", path);
    }
}
