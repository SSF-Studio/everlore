package io.github.ssfstudio.everlore;

import com.mojang.authlib.GameProfile;
import com.mojang.serialization.Codec;
import com.mojang.serialization.JsonOps;
import io.github.ssfstudio.everlore.api.Everlore;
import io.github.ssfstudio.everlore.api.Memory;
import io.github.ssfstudio.everlore.api.MemoryQuery;
import io.github.ssfstudio.everlore.api.MemoryType;
import io.github.ssfstudio.everlore.api.Participant;
import io.netty.channel.embedded.EmbeddedChannel;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.Connection;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.RegistryOps;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ParticleStatus;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.permissions.PermissionSet;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.entity.player.ChatVisiblity;
import net.minecraft.world.level.Level;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Consumer;

public final class EverloreGameTests {

    private static final String NUMBER = "number";
    private static final BlockPos SPAWN = new BlockPos(10, 64, -20);
    private static final GlobalPos OVERWORLD_SPAWN = GlobalPos.of(Level.OVERWORLD, SPAWN);

    private static final MemoryType NOTE = MemoryType.keepNewest(id("note"), 100);
    private static final MemoryType LAST_THREE = MemoryType.keepNewest(id("last_three"), 3);
    private static final MemoryType ONE_SECOND = MemoryType.keepFor(id("one_second"), Duration.ofSeconds(1));
    private static final MemoryType ANNOUNCED = MemoryType.keepNewest(id("announced"), 10);

    public static Map<Identifier, Consumer<GameTestHelper>> all() {
        return Map.ofEntries(
                test("memories_survive_save_and_load", EverloreGameTests::memoriesSurviveSaveAndLoad),
                test("memories_of_older_minecraft_are_kept", EverloreGameTests::memoriesOfOlderMinecraftAreKept),
                test("saving_does_not_convert_memories_again", EverloreGameTests::savingDoesNotConvertMemoriesAgain),
                test("memories_of_removed_mods_are_kept", EverloreGameTests::memoriesOfRemovedModsAreKept),
                test("amount_limit_keeps_the_newest", EverloreGameTests::amountLimitKeepsTheNewest),
                test("age_limit_forgets_the_oldest", EverloreGameTests::ageLimitForgetsTheOldest),
                test("near_does_not_mix_dimensions", EverloreGameTests::nearDoesNotMixDimensions),
                test("queries_combine_filters_newest_first", EverloreGameTests::queriesCombineFiltersNewestFirst),
                test("forget_removes_only_matches", EverloreGameTests::forgetRemovesOnlyMatches),
                test("stored_data_cannot_be_changed_from_outside", EverloreGameTests::storedDataCannotBeChangedFromOutside),
                test("failing_listener_does_not_stop_the_rest", EverloreGameTests::failingListenerDoesNotStopTheRest),
                test("repeated_type_is_rejected", EverloreGameTests::repeatedTypeIsRejected),
                test("player_death_is_remembered", EverloreGameTests::playerDeathIsRemembered),
                test("join_and_leave_are_remembered", EverloreGameTests::joinAndLeaveAreRemembered),
                test("command_lists_memories_for_operators", EverloreGameTests::commandListsMemoriesForOperators),
                test("command_shortens_huge_details", EverloreGameTests::commandShortensHugeDetails),
                test("command_speaks_the_language_of_the_player", EverloreGameTests::commandSpeaksTheLanguageOfThePlayer));
    }

    private static Map.Entry<Identifier, Consumer<GameTestHelper>> test(String name, Consumer<GameTestHelper> scenario) {
        return Map.entry(Identifier.fromNamespaceAndPath("everlore", name), scenario);
    }

    private static void memoriesSurviveSaveAndLoad(GameTestHelper helper) {
        CompoundTag data = numbered(7);
        data.putByte("small", (byte) 1);
        data.putFloat("decimal", 2.5F);
        WorldMemories saved = emptyWorld(helper);
        Memory first = saved.remember(NOTE, OVERWORLD_SPAWN, List.of(alex(UUID.randomUUID())), data);
        Memory second = saved.remember(NOTE, GlobalPos.of(Level.NETHER, SPAWN), List.of(), new CompoundTag());
        Codec<WorldMemories> codec = WorldMemories.codec(server(helper));
        RegistryOps<Tag> format = helper.getLevel().registryAccess().createSerializationContext(NbtOps.INSTANCE);
        CompoundTag file = new CompoundTag();
        file.put("data", codec.encodeStart(format, saved).getOrThrow());
        WorldMemories loaded = codec.parse(format, throughDisk(file).get("data")).getOrThrow();
        helper.assertTrue(loaded.recall(MemoryQuery.all()).equals(List.of(second, first)), "both memories come back identical");
        helper.assertTrue(loaded.save().equals(saved.save()), "the file does not change by itself");
        helper.succeed();
    }

    private static void memoriesOfOlderMinecraftAreKept(GameTestHelper helper) {
        WorldMemories older = emptyWorld(helper);
        Memory memory = older.remember(NOTE, OVERWORLD_SPAWN, List.of(alex(UUID.randomUUID())), numbered(1));
        CompoundTag file = new CompoundTag();
        file.put("data", older.save());
        Path path = temporaryFile();
        write(file, path);
        WorldMemories upgraded = WorldMemories.fromOlderMinecraft(path, server(helper));
        helper.assertTrue(upgraded.recall(MemoryQuery.all()).equals(List.of(memory)), "the memories of the older file are read");
        WorldMemories fresh = WorldMemories.fromOlderMinecraft(path.resolveSibling("missing.dat"), server(helper));
        helper.assertTrue(fresh.recall(MemoryQuery.all()).isEmpty(), "a new world starts empty");
        helper.succeed();
    }

    private static void savingDoesNotConvertMemoriesAgain(GameTestHelper helper) {
        WorldMemories world = emptyWorld(helper);
        world.remember(NOTE, OVERWORLD_SPAWN, List.of(alex(UUID.randomUUID())), numbered(1));
        Codec<WorldMemories> codec = WorldMemories.codec(server(helper));
        RegistryOps<Tag> format = helper.getLevel().registryAccess().createSerializationContext(NbtOps.INSTANCE);
        CompoundTag saved = (CompoundTag) codec.encodeStart(format, world).getOrThrow();
        Tag ready = world.save().getListOrEmpty("memories").get(0);
        helper.assertTrue(saved.getListOrEmpty("memories").get(0) == ready, "the memory is written as it was already converted");
        helper.assertTrue(codec.encodeStart(JsonOps.INSTANCE, world).equals(CompoundTag.CODEC.encodeStart(JsonOps.INSTANCE, world.save())), "other formats still convert it");
        helper.succeed();
    }

    private static void memoriesOfRemovedModsAreKept(GameTestHelper helper) {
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

        WorldMemories world = WorldMemories.load(file, server(helper));
        for (int number = 0; number < 5; number++) {
            world.remember(LAST_THREE, OVERWORLD_SPAWN, List.of(), numbered(number));
        }
        ListTag saved = world.save().getListOrEmpty("memories");
        helper.assertTrue(saved.contains(ritual), "a memory of a removed mod is saved untouched");
        helper.assertTrue(saved.contains(unreadable), "an unreadable memory is saved untouched");
        helper.assertTrue(saved.size() == 5, "only the limited type was trimmed, found " + saved.size());
        helper.succeed();
    }

    private static void amountLimitKeepsTheNewest(GameTestHelper helper) {
        WorldMemories world = emptyWorld(helper);
        world.remember(NOTE, OVERWORLD_SPAWN, List.of(), numbered(99));
        for (int number = 0; number < 5; number++) {
            world.remember(LAST_THREE, OVERWORLD_SPAWN, List.of(), numbered(number));
        }
        assertNumbers(helper, world.recall(MemoryQuery.all().type(LAST_THREE)), 4, 3, 2);
        assertNumbers(helper, world.recall(MemoryQuery.all().type(NOTE)), 99);
        helper.succeed();
    }

    private static void ageLimitForgetsTheOldest(GameTestHelper helper) {
        WorldMemories world = emptyWorld(helper);
        world.remember(NOTE, OVERWORLD_SPAWN, List.of(), numbered(1));
        world.remember(ONE_SECOND, OVERWORLD_SPAWN, List.of(), numbered(2));
        assertNumbers(helper, world.recall(MemoryQuery.all()), 2, 1);
        helper.runAfterDelay(30, () -> {
            assertNumbers(helper, world.recall(MemoryQuery.all()), 1);
            world.remember(ONE_SECOND, OVERWORLD_SPAWN, List.of(), numbered(3));
            int stored = world.save().getListOrEmpty("memories").size();
            helper.assertTrue(stored == 2, "the expired memory leaves the file, found " + stored);
            helper.succeed();
        });
    }

    private static void nearDoesNotMixDimensions(GameTestHelper helper) {
        WorldMemories world = emptyWorld(helper);
        world.remember(NOTE, OVERWORLD_SPAWN, List.of(), numbered(1));
        world.remember(NOTE, GlobalPos.of(Level.NETHER, SPAWN), List.of(), numbered(2));
        world.remember(NOTE, GlobalPos.of(Level.OVERWORLD, SPAWN.east(5)), List.of(), numbered(3));
        world.remember(NOTE, GlobalPos.of(Level.OVERWORLD, SPAWN.east(50)), List.of(), numbered(4));
        assertNumbers(helper, world.recall(MemoryQuery.all().near(OVERWORLD_SPAWN, 16)), 3, 1);
        assertNumbers(helper, world.recall(MemoryQuery.all().near(GlobalPos.of(Level.NETHER, SPAWN), 16)), 2);
        helper.succeed();
    }

    private static void queriesCombineFiltersNewestFirst(GameTestHelper helper) {
        WorldMemories world = emptyWorld(helper);
        UUID alex = UUID.randomUUID();
        world.remember(NOTE, OVERWORLD_SPAWN, List.of(alex(alex)), numbered(1));
        world.remember(NOTE, OVERWORLD_SPAWN, List.of(alex(UUID.randomUUID())), numbered(2));
        world.remember(LAST_THREE, OVERWORLD_SPAWN, List.of(alex(alex)), numbered(3));
        Memory last = world.remember(NOTE, OVERWORLD_SPAWN, List.of(alex(alex)), numbered(4));
        assertNumbers(helper, world.recall(MemoryQuery.all()), 4, 3, 2, 1);
        assertNumbers(helper, world.recall(MemoryQuery.all().participant(alex)), 4, 3, 1);
        assertNumbers(helper, world.recall(MemoryQuery.all().participant(alex).type(NOTE)), 4, 1);
        assertNumbers(helper, world.recall(MemoryQuery.all().participant(alex).type(NOTE).limit(1)), 4);
        assertNumbers(helper, world.recall(MemoryQuery.all().where(memory -> memory.data().getIntOr(NUMBER, 0) < 3)), 2, 1);
        assertNumbers(helper, world.recall(MemoryQuery.all().type(NOTE).since(last.date())).subList(0, 1), 4);
        assertNumbers(helper, world.recall(MemoryQuery.all().since(Instant.now().plusSeconds(60))));
        helper.succeed();
    }

    private static void forgetRemovesOnlyMatches(GameTestHelper helper) {
        WorldMemories world = emptyWorld(helper);
        UUID alex = UUID.randomUUID();
        world.remember(NOTE, OVERWORLD_SPAWN, List.of(alex(alex)), numbered(1));
        world.remember(NOTE, OVERWORLD_SPAWN, List.of(), numbered(2));
        world.remember(NOTE, OVERWORLD_SPAWN, List.of(alex(alex)), numbered(3));
        helper.assertTrue(world.forget(MemoryQuery.all().participant(alex)) == 2, "two memories are forgotten");
        assertNumbers(helper, world.recall(MemoryQuery.all()), 2);
        helper.assertTrue(world.forget(MemoryQuery.all().participant(alex)) == 0, "nothing is left to forget");
        helper.succeed();
    }

    private static void storedDataCannotBeChangedFromOutside(GameTestHelper helper) {
        WorldMemories world = emptyWorld(helper);
        CompoundTag data = numbered(1);
        Memory memory = world.remember(NOTE, OVERWORLD_SPAWN, List.of(), data);
        data.putInt(NUMBER, 2);
        memory.data().putInt(NUMBER, 3);
        assertNumbers(helper, world.recall(MemoryQuery.all()), 1);
        helper.succeed();
    }

    private static void failingListenerDoesNotStopTheRest(GameTestHelper helper) {
        List<Memory> heard = new ArrayList<>();
        Everlore.onRemember((server, memory) -> {
            if (memory.type().equals(ANNOUNCED.id())) {
                throw new IllegalStateException("expected failure of a test listener");
            }
        });
        Everlore.onRemember((server, memory) -> {
            if (memory.type().equals(ANNOUNCED.id())) {
                heard.add(memory);
            }
        });
        Memory memory = emptyWorld(helper).remember(ANNOUNCED, OVERWORLD_SPAWN, List.of(), numbered(1));
        helper.assertTrue(heard.equals(List.of(memory)), "the second listener still hears the memory");
        helper.succeed();
    }

    private static void repeatedTypeIsRejected(GameTestHelper helper) {
        try {
            MemoryType.keepNewest(NOTE.id(), 1);
        } catch (IllegalStateException expected) {
            helper.succeed();
            return;
        }
        helper.fail("two mods must not share a memory type");
    }

    private static void playerDeathIsRemembered(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        Zombie zombie = helper.spawnWithNoFreeWill(zombieType(), new BlockPos(1, 2, 1));
        player.snapTo(zombie.position());
        player.die(helper.getLevel().damageSources().mobAttack(zombie));
        List<Memory> deaths = memoriesOf(helper, player, Everlore.DEATH);
        helper.assertTrue(deaths.size() == 1, "one death is remembered, found " + deaths.size());
        Memory death = deaths.getFirst();
        Participant victim = death.participants().get(0);
        Participant killer = death.participants().get(1);
        helper.assertTrue(victim.role().equals(Participant.VICTIM) && victim.uuid().equals(player.getUUID()), "the player is the victim");
        helper.assertTrue(victim.name().equals(Optional.of("test-mock-player")), "the victim keeps the player name");
        helper.assertTrue(killer.role().equals(Participant.KILLER) && killer.uuid().equals(zombie.getUUID()), "the zombie is the killer");
        helper.assertTrue(killer.entityType().equals(Identifier.withDefaultNamespace("zombie")), "the killer keeps its entity type");
        helper.assertTrue(death.data().getStringOr(Everlore.DEATH_CAUSE, "").equals("minecraft:mob_attack"), "the cause is the damage type");
        helper.assertTrue(death.place().equals(GlobalPos.of(helper.getLevel().dimension(), player.blockPosition())), "the place is where the player died");
        helper.succeed();
    }

    private static void joinAndLeaveAreRemembered(GameTestHelper helper) {
        CommonListenerCookie cookie = CommonListenerCookie.createInitial(new GameProfile(UUID.randomUUID(), "test-mock-player"), false);
        ServerPlayer player = new ServerPlayer(server(helper), helper.getLevel(), cookie.gameProfile(), cookie.clientInformation());
        Connection connection = new Connection(PacketFlow.SERVERBOUND);
        new EmbeddedChannel(connection);
        server(helper).getPlayerList().placeNewPlayer(connection, player, cookie);
        helper.assertTrue(memoriesOf(helper, player, Everlore.JOIN).size() == 1, "the join is remembered");
        helper.assertTrue(memoriesOf(helper, player, Everlore.LEAVE).isEmpty(), "nobody left yet");
        player.connection.disconnect(Component.translatable("disconnect.timeout"));
        connection.handleDisconnection();
        helper.succeedWhen(() -> {
            List<Memory> leaves = memoriesOf(helper, player, Everlore.LEAVE);
            helper.assertTrue(leaves.size() == 1, "one leave is remembered, found " + leaves.size());
            String reason = leaves.getFirst().data().getStringOr(Everlore.LEAVE_REASON, "");
            helper.assertTrue(reason.equals("disconnect.timeout"), "the reason is kept, found " + reason);
        });
    }

    private static void commandListsMemoriesForOperators(GameTestHelper helper) {
        MinecraftServer server = server(helper);
        CommandSourceStack operator = server.createCommandSourceStack();
        Everlore.memories(server).remember(NOTE, OVERWORLD_SPAWN, List.of(alex(UUID.randomUUID())), numbered(1));
        Everlore.memories(server).remember(NOTE, OVERWORLD_SPAWN, List.of(), new CompoundTag());
        helper.assertTrue(resultsOf("everlore recent 2", operator).equals(List.of(2)), "the command lists two memories");
        CommandSourceStack stranger = operator.withPermission(PermissionSet.NO_PERMISSIONS);
        helper.assertTrue(resultsOf("everlore recent", stranger).isEmpty(), "only operators can use the command");
        helper.succeed();
    }

    private static List<Integer> resultsOf(String command, CommandSourceStack source) {
        List<Integer> results = new ArrayList<>();
        source.getServer().getCommands().performPrefixedCommand(source.withCallback((success, result) -> results.add(result)), command);
        return results;
    }

    private static void commandShortensHugeDetails(GameTestHelper helper) {
        CompoundTag data = new CompoundTag();
        data.putString("text", "x".repeat(100_000));
        Memory memory = emptyWorld(helper).remember(NOTE, OVERWORLD_SPAWN, List.of(), data);
        Component line = EverloreCommand.describe(memory, server(helper).createCommandSourceStack());
        int sent = ComponentSerialization.CODEC.encodeStart(JsonOps.INSTANCE, line).getOrThrow().toString().length();
        helper.assertTrue(sent < 3_000, "huge details never reach the client, found " + sent);
        helper.succeed();
    }

    private static void commandSpeaksTheLanguageOfThePlayer(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        String english = Message.NOTHING.inLanguageOf(player.createCommandSourceStack()).getString();
        player.updateOptions(new ClientInformation("es_mx", 2, ChatVisiblity.FULL, true, 0, HumanoidArm.RIGHT, false, false, ParticleStatus.ALL));
        String spanish = Message.NOTHING.inLanguageOf(player.createCommandSourceStack()).getString();
        String ago = Message.AGO.inLanguageOf(player.createCommandSourceStack(), "2 min").getString();
        helper.assertTrue(english.equals("This world has no memories yet."), "English by default, found " + english);
        helper.assertTrue(spanish.equals("Este mundo todavía no tiene recuerdos."), "Spanish for Spanish clients, found " + spanish);
        helper.assertTrue(ago.equals("hace 2 min"), "arguments are filled in, found " + ago);
        helper.succeed();
    }

    private static List<Memory> memoriesOf(GameTestHelper helper, ServerPlayer player, MemoryType type) {
        return Everlore.memories(server(helper)).recall(MemoryQuery.all().type(type).participant(player.getUUID()));
    }

    private static void assertNumbers(GameTestHelper helper, List<Memory> memories, Integer... expected) {
        List<Integer> found = memories.stream().map(memory -> memory.data().getIntOr(NUMBER, 0)).toList();
        helper.assertTrue(found.equals(List.of(expected)), "expected " + List.of(expected) + ", found " + found);
    }

    private static CompoundTag numbered(int number) {
        CompoundTag data = new CompoundTag();
        data.putInt(NUMBER, number);
        return data;
    }

    private static Participant alex(UUID uuid) {
        return new Participant(Participant.PLAYER, uuid, Identifier.withDefaultNamespace("player"), Optional.of("Alex"));
    }

    private static WorldMemories emptyWorld(GameTestHelper helper) {
        return WorldMemories.load(new CompoundTag(), server(helper));
    }

    private static MinecraftServer server(GameTestHelper helper) {
        return helper.getLevel().getServer();
    }

    private static CompoundTag throughDisk(CompoundTag tag) {
        Path file = temporaryFile();
        write(tag, file);
        try {
            return NbtIo.readCompressed(file, NbtAccounter.unlimitedHeap());
        } catch (IOException failure) {
            throw new UncheckedIOException(failure);
        }
    }

    private static void write(CompoundTag tag, Path file) {
        try {
            NbtIo.writeCompressed(tag, file);
        } catch (IOException failure) {
            throw new UncheckedIOException(failure);
        }
    }

    private static Path temporaryFile() {
        try {
            return Files.createTempDirectory("everlore").resolve("everlore.dat");
        } catch (IOException failure) {
            throw new UncheckedIOException(failure);
        }
    }

    @SuppressWarnings("unchecked")
    private static EntityType<Zombie> zombieType() {
        return (EntityType<Zombie>) BuiltInRegistries.ENTITY_TYPE.getValue(Identifier.withDefaultNamespace("zombie"));
    }

    private static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath("everlore_test", path);
    }
}
