# Changelog

## 0.5.0 (beta)

**New: Mining Tracker.** A box on screen that counts what you mine this session, with a rate per hour and a mining timer that pauses when you stop.

- Tracks Mithril, Titanium, Diamond, Gold, Iron, Coal, Lapis, Redstone and Emerald, plus Mithril, Gemstone and Glacite Powder. Only things you've actually mined get a row.
- Enchanted items count as 160 of the base item (Enchanted Diamond Block as 25,600), so a compactor doesn't throw the numbers off.
- Counts what goes into your sacks (from Hypixel's "[Sacks]" message) and what lands in your inventory. Taking items out of your sacks, or putting them in by hand, isn't counted as mining. Neither is anything that changes while a chest, trade or other menu is open.
- Powder is read from the scoreboard, or from the tab list's Powders widget when the scoreboard doesn't show it.
- Shows in the Dwarven Mines, Crystal Hollows, Mineshafts, Gold Mine and Deep Caverns, or anywhere you've mined in the last 10 minutes.
- Its settings are in the hub under Mining > Mining Tracker: on/off, position, size, per-hour rates, the timer, which items to show, and Reset. `/ofa tracker reset` resets it too.
- Counts are for this game session and start from zero after a restart.

## 0.4.0 (beta)

First release, and a beta: it hasn't been tested in-game yet. Back up your `config` folder before trying it. The built-in Backups button does this too.

**Install:** put `oneforall-0.4.0.jar` in your `mods` folder (Minecraft 26.2, Fabric Loader 0.19+, Fabric API). If you have an older `settingshub-*.jar` or `oneforall-0.3.x.jar`, remove it first.

**What's in it**
- One searchable menu for SkyHanni, Skyblocker, Feesh, SkyOcean, SBO, Butcher and Odin settings, sorted into 19 categories.
- One switch per feature. When two mods have the same feature, you pick which one runs it.
- Conflict warnings when a feature is on in two mods at once.
- Favourites, and moving features to a different category (both are saved).
- Undo list and Ctrl+Z for changes made this session.
- Config backups: one made automatically each game, plus one whenever you click. Restores happen on the next start.
- Returns to the hub after you close a mod's own menu.

**Known limits**
- SBO, Odin and Butcher are read through their internals, so an update to one of them can turn its tab red until One For All is updated. The rest of the hub keeps working.
- Built for Minecraft 26.2 only.
