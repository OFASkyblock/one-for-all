# Changelog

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
