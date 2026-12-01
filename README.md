# Sayori Client
## Note: This project is literally just Yuri Client plus a bunch of additions by Claude AI.

**Sayori is a fork of [Yuri](https://github.com/unleg1t/Yuri), a clean OptiFine 1.8.9-based Minecraft hacked client, rebranded around Sayori with a new Liquid Glass UI, 30+ extra modules, and a heavily upgraded Bed Wars toolkit.**

<img width="400" src="readme-images/demo_screenshot.png"> <img width="400" src="readme-images/demo_screenshot2.png">
<img width="400" src="readme-images/demo_screenshot3.png">

---

## Download & Play (Windows)

1. Go to the [latest release](https://github.com/illumina9000/Sayori/releases/latest) and download **Sayori-windows.zip**.
2. Extract the zip anywhere.
3. Double-click **launch.bat**.

Java is bundled, so there is nothing else to install. Log in to your account from the in-game Account Manager.

---

## What's new in Sayori

| Area | Details |
|------|---------|
| Rebrand | Sayori name, logo, splash, menu art and coral/rose default theme. Configs, binds and file paths stay `Yuri/...`, so old Yuri configs still load. |
| Liquid Glass UI | New default UI style (ClickGUI > UI Style; `Classic` keeps the old look). Frosted, refractive glass panels for the click GUI, main menu, alt manager, notifications, ModuleList, HUD panels and vanilla buttons. Tint, opacity, frost, rim light, grain and refraction are all adjustable. |
| Sayori Chat | Desktop-companion style chat box with Sayori portraits that change with her mood (idle, happy, worried when you take damage, scared when you die). |
| Click GUI | Search column ("Query something..."), config popup menu (Save / Load / Delete), crisper hi-res font rendering. |
| HUD resize | In chat edit mode, drag the corner handle on any HUD element to scale it. Right-click for Center / Reset size. |
| Bed Wars Utils | Rebuilt into features: FKDR / WLR stats (with `.stats` command), team panel, incoming-enemy and bed alarms, chaser panel, enemy gear tracker, upgrade timers, kill-streak / invis / sweat alerts, resource counter. |
| Targeting | Every targeting module is players-only and shares one team switch (IgnoreTeam). |

### Added modules

| Category | Modules |
|----------|---------|
| Combat | Auto Pearl, Knockback Delay, Throw Debuff |
| Ghost | Jump Reset, Right Clicker, Silent Aura, W Tap |
| Movement | Freecam, Parkour |
| Player | Armor Switch, Auto Hotbar, Auto Void, Fake Lag, Inventory Fill |
| Misc | Anti AFK, Auto Fish, IgnoreTeam, Murderer Finder, Panic |
| Render | Anti Debuff, Arrows, Bed Plates, Explosions, Fullbright, Health, Indicators, Item ESP, ModuleList, Notify, Projectiles, Prop Hunt, Search, Spawner Finder, Tracers, Xray |

---

<details>
<summary>Building from source (developers)</summary>

Requires Java JDK 8+ and Git. Open the project in IntelliJ IDEA, make a `run` folder, and create an Application run configuration with main class `Start`, module `Yuri.main`, and working directory `run`. Build the jar with `./gradlew shadowJar`.

The Sayori branding images in `src/main/resources/assets/minecraft/yuri/gui` are generated from `art/` by `tools/SayoriAssets.java` (usage is in the file header).

</details>

---

## Credits

Sayori is built on [Yuri](https://github.com/unleg1t/Yuri) by unlegit and its contributors.

## Disclaimer

Multiple other hacked client source code snippets were legally used in the making of this client.

If you encounter any bugs please make an issue with what the issue is and how to replicate this bug.

## Contributing

| Step | Action |
|------|--------|
| 1    | Fork the repository |
| 2    | Create a new branch: `git checkout -b feature/my-feature` |
| 3    | Make your changes |
| 4    | Commit: `git commit -m "Add my feature"` |
| 5    | Push: `git push origin feature/my-feature` |
| 6    | Open a pull request |

---

## License

Licensed under the [AGPL-3.0 License](LICENSE).

This program is free software: you can redistribute it and/or modify it under the terms of the GNU Affero General Public License as published by the Free Software Foundation, either version 3 of the License, or (at your option) any later version.
