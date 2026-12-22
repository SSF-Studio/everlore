# Everlore Lib

Your world remembers.

Everlore Lib is a library for Minecraft mods. It saves what happens in a world (who died, where and why, who joined and who left) and lets other mods ask about it. On its own it does not change the game: install it because another mod needs it.

- Minecraft 1.21.1
- Fabric (with Fabric API 0.116.1 or newer), NeoForge and Forge
- Only the server needs it. Players can join without installing anything.

## For players and server owners

Put the jar for your loader in the `mods` folder. In single player, that is your own game.

Operators can run `/everlore recent` to see the latest memories, or `/everlore recent 30` to see more. Hover over a memory type to read its date and details, and click a place to prepare the teleport command.

Memories live in `data/everlore.dat` inside the world folder. If you remove a mod that saved memories, they stay in the file and the world keeps working.

## For mod developers

### What it remembers by itself

| Type | Participants | Data |
|---|---|---|
| `everlore:death` | `victim`, and `killer` if there was one | `cause`: the damage type |
| `everlore:join` | `player` | |
| `everlore:leave` | `player` | `reason`: the translation key of the disconnect message, or its text |

Each of these types keeps its newest 1000 memories.

### Adding it to your project

Everlore Lib is not in a public Maven repository yet. Build it once and put it in the local one of your computer:

```
./gradlew publishToMavenLocal
```

Then add `mavenLocal()` to your repositories and this line to your dependencies:

| Loader | Dependency |
|---|---|
| Fabric | `modImplementation 'io.github.ssfstudio:everlore-fabric-1.21.1:0.1.0'` |
| NeoForge | `implementation 'io.github.ssfstudio:everlore-neoforge-1.21.1:0.1.0'` |
| Forge | `implementation 'io.github.ssfstudio:everlore-forge-1.21.1:0.1.0'` |

Declare `everlore` as a required mod in your `fabric.mod.json`, `neoforge.mods.toml` or `mods.toml`.

### Your own memories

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

You need Java 21.

```
./gradlew build
```

The jars are in `fabric/build/libs`, `neoforge/build/libs` and `forge/build/libs`.

## License

MIT, by [SSF Studio](https://github.com/SSF-Studio).
