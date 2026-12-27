package settingshub.core;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Makes sure no two cards say the same thing. Mods reuse names a lot, because in their own menu
 * you can see what a setting is under: SkyHanni has a "Phase Display" for three slayers. Here the
 * cards sit next to each other, so those get where they're from in front: "Blaze: Phase Display".
 */
final class Titles {
	private Titles() {}

	/** Names made only of these don't say what a card is about, even when there's just one. */
	private static final Set<String> VAGUE = Set.of("setting", "option", "general", "tracker", "individual", "sound", "alert",
			"color", "look", "style", "custom", "button", "location", "type", "message", "text", "title", "keybind", "other", "display",
			"size", "scale", "item", "timed", "warning", "main", "toggle", "stuff");

	static void tellApart(List<Feature> features) {
		for (Feature f : features) {
			if (!f.title.isBlank()) continue;
			List<String> places = places(f);
			f.title = places.isEmpty() ? f.impls.get(0).mod.name : places.get(places.size() - 1);
		}
		Map<String, List<Feature>> byTitle = new LinkedHashMap<>();
		for (Feature f : features) byTitle.computeIfAbsent(f.title.toLowerCase(Locale.ROOT), k -> new ArrayList<>()).add(f);
		for (List<Feature> same : byTitle.values()) {
			if (same.size() == 1) {
				Feature f = same.get(0);
				if (!f.merged() && !f.hasToggle() && vague(f.title)) f.title = title(f, 1);
				continue;
			}
			// A feature that has the name to itself in its mod's menu keeps it: the page is called that too
			List<Feature> owners = same.stream().filter(f -> f.merged() || owns(f)).toList();
			List<Feature> rest = new ArrayList<>(same);
			if (owners.size() == 1) rest.remove(owners.get(0));
			int depth = 1;
			while (depth < 4 && !distinct(rest, depth)) depth++;
			for (Feature f : rest) if (!f.merged()) f.title = title(f, depth);
		}
		// Still the same: the mod is the only difference left
		Map<String, Integer> count = new LinkedHashMap<>();
		for (Feature f : features) count.merge(f.title.toLowerCase(Locale.ROOT), 1, Integer::sum);
		for (Feature f : features) {
			if (count.get(f.title.toLowerCase(Locale.ROOT)) > 1 && !f.merged()) f.title += " (" + f.impls.get(0).mod.name + ")";
		}
	}

	private static boolean distinct(List<Feature> features, int depth) {
		Set<String> seen = new HashSet<>();
		for (Feature f : features) if (!seen.add(title(f, depth).toLowerCase(Locale.ROOT))) return false;
		return true;
	}

	private static boolean owns(Feature f) {
		return parts(f).size() < places(f).size();
	}

	private static List<String> places(Feature f) {
		Impl impl = f.impls.get(0);
		List<String> out = new ArrayList<>(impl.category);
		out.addAll(impl.group);
		return out;
	}

	/** Where it is in its mod's menu, without the parts its title already says. */
	private static List<String> parts(Feature f) {
		String title = f.impls.get(0).title.toLowerCase(Locale.ROOT);
		List<String> out = places(f);
		out.removeIf(part -> title.contains(part.toLowerCase(Locale.ROOT)));
		return out;
	}

	private static String title(Feature f, int depth) {
		String title = f.impls.get(0).title;
		if (title.isBlank()) return f.title;
		List<String> parts = parts(f);
		if (parts.isEmpty()) return title;
		// The nearest name that means something, then more of the path if that isn't enough
		int at = parts.size() - 1;
		while (at > 0 && vague(parts.get(at))) at--;
		int from = Math.max(0, at - depth + 1);
		return String.join(" ", parts.subList(from, at + 1)) + ": " + title;
	}

	private static boolean vague(String name) {
		for (String token : Words.tokens(name)) {
			if (!VAGUE.contains(token) && !Words.isFiller(token) && !token.matches("\\d+")) return false;
		}
		return true;
	}
}
