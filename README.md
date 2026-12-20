# One For All

One menu for the settings of all your Hypixel SkyBlock mods.

One For All is a client-side Fabric mod for **Minecraft 26.2**. It reads the settings of the SkyBlock mods you have installed and puts them all in one searchable menu. They're sorted by what they're for (Mining, Dungeons, Garden, Diana and so on) instead of by which mod they come from. Each feature gets one switch, and its extra options sit on its own page.

Open it with **Right Shift**, `/oneforall` or `/ofa`. Add a search after the command to jump straight to results, for example `/ofa croesus`.

## Supported mods

| Mod | How it's read |
|---|---|
| SkyHanni | MoulConfig |
| Skyblocker | YACL |
| Feesh, SkyOcean | ResourcefulConfig |
| Skyblock Overhaul (SBO) | its own config system |
| Butcher | its own config fields |
| Odin | its module list |

Other mods that use YACL or ResourcefulConfig usually show up too.

## Features

- **Search** across every mod at once.
- **One switch per feature.** If two mods do the same thing, you pick which one runs it, and the other gets switched off.
- **Conflict warnings** when the same feature is on in two mods at once.
- **Favourites**: star any feature and it shows at the top of the sidebar.
- **Move features** you think are in the wrong category. Moves are saved.
- **Undo** for every change you make in a session, plus Ctrl+Z.
- **Config backups**: one is made automatically each game, and you can make more by hand. Restores are applied the next time the game starts.
- **Mining Tracker**: an on-screen count of the Mithril, Titanium, ores and powder you mine, with rates per hour. Enchanted items count as 160 of the base item.
- **Opens the mod's own menu** for anything the hub can't edit (colours, keybinds, HUD positions), then brings you back.

## Install

1. Install Fabric Loader 0.19 or newer and Fabric API for Minecraft 26.2.
2. Download the jar from [Releases](../../releases) and put it in your `mods` folder.

## Status

**Beta.** It has only been tested offline against stand-ins for each mod, not yet in-game across mod versions. It changes other mods' config files, so keep backups. The built-in Backups button is there for that. If a mod's tab turns red after that mod updates, the hover text and the `[One For All]` lines in `logs/latest.log` say why.

This is an unofficial mod, not made by or affiliated with the developers of any mod above. Please don't report One For All problems to them. The menu style was inspired by Butcher's menu.

## Building

```
./gradlew build
```

Needs Java 25. The jar ends up in `build/libs/`. GitHub Actions builds and tests every push to `main`. When `mod_version` in `gradle.properties` is new, it also publishes a release with the jar and that version's notes from `CHANGELOG.md`. `dev-tests/` has the offline test harness and the preview renderer (see its README).

## License

MIT. See [LICENSE](LICENSE).
