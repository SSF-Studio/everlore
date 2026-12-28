# Changelog

## 0.1.1

For Minecraft 1.21.5 to 26.4.1. Older versions do not have this problem and stay on 0.1.0.

- Saving a world with many memories is faster: Minecraft no longer converts every memory again on each autosave

## 0.1.0

First version, for Minecraft 1.16.5 to 26.4.1 on Fabric, NeoForge and Forge.

- Remembers player deaths, joins and leaves: who, where, when and why
- Other mods can save their own memories, ask for them, forget them and find out when something is remembered
- Every type of memory has a limit, by amount or by time played, so the world file cannot grow forever
- The memories of a mod you remove stay in the world
- `/everlore recent` shows operators the latest memories, in English or Spanish
- Only the server needs it. Players can join without installing anything
