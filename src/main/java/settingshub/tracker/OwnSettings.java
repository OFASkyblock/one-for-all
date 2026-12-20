package settingshub.tracker;

import java.util.List;
import settingshub.core.ModEntry;
import settingshub.core.Setting;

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
		String path = "Mining Tracker";

		Setting on = Setting.toggle(entry, "Enabled",
				"Counts the ores, Mithril, Titanium and powder you get while mining, with rates per hour, in a box on screen. "
						+ "Enchanted items count as 160 of the base item.",
				path, () -> c.enabled, v -> c.enabled = v);
		on.primary = true;
		entry.settings.add(on.place(where, group));
		entry.settings.add(Setting.toggle(entry, "Only in mining areas",
				"Shows the box in the Dwarven Mines, Crystal Hollows, Mineshafts, Gold Mine and Deep Caverns, or anywhere you've mined in the last 10 minutes.",
				path, () -> c.onlyInMiningAreas, v -> c.onlyInMiningAreas = v).place(where, group));
		entry.settings.add(Setting.toggle(entry, "Show per hour", "How much of each you get per hour of mining.",
				path, () -> c.showPerHour, v -> c.showPerHour = v).place(where, group));
		entry.settings.add(Setting.toggle(entry, "Show time", "Time spent mining. It pauses after a minute without anything coming in.",
				path, () -> c.showTime, v -> c.showTime = v).place(where, group));
		entry.settings.add(Setting.slider(entry, "Position across", "0 is the left edge of the screen, 100 the right.",
				path, 0, 100, 1, true, () -> c.x, v -> c.x = v).place(where, group));
		entry.settings.add(Setting.slider(entry, "Position down", "0 is the top of the screen, 100 the bottom.",
				path, 0, 100, 1, true, () -> c.y, v -> c.y = v).place(where, group));
		entry.settings.add(Setting.slider(entry, "Size", "How big the box is drawn.",
				path, 0.5, 2, 0.1, false, () -> c.scale, v -> c.scale = v).place(where, group));
		entry.settings.add(Setting.action(entry, "Reset counts", "Starts the counts and the timer from zero.",
				path, "Reset", MiningTracker.INSTANCE::reset).place(where, group));
		for (MiningTracker.Resource r : MiningTracker.Resource.values()) {
			entry.settings.add(Setting.toggle(entry, r.label, "Show " + r.label + " in the box once you've mined some.",
					path, () -> !c.hidden.contains(r), v -> {
						if (v) c.hidden.remove(r);
						else c.hidden.add(r);
					}).place(where, shown));
		}
		entry.setSaver(c::save);
		return entry;
	}
}
