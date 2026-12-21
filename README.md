# Server Folders

A new (probbably) take on Minecraft's Multiplayer screen

## Features

- **Folders** with custom names and colours (click the dot on a panel to change its colour).
- **Drag and drop** servers between folders, and reorder them inside one.
- **Movable, resizable panels** that collapse. Double-click the resize grip to reset a panel's size.
- **Pinned servers** (click the star).
- **Search** by server name or address.
- **Double-click to join.**
- **Options** for MOTD, icons, ping, player count, address, compact rows, folder counts, panel locking and snap to grid.
- **Classic view** if you want the vanilla-style list, with folder headers. Press **Modern UI** to switch back.

## Requirements

- Minecraft 1.21.11
- Fabric Loader 0.17.0 or newer
- Java 21
- Fabric API is **not** required

## Installation

1. Install Fabric Loader.
2. Put the mod `.jar` in your `mods` folder.
3. Open **Multiplayer**.

## Building from this repo

This repo doesn't include the `gradlew` scripts (becuase im an idiot), so you need Gradle installed. Use the version listed in `gradle/wrapper/gradle-wrapper.properties`.

```bash
git clone https://github.com/Corvynn/ServerFolders.git
cd ServerFolders
gradle build
```

The jar ends up in `build/libs/`.

## Your data

Folders, pins and layout are saved to `config/server_folders.json`. The mod keeps its organisation there rather than in `servers.dat`. While you have any folders or pins, vanilla's manual server reordering is turned off.

## Licence

MIT (as declared in `fabric.mod.json`).

<sub>For transparancy, Claude was used to assist in the development / debugging assistant of this qwq</sub>
