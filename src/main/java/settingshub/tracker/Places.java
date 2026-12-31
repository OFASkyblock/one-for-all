package settingshub.tracker;

import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import settingshub.tracker.MiningTracker.Resource;

/** Where you are, going by the tab list's "Area:" line and the location on the scoreboard. */
public final class Places {
	public enum Kind {
		/** A place you go to for mining. */
		MINING,
		/** Anywhere else. */
		OTHER,
		/** Neither the tab list nor the scoreboard says. */
		UNKNOWN
	}

	private Places() {}

	/** Islands that are all about mining, as the tab list names them. */
	private static final List<String> ISLANDS = List.of("dwarven mines", "crystal hollows", "mineshaft", "golemforge", "gold mine", "deep caverns", "glacite");

	/** Mining spots on islands that are for something else. */
	private static final Set<String> SPOTS = names(
			"Coal Mine", // Hub
			"Gravel Mines", // Spider's Den
			"Glacial Cave", // Jerry's Workshop
			"Burning Desert", "Barbarian Outpost", "Dragontail", "The Bastion", // Red Sand on the Crimson Isle
			"Mystic Marsh", "Mage Outpost", "Scarleton"); // Mycelium

	/** Places on the mining islands, for when the tab list doesn't say which island it is. Names other islands use too are left out. */
	private static final Set<String> ON_ISLANDS = names(
			"Golemforge", "Pickaxes 'N More", "Poppy Garden", "Rusty's Closet", "Golemheart Mine", "Cole's Home", "Golemforge Bank", "Copper Mine", "Iron Mine",
			"Gold Mine", "The Mint", "Deep Caverns", "Hidden Cavern", "Lapis Quarry", "Redstone Caverns", "Slimehill", "Slimehold", "Diamond Reserve", "Pigmen's Den",
			"Gunpowder Mines", "Obsidian Sanctuary", "Enchanted Cultgrounds", "Piglin's Den",
			"Crystal Hollows", "Jungle", "Jungle Temple", "Mithril Deposits", "Mines of Divan", "Goblin Holdout", "Goblin Queen's Den", "Precursor Remnants",
			"Lost Precursor City", "Crystal Nucleus", "Magma Fields", "Khazad-dûm", "Fairy Grotto",
			"Dwarven Mines", "Dwarven Tavern", "The Lift", "Dwarven Village", "Palace Bridge", "Royal Palace", "Royal Quarters", "Barracks of Heroes", "Grand Library",
			"Hanging Court", "Lava Springs", "Forge Basin", "The Forge", "Rampart's Quarry", "Upper Mines", "Cliffside Veins", "Divan's Gateway", "Great Ice Wall",
			"Aristocrat Passage", "Royal Mines", "Goblin Burrows", "Far Reserve", "Miner's Guild", "Ironman's Guild", "Hanging Terrace", "C&C Minecarts Co.",
			"Gates to the Mines", "The Mist", "Abandoned Quarry", "Dwarven Base Camp", "Fossil Research Center", "Glacite Tunnels", "Great Glacite Lake",
			"Grandpa Wolf's Cave", "Glacite Mineshafts", "Glacite Mineshaft");

	private static Set<String> names(String... names) {
		Set<String> out = new HashSet<>();
		for (String name : names) out.add(tidy(name));
		return Set.copyOf(out);
	}

	/** Letters, digits and single spaces: Hypixel hides emoji in the middle of scoreboard lines. */
	private static String tidy(String name) {
		return name.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9 ]", "").replaceAll(" +", " ").trim();
	}

	/**
	 * The location in a scoreboard line like " ⏣ Coal Mine", null when it's another line. Goes by
	 * there being a symbol in front rather than which one, because Hypixel has changed it.
	 */
	public static String zone(String line) {
		String s = line.strip();
		if (s.isEmpty()) return null;
		int at = 0;
		while (at < s.length() && s.charAt(at) >= 128 && !Character.isLetterOrDigit(s.codePointAt(at))) at += Character.charCount(s.codePointAt(at));
		if (at == 0 || at == s.length() || s.charAt(at) != ' ') return null;
		// "᠅ Mithril: 1,234" and the like
		if (s.indexOf(':') >= 0) return null;
		String name = tidy(s.substring(at));
		return name.isEmpty() || name.equals("none") ? null : name;
	}

	/**
	 * @param island the tab list's "Area:", null when it isn't there
	 * @param zones  every line {@link #zone} took for a location. An Ironman's scoreboard has a second one, for example
	 */
	public static Kind kind(String island, Set<String> zones) {
		boolean spot = zones.stream().anyMatch(SPOTS::contains);
		if (island != null) {
			String name = tidy(island);
			for (String mining : ISLANDS) if (name.contains(mining)) return Kind.MINING;
			// The Rift has its own Bastion
			return spot && !name.contains("rift") ? Kind.MINING : Kind.OTHER;
		}
		if (zones.isEmpty()) return Kind.UNKNOWN;
		return spot || zones.stream().anyMatch(ON_ISLANDS::contains) ? Kind.MINING : Kind.OTHER;
	}

	/** What you get from a block outside the mining islands, where they're the game's ordinary ones. */
	private static final Map<String, Set<Resource>> BLOCKS = Map.ofEntries(
			Map.entry("coal_ore", Set.of(Resource.COAL)), Map.entry("coal_block", Set.of(Resource.COAL)),
			Map.entry("iron_ore", Set.of(Resource.IRON)), Map.entry("iron_block", Set.of(Resource.IRON)),
			Map.entry("gold_ore", Set.of(Resource.GOLD)), Map.entry("gold_block", Set.of(Resource.GOLD)), Map.entry("nether_gold_ore", Set.of(Resource.GOLD)),
			Map.entry("lapis_ore", Set.of(Resource.LAPIS)), Map.entry("lapis_block", Set.of(Resource.LAPIS)),
			Map.entry("redstone_ore", Set.of(Resource.REDSTONE)), Map.entry("redstone_block", Set.of(Resource.REDSTONE)),
			Map.entry("emerald_ore", Set.of(Resource.EMERALD)), Map.entry("emerald_block", Set.of(Resource.EMERALD)),
			Map.entry("diamond_ore", Set.of(Resource.DIAMOND)), Map.entry("diamond_block", Set.of(Resource.DIAMOND)),
			Map.entry("copper_ore", Set.of(Resource.COPPER)),
			Map.entry("nether_quartz_ore", Set.of(Resource.QUARTZ)), Map.entry("quartz_block", Set.of(Resource.QUARTZ)),
			Map.entry("sponge", Set.of(Resource.SULPHUR)), Map.entry("wet_sponge", Set.of(Resource.SULPHUR)),
			Map.entry("obsidian", Set.of(Resource.OBSIDIAN)), Map.entry("glowstone", Set.of(Resource.GLOWSTONE)),
			Map.entry("red_sand", Set.of(Resource.RED_SAND)), Map.entry("sand", Set.of(Resource.SAND)),
			Map.entry("mycelium", Set.of(Resource.MYCELIUM)), Map.entry("netherrack", Set.of(Resource.NETHERRACK)),
			Map.entry("end_stone", Set.of(Resource.END_STONE)), Map.entry("gravel", Set.of(Resource.GRAVEL, Resource.FLINT)),
			Map.entry("ice", Set.of(Resource.ICE)), Map.entry("snow", Set.of(Resource.SNOW)), Map.entry("snow_block", Set.of(Resource.SNOW)),
			Map.entry("cobblestone", Set.of(Resource.COBBLESTONE)), Map.entry("stone", Set.of(Resource.STONE, Resource.COBBLESTONE)));

	/** @param block the block's name in the game, like "deepslate_coal_ore" */
	static Set<Resource> drops(String block) {
		return BLOCKS.getOrDefault(block.startsWith("deepslate_") ? block.substring(10) : block, Set.of());
	}
}
