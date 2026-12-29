package settingshub.core;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Pattern;

/**
 * Which settings a mod's update added. For every mod it keeps the version and the names of all
 * settings it has ever seen, one file each in config/oneforall/seen. When the version is a
 * different one, whatever wasn't there before is new, until you say you've seen it.
 *
 * The first time it sees a mod there's nothing to compare with, so nothing is new then.
 */
public final class News {
	/** What one mod's update added. */
	public record Update(ModEntry mod, String from, String to, int count) {}

	private static final class Seen {
		String version = "";
		/** The version you had before the news, empty when there is none. */
		String from = "";
		final Set<String> known = new TreeSet<>();
		final Set<String> fresh = new LinkedHashSet<>();
	}

	private static final Pattern SPACES = Pattern.compile("\\s+");

	private static Path dir;
	private static final Map<String, Seen> mods = new HashMap<>();
	private static List<Update> updates = List.of();

	private News() {}

	public static void init(Path configDir) {
		dir = configDir.resolve("oneforall").resolve("seen");
		mods.clear();
		updates = List.of();
	}

	/** Compares what the mods have now with last time. Call after they were read. */
	public static void compare(List<ModEntry> now) {
		List<Update> out = new ArrayList<>();
		for (ModEntry mod : now) {
			// A mod that couldn't be read would look like it lost everything, and then like it's all new
			if (mod.problem != null || mod.version.isEmpty() || mod.settings.isEmpty()) continue;
			Seen seen = mods.computeIfAbsent(mod.id, News::read);
			Set<String> current = new LinkedHashSet<>();
			for (Setting s : mod.settings) current.add(key(s));
			boolean changed = false;
			if (seen.version.isEmpty()) {
				seen.known.addAll(current);
				seen.version = mod.version;
				changed = true;
			} else {
				Set<String> added = new LinkedHashSet<>(current);
				added.removeAll(seen.known);
				if (!seen.version.equals(mod.version)) {
					// Nearly everything new means the names changed (another language), not that it's all new
					if (!added.isEmpty() && added.size() <= Math.max(15, current.size() * 2 / 5)) {
						if (seen.fresh.isEmpty()) seen.from = seen.version;
						seen.fresh.addAll(added);
					}
					seen.version = mod.version;
					changed = true;
				}
				changed |= seen.known.addAll(added);
			}
			if (changed) write(mod.id, seen);
			int count = 0;
			for (Setting s : mod.settings) if (seen.fresh.contains(key(s))) count++;
			if (count > 0) out.add(new Update(mod, tidy(seen.from), tidy(seen.version), count));
		}
		updates = List.copyOf(out);
	}

	public static List<Update> updates() {
		return updates;
	}

	public static boolean isNew(Setting s) {
		if (updates.isEmpty()) return false;
		Seen seen = mods.get(s.mod.id);
		return seen != null && !seen.fresh.isEmpty() && seen.fresh.contains(key(s));
	}

	/** Whether the feature is new, or something in it is. */
	public static boolean isNew(Feature f) {
		if (updates.isEmpty()) return false;
		for (Impl impl : f.impls) {
			Seen seen = mods.get(impl.mod.id);
			if (seen == null || seen.fresh.isEmpty()) continue;
			for (Setting s : impl.settings()) if (seen.fresh.contains(key(s))) return true;
		}
		return false;
	}

	/** "Got it": this mod's news is old news. */
	public static void dismiss(ModEntry mod) {
		Seen seen = mods.get(mod.id);
		if (seen == null) return;
		seen.fresh.clear();
		seen.from = "";
		write(mod.id, seen);
		updates = updates.stream().filter(u -> !u.mod().id.equals(mod.id)).toList();
	}

	/**
	 * A setting's name and what it's directly in. Not the whole path: mods move their pages around,
	 * and a setting that only moved isn't new.
	 */
	private static String key(Setting s) {
		List<String> in = s.group.isEmpty() ? s.category : s.group;
		return SPACES.matcher((in.isEmpty() ? "" : in.get(in.size() - 1)) + "|" + s.name).replaceAll(" ").toLowerCase(Locale.ROOT);
	}

	/** "9.1.0+mc26.2" as "9.1.0". */
	private static String tidy(String version) {
		int build = version.indexOf('+');
		return build > 0 ? version.substring(0, build) : version;
	}

	private static Path file(String modId) {
		return dir.resolve(modId.replaceAll("[^A-Za-z0-9_-]", "_") + ".txt");
	}

	private static Seen read(String modId) {
		Seen seen = new Seen();
		if (dir == null) return seen;
		try {
			Path file = file(modId);
			if (!Files.exists(file)) return seen;
			for (String line : Files.readAllLines(file, StandardCharsets.UTF_8)) {
				String text = line.length() > 1 ? line.substring(2) : "";
				if (line.startsWith("v ")) seen.version = text;
				else if (line.startsWith("f ")) seen.from = text;
				else if (line.startsWith("+ ") || line.startsWith("- ")) {
					seen.known.add(text);
					if (line.startsWith("+")) seen.fresh.add(text);
				}
			}
		} catch (IOException e) {
			Hub.LOG.warn("[One For All] couldn't read the settings seen of {}", modId, e);
			return new Seen();
		}
		return seen;
	}

	private static void write(String modId, Seen seen) {
		if (dir == null) return;
		List<String> lines = new ArrayList<>();
		lines.add("v " + seen.version);
		if (!seen.from.isEmpty()) lines.add("f " + seen.from);
		for (String key : seen.known) lines.add((seen.fresh.contains(key) ? "+ " : "- ") + key);
		try {
			Files.createDirectories(dir);
			Files.write(file(modId), lines, StandardCharsets.UTF_8);
		} catch (IOException e) {
			Hub.LOG.warn("[One For All] couldn't write the settings seen of {}", modId, e);
		}
	}
}
