# ZenX (Fabric, Minecraft 1.21.11, client-side)

Features (all OFF by default): Pearl Catch, Spear Lunge, Auto Mace Smash.

* Menu: press **V** (toggle), `/zenx open`, or tap the **ZenX** button shown on the pause menu and the
  inventory screen (top-left). On PojavLauncher you can also map any on-screen control button to the
  keyboard key **V** in the control editor.
* Commands: `/zenx open`, `/zenx pearlcatch on|off`, `/zenx spearlunge on|off`, `/zenx automace on|off`, `/zenx status`
* Settings are saved in `config/zenx.json` (activation speed 1-10, minimum smash height, advanced `boostStrength`).

## Build
GitHub: push this folder to a repository (Actions runs automatically) -> open the run -> download the
`ZenX-mod` artifact -> unzip -> put `zenx-1.0.0.jar` in your `mods` folder together with Fabric API.

Local: install JDK 21 and Gradle 9.2+, then run `gradle build`. The JAR is in `build/libs/`.

## Notes
* Spear Lunge: left click while aiming at an entity or open air swaps to the hotbar spear and back. Clicks aimed
  at a block are left alone so mining still works with your tool.
* Auto Mace Smash: hold the mace; it attacks when your crosshair is on another player, you are falling (> 1.5 blocks)
  and at least "Min Smash Height" blocks above the ground. The server applies the normal smash rules.
* Pearl Catch: needs a Wind Charge in the hotbar. Throw a pearl; the mod predicts the pearl's flight and throws
  the Wind Charge at the best moment. Steep upward throw = vertical catch, otherwise horizontal catch.
  If catches land slightly early/late, adjust `boostStrength` in `config/zenx.json`.
