package settingshub.core;

import java.util.ArrayList;
import java.util.List;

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
	final List<Keyword> keywords = new ArrayList<>();

	Topic(String name, String description, String icon, int color, boolean generic, String keywords) {
		this.name = name;
		this.description = description;
		this.icon = icon;
		this.color = color;
		this.generic = generic;
		this.keywords.addAll(Keyword.parse(keywords));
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
		final List<Keyword> keywords;

		Sub(Topic topic, String name, String icon, String keywords) {
			this.topic = topic;
			this.name = name;
			this.icon = icon;
			this.keywords = Keyword.parse(keywords);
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

		/** "hotm, heart of the mountain, powder" */
		static List<Keyword> parse(String list) {
			List<Keyword> out = new ArrayList<>();
			for (String part : list.split(",")) {
				List<String> tokens = Words.tokens(part.trim());
				if (!tokens.isEmpty()) out.add(new Keyword(tokens));
			}
			return out;
		}
	}
}
