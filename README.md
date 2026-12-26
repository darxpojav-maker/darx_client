# DARX CLIENT (Minecraft 1.21.11, Fabric)

**Status: source only. This code has not been compiled or tested in game.**

## Build the JAR
Cloud (no setup): create a GitHub repository, upload the contents of this folder
(including `.github`), open Actions > Build DARX CLIENT, and download the artifact.

Local: install JDK 21 and Gradle 9.2.1, then run `gradle build`.
Output: `build/libs/DARX-CLIENT-1.0.0.jar` (rename to `DARX CLIENT.jar` if you like).

## Install
1. Install Fabric Loader 0.18.4+ for 1.21.11.
2. Put Fabric API (0.141.3+1.21.11) and the DARX JAR in `.minecraft/mods`.

## Use
- Right Shift opens the ClickGUI.
- Right click a module (or click its left edge) to toggle it.
- Click "Key" to bind; Esc or Delete clears. Sort, Fast Swap and Macros run on their key.
- Drag the HUD while the GUI is open.
- Macro steps: `1`-`9` slot, `a` attack hostile mob, `u` use item.
- Settings are saved to `config/darx.json`.

## Limits
Combat, damage, inventory and macro modules work only in your own single-player
world that is not open to LAN. They do not work on servers, by design.
Damage modules add an attack-damage bonus on the integrated server.
