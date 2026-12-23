> **Note:** This project is no longer actively developed. The code and releases stay available.

# modmedic

Minecraft with mods does not start? `modmedic` looks into the mods folder and tells you which file is the reason, and what to do. You do not have to start the game or read a crash report.

![The mods folder as an inventory. Mods that make trouble are marked red, the reasons are next to it.](docs/window.png)

(The mods in the picture are made up.)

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

1. On Windows, download `modmedic-windows.zip` from [Releases](https://github.com/z00mggwp/modmedic/releases), unpack it and start `modmedic.exe`. It brings its own Java. Elsewhere, download `modmedic.jar` and double-click it. That needs [Java](https://adoptium.net) 8 or newer.
2. Drop your mods folder on the window.

Every mod is a slot with its own picture. Hold the mouse over a problem to see which ones it is about.

It works out the loader and the version of Minecraft from your mods. If that is wrong, change it at the top right.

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
