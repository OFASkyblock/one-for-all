package settingshub.tracker;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import settingshub.core.ModEntry;
import settingshub.core.Options;
import settingshub.core.Setting;
import settingshub.slayer.SlayerAlert;

/** One For All's own settings, listed in the hub like any other mod's. */
public final class OwnSettings {
	private OwnSettings() {}

	public static ModEntry entry(String id) {
		ModEntry entry = new ModEntry(id, "One For All");
		entry.source = "built in";
		TrackerConfig c = TrackerConfig.INSTANCE;
		List<String> where = List.of("Mining");
		List<String> group = List.of("Mining Tracker");
		List<String> shown = List.of("Mining Tracker", "Shown items");
		List<String> shownGems = List.of("Mining Tracker", "Shown gemstones");
		List<String> shownBlocks = List.of("Mining Tracker", "Shown blocks");
		String path = "Mining Tracker";

		Setting on = Setting.toggle(entry, "Enabled",
				"Counts the ores, metals, gemstones, powder and blocks like Obsidian and Red Sand you get while mining, with rates per hour, in a box on screen. "
						+ "Enchanted items count as what they're made of, so an Enchanted Diamond is 160. Gemstones are counted in Rough ones: a Flawed is 80, a Fine is 6,400.",
				path, () -> c.enabled, v -> c.enabled = v);
		on.primary = true;
		entry.settings.add(on.place(where, group));
		entry.settings.add(Setting.action(entry, "Reset counts", "Starts the counts and the timer from zero.",
				path, "Reset", MiningTracker.INSTANCE::reset).place(where, group));
		entry.settings.add(Setting.toggle(entry, "Only in mining areas",
				"Only shows the box on the mining islands and at mining spots like the Red Sand areas of the Crimson Isle, the Hub's Coal Mine or the Gravel Mines. "
						+ "Anywhere else it comes up while you're mining something on the list, and goes 2 minutes after you stop. Drops from mobs there don't count.",
				path, () -> c.onlyInMiningAreas, v -> c.onlyInMiningAreas = v).place(where, group).in(DISPLAY));
		entry.settings.add(Setting.toggle(entry, "Show per hour", "How much of each you get per hour of mining.",
				path, () -> c.showPerHour, v -> c.showPerHour = v).place(where, group).in(DISPLAY));
		entry.settings.add(Setting.toggle(entry, "Show time", "Time spent mining. It pauses after a minute without anything coming in.",
				path, () -> c.showTime, v -> c.showTime = v).place(where, group).in(DISPLAY));
		entry.settings.add(Setting.toggle(entry, "Show coins",
				"What each thing you mine makes per hour in gold, and a line with all of it together. That's for selling it on the Bazaar right away, before tax, "
						+ "as whichever form pays best (Rough, Fine, enchanted...), or to an NPC if that pays more. Prices come from Hypixel and are refreshed every 10 minutes while the box is showing.",
				path, () -> c.showCoins, v -> c.showCoins = v).place(where, group).in(DISPLAY));
		entry.settings.add(Setting.slider(entry, "Position across", "0 is the left edge of the screen, 100 the right.",
				path, 0, 100, 1, true, () -> c.x, v -> c.x = v).place(where, group).in(DISPLAY));
		entry.settings.add(Setting.slider(entry, "Position down", "0 is the top of the screen, 100 the bottom.",
				path, 0, 100, 1, true, () -> c.y, v -> c.y = v).place(where, group).in(DISPLAY));
		entry.settings.add(Setting.slider(entry, "Size", "How big the box is drawn.",
				path, 0.5, 2, 0.1, false, () -> c.scale, v -> c.scale = v).place(where, group).in(DISPLAY));
		Map<MiningTracker.Resource, Setting> switches = new EnumMap<>(MiningTracker.Resource.class);
		for (MiningTracker.Resource r : MiningTracker.Resource.values()) {
			Setting show = Setting.toggle(entry, r.label, "Show " + r.label + " in the box once you've mined some. It always shows while it has a goal.",
					path, () -> !c.hidden.contains(r), v -> {
						if (v) c.hidden.remove(r);
						else c.hidden.add(r);
					}).place(where, r.gemstone ? shownGems : r.block ? shownBlocks : shown).in(kind(r));
			entry.settings.add(show);
			switches.put(r, show);
		}
		List<String> goals = List.of("Mining Tracker", "Goals");
		List<String> blockGoals = List.of("Mining Tracker", "Block goals");
		List<String> gemGoals = List.of("Mining Tracker", "Gemstone goals");
		for (MiningTracker.Resource r : MiningTracker.Resource.values()) {
			Setting goal = Setting.text(entry, r.label + " goal",
					"How much " + r.label + (r.gemstone ? ", in Rough gemstones," : "") + " to mine, like 100k, 1.5m or 25,000. The box shows how much is left and, "
							+ "at your current rate, how long it'll take. Counts from when you set it; changing the amount keeps "
							+ "the progress, clearing the box removes the goal. Also: /ofa goal " + Goals.commandName(r) + " <amount>",
					path, () -> c.goals.has(r) ? Goals.plain(c.goals.target(r)) : "", text -> {
						long amount = Goals.parse(text);
						if (amount < 0) return false;
						c.goals.set(r, amount);
						return true;
					}).place(where, r.gemstone ? gemGoals : r.block ? blockGoals : goals).in(kind(r));
			goal.personal = true;
			goal.whenEmpty = "Goal";
			goal.sharesRow = true;
			switches.get(r).beside = goal;
			entry.settings.add(goal);
		}
		slayer(entry);
		menu(entry);
		entry.setSaver(() -> {
			c.save();
			SlayerAlert.INSTANCE.save();
			Options.save();
		});
		return entry;
	}

	private static final String DISPLAY = "Display";

	/** The dropdown an item is in. */
	private static String kind(MiningTracker.Resource r) {
		return r.powder ? "Powder" : r.gemstone ? "Gemstones" : r.block ? "Blocks" : "Ores";
	}

	private static void slayer(ModEntry entry) {
		SlayerAlert a = SlayerAlert.INSTANCE;
		String path = "Slayer Miniboss Alert";
		List<String> where = List.of("Slayers"), group = List.of(path);
		Setting on = Setting.toggle(entry, "Enabled",
				"Shows its name on screen and plays a sound when your slayer quest spawns a miniboss, like an Atoned Champion. Works for every slayer that says it in chat, and also when another mod hides the message.",
				path, () -> a.enabled, v -> a.enabled = v);
		on.primary = true;
		entry.settings.add(on.place(where, group));
		entry.settings.add(Setting.slider(entry, "Sound volume", "0 is no sound.",
				path, 0, 100, 5, true, () -> a.volume, v -> a.volume = v).place(where, group));
		entry.settings.add(Setting.slider(entry, "Seconds on screen", "How long the text stays.",
				path, 1, 10, 0.5, false, () -> a.seconds, v -> a.seconds = v).place(where, group));
		entry.settings.add(Setting.slider(entry, "Size", "How big the text is.",
				path, 1, 5, 0.5, false, () -> a.scale, v -> a.scale = v).place(where, group));
		entry.settings.add(Setting.slider(entry, "Position down", "0 is the top of the screen, 100 the bottom.",
				path, 0, 100, 1, true, () -> a.y, v -> a.y = v).place(where, group));
		entry.settings.add(Setting.action(entry, "Try it", "Shows an example once you close the menu.",
				path, "Test", a::test).place(where, group));
	}

	/** The name of the group with the menu's own settings, which are also on its Home page. */
	public static final String MENU = "One For All menu";

	private static void menu(ModEntry entry) {
		List<String> where = List.of("General"), group = List.of(MENU);
		entry.settings.add(Setting.cycle(entry, "Opens on", "Which page you see first when you open the menu.", MENU,
				() -> Options.startWhereLeft ? "Last page" : "Home", d -> Options.startWhereLeft = !Options.startWhereLeft).place(where, group));
		entry.settings.add(Setting.toggle(entry, "Automatic backups",
				"Backs up your Skyblock mods' settings the first time you open the menu after starting the game. It keeps the last five.", MENU,
				() -> Options.autoBackup, v -> Options.autoBackup = v).place(where, group));
		entry.settings.add(Setting.toggle(entry, "Tell me about updates",
				"Looks on GitHub once per game whether there's a newer One For All and says so on the Home page. It never downloads anything itself.", MENU,
				() -> Options.checkUpdates, v -> Options.checkUpdates = v).place(where, group));
	}
}
