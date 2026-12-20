package settingshub.core;

import java.util.ArrayList;
import java.util.List;

/** Every feature the hub knows about, sorted into topics. Built fresh each time the hub opens. */
public final class Library {
	public final List<ModEntry> mods;
	public final List<Feature> features;

	public Library(List<ModEntry> mods, List<Feature> features) {
		this.mods = List.copyOf(mods);
		this.features = List.copyOf(features);
	}

	/** Turns every mod's settings into features, sorts them into topics and merges overlaps. */
	public static Library build(List<ModEntry> mods) {
		List<Impl> impls = new ArrayList<>();
		for (ModEntry mod : mods) {
			try {
				impls.addAll(Featurizer.build(mod));
			} catch (Throwable t) {
				Hub.LOG.warn("[One For All] couldn't sort the settings of {}", mod.name, t);
				if (mod.problem == null) mod.problem = "Couldn't sort its settings: " + Setting.describe(t);
			}
		}
		List<Feature> features = Overlaps.merge(impls);
		for (Feature feature : features) {
			Topics.Place moved = Prefs.movedPlace(feature);
			if (moved != null) feature.place = moved;
		}
		return new Library(mods, features);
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
		List<Feature> out = new ArrayList<>();
		for (Feature feature : features) {
			if (mod != null && !feature.hasMod(mod)) continue;
			if (feature.conflicting()) out.add(feature);
		}
		return out;
	}

	/**
	 * @param sub null for the whole topic
	 * @param mod null for every mod
	 */
	public List<Feature> in(Topic topic, Topic.Sub sub, ModEntry mod) {
		List<Feature> out = new ArrayList<>();
		for (Feature feature : features) {
			if (feature.place.topic() != topic) continue;
			if (sub != null && feature.place.sub() != sub) continue;
			if (mod != null && !feature.hasMod(mod)) continue;
			out.add(feature);
		}
		return out;
	}

	public int count(Topic topic, Topic.Sub sub, ModEntry mod) {
		int count = 0;
		for (Feature feature : features) {
			if (feature.place.topic() != topic) continue;
			if (sub != null && feature.place.sub() != sub) continue;
			if (mod != null && !feature.hasMod(mod)) continue;
			count++;
		}
		return count;
	}

	public int count(ModEntry mod) {
		int count = 0;
		for (Feature feature : features) {
			if (mod == null || feature.hasMod(mod)) count++;
		}
		return count;
	}

	/** Features matching every search word, best matches first, optionally only one mod's. */
	public List<Feature> search(String query, ModEntry mod) {
		String lower = query.trim().toLowerCase(java.util.Locale.ROOT);
		String[] terms = lower.split("\\s+");
		List<Feature> out = new ArrayList<>();
		for (Feature feature : features) {
			if (mod != null && !feature.hasMod(mod)) continue;
			if (feature.matches(terms)) out.add(feature);
		}
		out.sort((a, b) -> Integer.compare(a.rank(lower), b.rank(lower)));
		return out;
	}
}
