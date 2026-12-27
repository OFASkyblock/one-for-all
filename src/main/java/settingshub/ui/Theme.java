package settingshub.ui;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import settingshub.core.Topic;
import settingshub.core.Topics;

/**
 * How a category looks in the menu: its short name and its three colours. The banner, the cards
 * that are switched on and the floating islands are all painted with them.
 */
record Theme(String name, int dark, int mid, int light) {
	static final Theme OWN = new Theme("One For All", 0xFF5A4310, 0xFFF0B03C, 0xFFFFE09A);
	static final Theme NEWS = new Theme("What's new", 0xFF1D4A2A, 0xFF5CCB78, 0xFFC4F7CF);
	static final Theme FAVOURITES = new Theme("Favourites", 0xFF1F4A55, 0xFF6FD0DC, 0xFFD0F7FF);
	static final Theme CONFLICTS = new Theme("Conflicts", 0xFF5A1717, 0xFFE05A50, 0xFFFFB3A8);
	static final Theme SEARCH = new Theme("Search", 0xFF5B3A14, 0xFFD99A45, 0xFFF7CF95);

	/** The sidebar's order, most used first. */
	static final List<Topic> ORDER = List.of(
			Topics.INTERFACE, Topics.ITEMS, Topics.CHAT, Topics.WORLD, Topics.MINING, Topics.GARDEN, Topics.FISHING,
			Topics.FORAGING, Topics.HUNTING, Topics.COMBAT, Topics.SLAYERS, Topics.DUNGEONS, Topics.CRIMSON, Topics.RIFT,
			Topics.DIANA, Topics.EVENTS, Topics.ECONOMY, Topics.SKILLS, Topics.GENERAL);

	private static final Map<Topic, Theme> BY_TOPIC = new HashMap<>();

	static {
		put(Topics.INTERFACE, "Interface", 0x5A3A1A, 0xC98A4B, 0xF0C596);
		put(Topics.ITEMS, "Items", 0x5C3216, 0xD08146, 0xF5BD90);
		put(Topics.CHAT, "Chat", 0x4B2F28, 0xB8887A, 0xECCCC2);
		put(Topics.WORLD, "World", 0x5B3A14, 0xD99A45, 0xF7CF95);
		put(Topics.MINING, "Mining", 0x0F4A4D, 0x35C9C0, 0xA5FFF3);
		put(Topics.GARDEN, "Garden", 0x3D4A10, 0xA9C23A, 0xE6F59A);
		put(Topics.FISHING, "Fishing", 0x123F63, 0x4AA5E6, 0xB5E0FF);
		put(Topics.FORAGING, "Foraging", 0x1C4A1C, 0x57B64A, 0xBDF5AD);
		put(Topics.HUNTING, "Hunting", 0x5A2F1A, 0xCF7F52, 0xF6BF9F);
		put(Topics.COMBAT, "Combat", 0x5A1717, 0xE05A50, 0xFFB3A8);
		put(Topics.SLAYERS, "Slayers", 0x551A12, 0xD9623C, 0xFFB79C);
		put(Topics.DUNGEONS, "Dungeons", 0x33333F, 0xA7A7BF, 0xE2E2F2);
		put(Topics.CRIMSON, "Crimson Isle", 0x5C1F0A, 0xF0732C, 0xFFC08F);
		put(Topics.RIFT, "The Rift", 0x3A1458, 0xB060EA, 0xE5BDFF);
		put(Topics.DIANA, "Diana", 0x5A4A10, 0xE6C23C, 0xFFF0A0);
		put(Topics.EVENTS, "Events", 0x5A1F40, 0xE879B0, 0xFFC9E2);
		put(Topics.ECONOMY, "Economy", 0x59430A, 0xF0C02F, 0xFFEB9C);
		put(Topics.SKILLS, "Skills", 0x3C5010, 0xA6DC3A, 0xE2FF9D);
		put(Topics.GENERAL, "General", 0x3B3B46, 0x9A9AAD, 0xDCDCE6);
	}

	private static void put(Topic topic, String name, int dark, int mid, int light) {
		BY_TOPIC.put(topic, new Theme(name, 0xFF000000 | dark, 0xFF000000 | mid, 0xFF000000 | light));
	}

	static Theme of(Topic topic) {
		return BY_TOPIC.get(topic);
	}
}
