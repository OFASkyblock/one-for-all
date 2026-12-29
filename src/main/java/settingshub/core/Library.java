package settingshub.core;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Every feature the hub knows about, sorted into topics. Built fresh each time the hub opens. */
public final class Library {
	public final List<ModEntry> mods;
	public final List<Feature> features;

	private String lastQuery;
	private ModEntry lastMod;
	private Map<Feature, Search.Match> lastMatches = Map.of();
	private List<Feature> lastFound = List.of();

	public Library(List<ModEntry> mods, List<Feature> features) {
		this.mods = List.copyOf(mods);
		this.features = List.copyOf(features);
	}

	/** Turns every mod's settings into features, sorts them into topics and merges overlaps. */
	public static Library build(List<ModEntry> mods) {
		List<Feature> features = sort(mods);
		for (Feature feature : features) {
			Topics.Place moved = Prefs.movedPlace(feature);
			if (moved != null) feature.place = moved;
		}
		return new Library(mods, features);
	}

	/** The features in these mods, each where it belongs by itself. */
	static List<Feature> sort(List<ModEntry> mods) {
		List<Impl> impls = new ArrayList<>();
		for (ModEntry mod : mods) {
			try {
				impls.addAll(Featurizer.build(mod));
			} catch (Throwable t) {
				Hub.LOG.warn("[One For All] couldn't sort the settings of {}", mod.name, t);
				if (mod.problem == null) mod.problem = "Couldn't sort its settings: " + Setting.describe(t);
			}
		}
		return Overlaps.merge(impls);
	}

	public List<Feature> favourites(ModEntry mod) {
		List<Feature> out = new ArrayList<>();
		for (Feature feature : features) {
			if (mod != null && !feature.hasMod(mod)) continue;
			if (Prefs.isFavourite(feature)) out.add(feature);
		}
		return out;
	}

	/** Features switched on in more than one mod at once. */
	public List<Feature> conflicts(ModEntry mod) {
		lookAgain();
		if (clashes == null || mod != clashMod) {
			List<Feature> out = new ArrayList<>();
			for (Feature feature : features) {
				if (mod != null && !feature.hasMod(mod)) continue;
				if (feature.conflicting()) out.add(feature);
			}
			clashes = List.copyOf(out);
			clashMod = mod;
		}
		return clashes;
	}

	/** How many features are switched on. */
	public int on() {
		lookAgain();
		if (on < 0) {
			on = 0;
			for (Feature feature : features) if (feature.isOn()) on++;
		}
		return on;
	}

	private List<Feature> clashes;
	private ModEntry clashMod;
	private int on = -1, seenWrites;
	private long seenAt;

	/**
	 * Asking every mod what's on takes a while, and the menu wants to know every frame. So the answer
	 * is kept until something is changed here, or for half a second in case it's changed elsewhere.
	 */
	private void lookAgain() {
		long now = System.currentTimeMillis();
		if (seenWrites == Setting.writes() && now - seenAt < 500 && now >= seenAt) return;
		seenWrites = Setting.writes();
		seenAt = now;
		clashes = null;
		on = -1;
	}

	/** What's in each topic and each of its subcategories, for one mod or all of them. */
	private Map<Object, List<Feature>> places;
	private ModEntry placesMod;
	private int placesMoves;

	private List<Feature> at(Object place, ModEntry mod) {
		if (places == null || placesMod != mod || placesMoves != Prefs.moves()) {
			places = new IdentityHashMap<>();
			placesMod = mod;
			placesMoves = Prefs.moves();
			for (Feature feature : features) {
				if (mod != null && !feature.hasMod(mod)) continue;
				places.computeIfAbsent(feature.place.topic(), k -> new ArrayList<>()).add(feature);
				places.computeIfAbsent(feature.place.sub(), k -> new ArrayList<>()).add(feature);
			}
		}
		return places.getOrDefault(place, List.of());
	}

	/**
	 * @param sub null for the whole topic
	 * @param mod null for every mod
	 */
	public List<Feature> in(Topic topic, Topic.Sub sub, ModEntry mod) {
		return Collections.unmodifiableList(at(sub == null ? topic : sub, mod));
	}

	public int count(Topic topic, Topic.Sub sub, ModEntry mod) {
		return at(sub == null ? topic : sub, mod).size();
	}

	public int count(ModEntry mod) {
		if (mod == null) return features.size();
		int count = 0;
		for (Feature feature : features) if (feature.hasMod(mod)) count++;
		return count;
	}

	/** Features matching every search word, best matches first, optionally only one mod's. */
	public List<Feature> search(String query, ModEntry mod) {
		String lower = query.trim().toLowerCase(Locale.ROOT);
		// The menu asks every frame, and the answer only changes when you type
		if (lower.equals(lastQuery) && mod == lastMod) return lastFound;
		String[] terms = Search.terms(lower);
		Map<Feature, Search.Match> matches = new IdentityHashMap<>();
		List<Feature> out = new ArrayList<>();
		for (Feature feature : features) {
			if (mod != null && !feature.hasMod(mod)) continue;
			Search.Match match = Search.match(feature, lower, terms);
			if (match == null) continue;
			matches.put(feature, match);
			out.add(feature);
		}
		out.sort(Comparator.comparingInt(f -> matches.get(f).rank()));
		lastQuery = lower;
		lastMod = mod;
		lastMatches = matches;
		lastFound = List.copyOf(out);
		return lastFound;
	}

	/** Why a feature is in the last search's results, null when it isn't. */
	public Search.Match match(Feature feature) {
		return lastMatches.get(feature);
	}
}
