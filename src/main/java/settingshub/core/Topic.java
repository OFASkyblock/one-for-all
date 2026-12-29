package settingshub.core;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * One of the hub's own categories, like Mining, and its subcategories, like HotM. Features from
 * every mod are sorted into these, so the same kind of feature sits together whichever mod has it.
 */
public final class Topic {
	public final String name;
	public final String description;
	/** A vanilla item's registry path, drawn as the topic's icon. */
	public final String icon;
	public final int color;
	/** Generic topics (Interface, General...) lose ties to specific ones (Mining, Garden...). */
	public final boolean generic;
	public final List<Sub> subs = new ArrayList<>();
	/** The catch-all subcategory, always last. */
	public final Sub general;
	final Keywords keywords;

	Topic(String name, String description, String icon, int color, boolean generic, String keywords) {
		this.name = name;
		this.description = description;
		this.icon = icon;
		this.color = color;
		this.generic = generic;
		this.keywords = new Keywords(keywords);
		this.general = new Sub(this, "General", icon, "");
	}

	Topic sub(String name, String icon, String keywords) {
		subs.add(new Sub(this, name, icon, keywords));
		return this;
	}

	/** Subcategories in display order, the catch-all last. */
	public List<Sub> allSubs() {
		List<Sub> out = new ArrayList<>(subs);
		out.add(general);
		return out;
	}

	@Override
	public String toString() {
		return name;
	}

	public static final class Sub {
		public final Topic topic;
		public final String name;
		/** A vanilla item's registry path, drawn beside features in this subcategory. */
		public final String icon;
		final Keywords keywords;

		Sub(Topic topic, String name, String icon, String keywords) {
			this.topic = topic;
			this.name = name;
			this.icon = icon;
			this.keywords = new Keywords(keywords);
		}

		@Override
		public String toString() {
			return topic.name + " > " + name;
		}
	}

	/** A word or phrase that points at a topic. Longer phrases count for more. */
	static final class Keyword {
		final List<String> tokens;
		final double weight;

		Keyword(List<String> tokens) {
			this.tokens = tokens;
			this.weight = tokens.size() > 1 ? 1.5 : 1.0;
		}

	}

	/** A topic's keywords by their first word, so a text is only compared with the ones it could contain. */
	static final class Keywords {
		private final Map<String, List<Keyword>> byFirst = new HashMap<>();

		/** @param list like "hotm, heart of the mountain, powder" */
		Keywords(String list) {
			for (String part : list.split(",")) {
				List<String> tokens = Words.tokens(part.trim());
				if (!tokens.isEmpty()) byFirst.computeIfAbsent(tokens.get(0), k -> new ArrayList<>()).add(new Keyword(tokens));
			}
		}

		/** The weight of every keyword in the text. Each counts once, however often it's in there. */
		double hits(List<String> text) {
			double total = 0;
			for (int i = 0; i < text.size(); i++) {
				List<Keyword> starting = byFirst.get(text.get(i));
				if (starting == null || text.indexOf(text.get(i)) < i) continue;
				for (Keyword keyword : starting) if (Words.containsPhrase(text, keyword.tokens)) total += keyword.weight;
			}
			return total;
		}
	}
}
