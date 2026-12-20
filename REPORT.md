# One For All 0.4.0

The jar is `build/libs/oneforall-0.4.0.jar`. It builds against the real Minecraft 26.2 and Fabric API with no errors, and all 120 harness checks pass. It still hasn't been run in-game, so treat the first launch as the real test.

## What changed in 0.4.0

- **Favourites.** Every card has a small star just left of the mod names. It shows when you hover, and stays gold once you click it. "Favourites" sits at the top of the sidebar and lists everything you starred, from every category. Stars are saved in `config/oneforall/favourites.txt`.
- **Right-click menu on every feature.** Star or unstar it, move it to another category, put it back where it started, pick which mod runs it (for shared features), or open it in any of its mods' own menus. Right-click used to jump straight into the mod's menu. That's now one option in the list.
- **Fix wrong categories yourself.** "Move to another category..." opens a picker: topics on the left, subcategories on the right, with "here now" and "where it started" marked. Moves are saved in `config/oneforall/categories.txt` and stick after restarts. You can undo one with "Put back".
- **Coming back to the hub.** After you open a feature in SkyHanni's, Odin's or any other mod's own menu and close it, you land back in the hub instead of in the game. Menus that already went back on their own still do. If the menu never opens, the hub stops waiting after 2 seconds.
- **Undo.** The "Undo (N)" button in the header lists everything you changed this session, newest first, with what it was before and after. Each row has its own Undo, and there's also Undo last and Undo all (Undo all asks twice). Ctrl+Z undoes the last change. Dragging a slider counts as one change, not fifty. Picking which mod runs a feature counts as one change too, so one Ctrl+Z puts both mods back. Undo still works after you've been into a mod's menu and back.
- **Conflict warnings.** If a feature is switched on in two mods at once (say Croesus in both Skyblocker and Odin), its card gets a red outline and a "Conflict:" line. A red "N conflicts" button appears in the header, and a Conflicts entry appears in the sidebar. Clicking the switch on a conflicting card asks which mod should keep it, instead of turning it off everywhere.
- **Config backups.** "Backups" in the header. One backup is made by itself the first time you open the hub each game, and the last 5 of those are kept. "Back up now" makes one whenever you want. They're zips in `config/oneforall/backups`. Restore needs two clicks and happens **the next time Minecraft starts**, before any mod reads its config. It has to work that way, because mods hold their settings in memory and would write the old ones back over a restore made while the game runs. Your current files are zipped first ("before a restore") in case you change your mind. A pending restore can be cancelled from the same popup.

### Things to know about the new stuff

- **Backups only include settings files.** That means .json, .toml, .txt and the like, from config files and folders named after your Skyblock mods (`skyhanni/`, `odin.json`, `skyblocker...` and so on). The popup lists exactly what's covered. SkyHanni and Skyblocker keep whole downloaded item repos inside their config folders. Those are skipped, along with caches, logs and anything over 5 MB, because they'd make every backup huge and the mods download them again anyway. If a mod you care about isn't in the "Covers" list, its config file isn't named after its mod id. Tell me the file name and I'll add it.
- **A restore can't break out of the config folder.** Files in a zip that point outside `config/`, or into One For All's own folder, are skipped. That's covered by a test.
- **Moving a feature only changes where One For All shows it.** It doesn't touch the mod.
- **Undo history is for this session only.** It's cleared when you quit the game. It covers changes made in the hub, not ones made inside a mod's own menu.
- **Return-to-hub tracks screens, not the mod.** If a mod's menu opens a second screen of its own (a colour picker, say) and you close everything, you still come back to the hub. If you close a mod menu and actually wanted the game, press Esc once more.

## What changed in 0.3.0

- **New name: One For All.** The mod id is now `oneforall`, so the game treats it as a different mod from Settings Hub. Remove the old jar, or you'll have both installed and both answering Right Shift.
- **Logo** (pixel art since 0.3.1): "OFA" in gold Minecraft-title letters over a hotbar of six coloured slots, on a dark stone tile. Drawn on a 32 x 32 grid and scaled up 8x without smoothing, so it stays sharp. It's `assets/oneforall/icon.png`, referenced from `fabric.mod.json`. Mod Menu shows it next to the mod, and the Modrinth app shows it in the profile's content list, since both read the icon from the jar.
- **Commands:** `/oneforall [search]`, or `/ofa [search]` for short. The keybind is listed in Controls as "Open One For All" (still Right Shift).

## What changed in 0.2.0

**The menu is laid out like SkyHanni's config, styled like Butcher's.** Instead of one long list of raw settings, there's a "Categories" panel on the left (Mining, Dungeons, Garden, Diana, Slayers and so on, 19 in total). Each one expands into subcategories, for example Mining opens into HotM & Powder, Commissions, Dwarven Mines, Crystal Hollows, Glacite & Mineshafts and Mining Events. The right side shows dark cards with a coloured bar for the mod, an item icon, the title and a pill switch. Mod tabs run along the top with a gold underline, and the version sits bottom right.

**One button per feature, not one row per setting.** The hub now groups each mod's settings into features: the main on/off switch is the card, and everything else (colours, ranges, sub-options) sits behind the ▸ arrow on that feature's page. It uses each mod's own structure to do it:

| Mod | What counts as one feature |
|---|---|
| SkyHanni | An accordion box with a `@FeatureToggle` switch. SkyHanni marks its 900-odd main switches this way. |
| Skyblocker | A YACL group with a clear main switch. Groups that are just buckets ("Crystal Hollows") get split into their separate features. |
| Feesh, SkyOcean | Separator sections and object boxes in ResourcefulConfig. |
| SBO | A setting plus the ones below it that need it switched on, the way SBO indents them. SBO's switchable boxes (like "Rare Mobs") get their own switch. |
| Butcher | Each cutscene or pop-up (Vanguard, Diana, each slayer, Nucleus, Scatha...). Grouped from the field names, since Butcher has no names at runtime. Sliders now use the same ranges Butcher's menu allows. |
| Odin | Each module. The module switch is the card, its settings are the options, Odin's dropdown headers become sections. |

**Odin is supported.** Switching a module goes through Odin's own `toggle()`, so its enable and disable code runs, same as clicking it in Odin's GUI. "Open in mod" opens Odin's click GUI with the module typed into its search.

**When two mods do the same thing, you pick which one runs it.** Croesus Helper (Skyblocker and Odin), Leap Menu, Terminal Solver, Blood Camp Helper, Door Highlight, Powder Tracker and Metal Detector Solver currently show as one card with both mods' tags. Turning it on asks "Who should run it?", and picking one switches the other off, so you don't get two overlays fighting. The feature page has tabs for each mod's version and a "Use X's" button to swap later.

## Honest caveats

- **Sorting into categories is keyword-based.** It reads each feature's category, group, name and description and scores them against keywords for each topic. On the real SkyHanni and Odin data about 1,400 features land somewhere sensible, but some will be in the wrong place or in a topic's "General" bucket. Search still finds everything regardless of where it's filed.
- **Merging duplicates only happens when I'm confident.** Seven known pairs, plus automatic merges when two mods have an on/off switch with the same name in the same topic. Features that do the same thing under different names stay separate. Tell me any you spot and they're one line each to add.
- **The screenshots you saw were previews**, drawn by the same layout code but through a Java image renderer with sample data, not taken in-game. Fonts, icons and the blur behind the menu may look a bit different in the real thing.
- **Not tested against your real mod jars.** Same as before: I can't download them here, so every adapter is tested against fakes built from each mod's GitHub source. Odin was checked against tag 0.3.6 (the last 26.2 build). If your Odin is newer and targets 26.3, it won't load on 26.2 anyway.
- **SBO's box switches**: if you switch a whole box like "Rare Mobs" off, the settings inside still show their saved values in the hub, even though SBO treats them as off. Their descriptions say so.

## What was verified

- Real Gradle build against Minecraft 26.2, Fabric Loader 0.19.3, Fabric API 0.152.1+26.2: no errors. All the new drawing calls (item icons, bold text, scissor clipping, tooltips) exist with those exact signatures in 26.2.
- 120 harness checks pass (108 in the main suite, 12 for YACL). The 29 new ones cover conflicts, undo (slider merging, choice batches, cycling back, single rows, undo all), favourites and moves surviving a restart and a rebuild, and backups (only settings files included, restore, cancel, the safety zip, tampered zips). Two bugs were caught and fixed this way: slider drags weren't merging into one change, and two restores in the same second would have overwritten each other's safety zip.
- Earlier checks: the original adapter checks, plus new ones for Odin (module toggling runs onEnable/onDisable, number ranges, selectors, dropdown sections, hidden and dev settings skipped), SBO nesting, Butcher grouping and the Scatha on/off switch, SkyHanni feature toggles, and feature-level checks (Croesus merging, choosing Odin turns Skyblocker's version off, Butcher's Vanguard landing in Mining).

## How to test it

1. Remove `oneforall-0.3.1.jar` (and any old `settingshub-*.jar`) from the profile's mods folder and add `oneforall-0.4.0.jar`.
2. Launch, press Right Shift or type `/ofa`. `/ofa croesus` opens straight to a search.
3. Things worth trying: expand Mining in the sidebar, open a feature page with the ▸ arrow, and turn on Croesus Helper to see the "who should run it" popup. Esc backs out one step at a time; on the main page it closes the hub.
4. New in 0.4.0: star something, right-click a card and move it, change a few things and press Ctrl+Z, open something in SkyHanni's menu and close it, then check Backups. For a restore test, change one setting, restore an older backup, restart, and check that the setting went back.
5. If a mod tab shows red, hover it for the reason, or send me the `[One For All]` lines from `logs/latest.log`. Back up `config/` first if you want to be safe.

## Where things are

- `src/main/java/settingshub/core/`: settings model, the featurizer (settings into features), topics and keywords, duplicate merging. New in 0.4.0: `Prefs` (favourites and moves), `History` (undo), `Backups` (zips and restore). `OneForAllPreLaunch` runs the restore at startup.
- `src/main/java/settingshub/adapter/`: one file per config system, plus Odin
- `src/main/java/settingshub/ui/HubView.java`: the whole menu (layout, drawing, input), with no Minecraft code in it; `HubScreen` and `GuiDraw` connect it to the game
- The Java code still lives in a package called `settingshub`. Only the code sees that name; the game, Mod Menu and Modrinth all use `oneforall` and "One For All".
- The logo is drawn pixel by pixel by `dev-tests/logo/pixel.py` (Python with Pillow), if you ever want to tweak it.
- Rebuild: `./gradlew build` (Java 25)
