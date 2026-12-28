# Everlore Lib

Your world remembers.

Everlore Lib is a library for Minecraft mods. It saves what happens in a world (who died, where and why, who joined and who left) and lets other mods ask about it. On its own it does not change the game: install it because another mod needs it.

- Fabric (with Fabric API), NeoForge and Forge
- Only the server needs it. Players can join without installing anything.

| Minecraft | Fabric API | NeoForge | Forge |
|---|---|---|---|
| 26.4, 26.4.1 | 0.169.4 or newer | Yes | Yes |
| 26.1, 26.1.1, 26.1.2, 26.2, 26.3 | 0.145.1 or newer | Yes | Yes |
| 1.21.11 | 0.141.7 or newer | Yes | Yes |
| 1.21.6 to 1.21.10 | 0.128.2 or newer | Yes | Yes |
| 1.21.5 | 0.128.2 or newer | Yes | Yes |
| 1.21.2 to 1.21.4 | 0.106.1 or newer | Yes | Yes, except on 1.21.2 |
| 1.21.1 | 0.116.1 or newer | Yes | Yes |
| 1.20.1 | 0.92.0 or newer | No | Yes |
| 1.18.2 | 0.77.0 or newer | No | Yes |
| 1.16.5 | 0.42.0 or newer | No | Yes |

Each row is one jar per loader. NeoForge does not exist for 1.18.2 and 1.16.5, and Forge does not exist for 1.21.2.

## For players and server owners

Put the jar for your loader in the `mods` folder. In single player, that is your own game.

Operators can run `/everlore recent` to see the latest memories, or `/everlore recent 30` to see more. Hover over a memory type to read its date and details, and click a place to prepare the teleport command.

Memories live inside the world folder: in `data/everlore/memories.dat` from Minecraft 26.1 on, and in `data/everlore.dat` before. When you update an older world to 26.1 or newer, its memories come along. If you remove a mod that saved memories, they stay in the file and the world keeps working.

## For mod developers

### What it remembers by itself

| Type | Participants | Data |
|---|---|---|
| `everlore:death` | `victim`, and `killer` if there was one | `cause`: the damage type. On 1.18.2 and 1.16.5, which have no damage types, the name of the damage, like `mob` or `fall` |
| `everlore:join` | `player` | |
| `everlore:leave` | `player` | `reason`: the translation key of the disconnect message, or its text |

Each of these types keeps its newest 1000 memories.

### Adding it to your project

Everlore Lib is not in a public Maven repository yet. Build it once and put it in the local one of your computer:

```
./gradlew publishToMavenLocal
```

Run it in the main folder for Minecraft 1.21.1, or inside `ports/<version>` for the others.

Then add `mavenLocal()` to your repositories and this line to your dependencies:

| Loader | Dependency |
|---|---|
| Fabric | `modImplementation 'io.github.ssfstudio:everlore-fabric-1.21.1:0.1.0'` |
| NeoForge | `implementation 'io.github.ssfstudio:everlore-neoforge-1.21.1:0.1.0'` |
| Forge | `implementation 'io.github.ssfstudio:everlore-forge-1.21.1:0.1.0'` |

For another Minecraft version, replace `1.21.1` with the name of its jar: `26.4-26.4.1`, `26.1-26.3`, `1.21.11`, `1.21.6-1.21.10`, `1.21.5`, `1.21.2-1.21.4`, `1.20.1`, `1.18.2` or `1.16.5`. From 26.1 on, Fabric uses `implementation` instead of `modImplementation`. From 1.21.5 on, the version is `0.1.1` instead of `0.1.0`. On 1.20.1 and older, wrap the Forge dependency in `fg.deobf(...)`.

Declare `everlore` as a required mod in your `fabric.mod.json`, `neoforge.mods.toml` or `mods.toml`.

### Your own memories

The examples are for Minecraft 1.21.1. Everlore Lib has the same classes and methods on every version, but Minecraft renames its own: `ResourceLocation` is `Identifier` from 1.21.11 on.

Create each type once, when your mod starts. Every type has a limit, so the world file cannot grow forever.

```java
public static final MemoryType HARVEST = MemoryType.keepNewest(
        ResourceLocation.fromNamespaceAndPath("my_mod", "harvest"), 500);
```

Use `MemoryType.keepFor(id, Duration.ofHours(20))` to keep memories for an amount of time instead. It counts time while the world is running, so nothing is lost while the world is closed.

Save a memory:

```java
CompoundTag data = new CompoundTag();
data.putInt("wheat", 64);

Everlore.memories(server).remember(
        HARVEST,
        GlobalPos.of(player.serverLevel().dimension(), player.blockPosition()),
        List.of(Participant.of(Participant.PLAYER, player)),
        data);
```

Ask for memories. The newest come first:

```java
List<Memory> deathsNearby = Everlore.memories(server).recall(MemoryQuery.all()
        .type(Everlore.DEATH)
        .participant(player.getUUID())
        .near(place, 32)
        .since(Instant.now().minus(Duration.ofDays(1)))
        .limit(5));
```

Every filter is optional. `near` only looks in the dimension of the place you give it, and `where` accepts any condition of your own.

Forget the memories that match a query:

```java
Everlore.memories(server).forget(MemoryQuery.all().type(HARVEST).participant(player.getUUID()));
```

Find out when something is remembered, by any mod:

```java
Everlore.onRemember((server, memory) -> {
    if (memory.type().equals(Everlore.JOIN.id())) {
        welcomeBack(server, memory);
    }
});
```

If a listener fails, the error goes to the log and the other listeners still run. Use Everlore Lib from the server thread.

## Building

The main folder builds the mod for Minecraft 1.21.1. Every other version has its own project inside `ports`, named after the oldest Minecraft version it supports. Run this in the one you want:

```
./gradlew build
```

You need Java 25 for 26.1 and newer, Java 21 for 1.21.1 to 1.21.11, and Java 17 for 1.20.1 and older.

The jars are in `fabric/build/libs`, `neoforge/build/libs` and `forge/build/libs`.

## License

MIT, by [SSF Studio](https://github.com/SSF-Studio).
