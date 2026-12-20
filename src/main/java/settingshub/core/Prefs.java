package settingshub.core;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * What you set up in the hub itself: favourite features and features you moved to another
 * category. Kept as two small text files in config/oneforall/, one entry per line, keyed by mod,
 * place in the mod's menu and name, so they survive restarts and mod updates that don't rename
 * things. Without a folder (tests, previews) it only remembers until the game closes.
 */
public final class Prefs {
	private static Path dir;
	private static final Set<String> favourites = new LinkedHashSet<>();
	/** Feature key to "Topic\tSub". */
	private static final Map<String, String> moved = new LinkedHashMap<>();

	private Prefs() {}

	public static void init(Path configDir) {
		dir = configDir.resolve("oneforall");
		favourites.clear();
		moved.clear();
		for (String line : read("favourites.txt")) if (!line.isBlank()) favourites.add(line);
		for (String line : read("categories.txt")) {
			String[] parts = line.split("\t");
			if (parts.length == 3) moved.put(parts[0], parts[1] + "\t" + parts[2]);
		}
	}

	/** One mod's version of a feature, as a stable name. */
	public static String key(Impl impl) {
		return impl.mod.id + "|" + impl.where() + "|" + impl.title;
	}

	public static boolean isFavourite(Feature feature) {
		for (Impl impl : feature.impls) if (favourites.contains(key(impl))) return true;
		return false;
	}

	public static void setFavourite(Feature feature, boolean favourite) {
		for (Impl impl : feature.impls) {
			if (favourite) favourites.add(key(impl));
			else favourites.remove(key(impl));
		}
		write("favourites.txt", new ArrayList<>(favourites));
	}

	/** Where you put this feature, or null if you haven't moved it. */
	public static Topics.Place movedPlace(Feature feature) {
		for (Impl impl : feature.impls) {
			String to = moved.get(key(impl));
			if (to == null) continue;
			String[] parts = to.split("\t");
			Topics.Place place = Topics.find(parts[0], parts[1]);
			if (place != null) return place;
		}
		return null;
	}

	public static void move(Feature feature, Topics.Place place) {
		for (Impl impl : feature.impls) {
			if (place == null) moved.remove(key(impl));
			else moved.put(key(impl), place.topic().name + "\t" + place.sub().name);
		}
		feature.place = place == null ? feature.autoPlace : place;
		List<String> lines = new ArrayList<>();
		for (Map.Entry<String, String> e : moved.entrySet()) lines.add(e.getKey() + "\t" + e.getValue());
		write("categories.txt", lines);
	}

	public static boolean isMoved(Feature feature) {
		return !feature.place.equals(feature.autoPlace);
	}

	private static List<String> read(String file) {
		if (dir == null) return List.of();
		try {
			Path path = dir.resolve(file);
			return Files.exists(path) ? Files.readAllLines(path, StandardCharsets.UTF_8) : List.of();
		} catch (IOException e) {
			Hub.LOG.warn("[One For All] couldn't read {}", file, e);
			return List.of();
		}
	}

	private static void write(String file, List<String> lines) {
		if (dir == null) return;
		try {
			Files.createDirectories(dir);
			Files.write(dir.resolve(file), lines, StandardCharsets.UTF_8);
		} catch (IOException e) {
			Hub.LOG.warn("[One For All] couldn't write {}", file, e);
		}
	}
}
