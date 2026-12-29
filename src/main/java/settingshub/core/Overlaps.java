package settingshub.core;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Finds the features that more than one mod has, so the hub shows them as one row with a choice of
 * mod. Two ways: a hand-checked list of known overlaps between these mods (names differ between
 * mods, so this is the reliable part), and an automatic match for switches with exactly the same
 * name (ignoring words like "enable" and "show") in the same topic. Anything else stays separate:
 * merging two different features would be worse than showing one twice.
 */
public final class Overlaps {
	private Overlaps() {}

	/** A feature several mods have, and how to spot each mod's version by its name. */
	private record Known(String title, Map<String, Pattern> byMod) {}

	private static final List<Known> KNOWN = new ArrayList<>();

	private static void known(String title, String... modAndPattern) {
		Map<String, Pattern> map = new LinkedHashMap<>();
		for (int i = 0; i + 1 < modAndPattern.length; i += 2) {
			map.put(modAndPattern[i], Pattern.compile(modAndPattern[i + 1]));
		}
		KNOWN.add(new Known(title, map));
	}

	static {
		// Patterns match Words.key(title): lower case, no punctuation or plurals, no "enable"/"show"
		known("Powder Tracker", "skyhanni", "^powder tracker$", "skyblocker", "^powder mining tracker$");
		known("Metal Detector Solver", "skyhanni", "^metal detector( solver)?$", "skyblocker", "^metal detector helper$",
				"skyocean", "^metal detector solver$");
		known("Croesus Helper", "skyblocker", "^croesus helper$", "odin", "^croesus$", "skyhanni", "^croesus chest tracker$");
		known("Leap Menu", "odin", "^leap menu$", "skyblocker", "^spirit leap overlay$");
		known("Terminal Solver", "odin", "^terminal solver$", "skyblocker", "^terminal solver( f7 m7)?$");
		known("Blood Camp Helper", "odin", "^blood camp$", "skyblocker", "^blood camp helper$");
		// Words.key drops "display"
		known("Quiver Display", "odin", "^quiver$", "skyhanni", "^quiver$");
		known("Chest Value", "skyblocker", "^chest value$", "skyhanni", "^chest value$");
		known("Loadout Keybinds", "odin", "^loadout keybind$", "sbo", "^loadout keybind$", "skyblocker", "^loadout helper$");
		known("Minister in Calendar", "skyhanni", "^minister calendar$", "skyocean", "^minister calendar$");
		known("Fishing Profit Tracker", "skyhanni", "^fishing profit tracker$", "feesh", "^fishing profit$");
		known("Arrow Guess", "sbo", "^arrow guess$", "skyhanni", "^guess arrow$");
		known("Hideonleaf Highlight", "skyhanni", "^hideonleaf highlight$", "skyblocker", "^highlight hideonleaf$");
		known("Hideonsun Highlight", "skyhanni", "^hideonsun highlight$", "skyblocker", "^highlight hideonsun$");
		known("Invisibug Highlight", "skyhanni", "^invisibug highlight$", "skyblocker", "^highlight invisibug$");
	}

	/** Same name, but not the same thing: parkour waypoints and pet animals, two kinds of anvil warning. */
	private static final Set<String> DIFFERENT = Set.of("outside skyblock", "anvil helper");

	public static List<Feature> merge(List<Impl> impls) {
		Map<Impl, Boolean> used = new IdentityHashMap<>();
		List<Feature> out = new ArrayList<>();

		// Every known overlap looks at the same few mods, so work out their names once
		Map<Impl, String> names = new IdentityHashMap<>();
		Map<String, List<Impl>> switches = new HashMap<>();
		for (Impl impl : impls) {
			if (impl.toggle == null) continue;
			names.put(impl, Words.key(impl.title));
			switches.computeIfAbsent(impl.mod.id.toLowerCase(Locale.ROOT), k -> new ArrayList<>()).add(impl);
		}

		for (Known known : KNOWN) {
			List<Impl> found = new ArrayList<>();
			for (Map.Entry<String, Pattern> entry : known.byMod.entrySet()) {
				for (Impl impl : switches.getOrDefault(entry.getKey(), List.of())) {
					if (!used.containsKey(impl) && entry.getValue().matcher(names.get(impl)).find()) {
						found.add(impl);
						break;
					}
				}
			}
			if (found.size() >= 2) {
				for (Impl impl : found) used.put(impl, true);
				out.add(new Feature(known.title, found, found.get(0).place));
			}
		}

		// Same name, same topic, different mods, all switches
		Map<String, List<Impl>> byName = new LinkedHashMap<>();
		for (Impl impl : impls) {
			if (used.containsKey(impl) || impl.toggle == null) continue;
			String key = names.get(impl);
			if (key.indexOf(' ') < 0 || DIFFERENT.contains(key)) continue; // one word says too little to merge on
			byName.computeIfAbsent(impl.place.topic().name + "|" + key, k -> new ArrayList<>()).add(impl);
		}
		for (List<Impl> group : byName.values()) {
			List<Impl> onePerMod = new ArrayList<>();
			List<ModEntry> seen = new ArrayList<>();
			for (Impl impl : group) {
				if (seen.contains(impl.mod)) continue;
				seen.add(impl.mod);
				onePerMod.add(impl);
			}
			if (onePerMod.size() < 2) continue;
			for (Impl impl : onePerMod) used.put(impl, true);
			out.add(new Feature(onePerMod.get(0).title, onePerMod, onePerMod.get(0).place));
		}

		for (Impl impl : impls) {
			if (!used.containsKey(impl)) out.add(new Feature(impl.title, List.of(impl), impl.place));
		}
		Titles.tellApart(out);
		out.sort(Comparator.comparing((Feature f) -> f.title.toLowerCase(Locale.ROOT)));
		return out;
	}
}
