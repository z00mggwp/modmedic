# modmedic

Minecraft with mods does not start? `modmedic` looks into the mods folder and tells you which file is the reason, and what to do. You do not have to start the game or read a crash report.

![The window of modmedic](docs/window.png)

It finds

- mods that are missing because another mod needs them
- mods for the wrong loader (Forge in a Fabric folder and the other way round)
- mods for another version of Minecraft
- the same mod twice
- mods that say they do not work together
- libraries that are too old or too new
- damaged downloads
- mods for players in the folder of a server

for **Fabric, Quilt, Forge and NeoForge**. Mods that are packed inside other mods are counted too.

## Use

1. Download `modmedic.jar` from [Releases](https://github.com/z00mggwp/modmedic/releases).
2. Double-click it. If nothing happens, install [Java](https://adoptium.net) 8 or newer.
3. Choose your mods folder, or drop it on the window.

It works out the loader and the version of Minecraft from your mods. If you know the version, type it in.

In a terminal, for example on a server:

```
java -jar modmedic.jar mods --server --minecraft 1.21.1
```

The exit code is 0 when nothing was found and 1 with problems, so a script can check a pack before it goes online.

Nothing is changed and nothing is sent. It only reads.

## What it cannot see

- Only what mods say about themselves is checked. Two mods can still crash together without saying so.
- Forge mods for Minecraft 1.12.2 and older use another format, which is not read yet.
- The version of the loader itself is not checked.
- If a version is written in a way that cannot be compared, `modmedic` stays silent and does not guess.

## Build

```
sh build.sh
```

This needs a JDK from version 9 on and no libraries. `sh test/real-mods.sh modmedic.jar` checks it with real mods from Modrinth.

MIT. Not an official Minecraft product, not connected with Mojang or Microsoft.
