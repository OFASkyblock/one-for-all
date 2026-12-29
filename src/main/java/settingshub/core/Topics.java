package settingshub.core;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The hub's categories and how a feature is sorted into one. Nothing in the mods says "this is a
 * mining feature" in a shared way, so this scores keywords: the mod's own category names count
 * most, then the feature's section and name, then its description. It will get some wrong, which is
 * why every row still says which mod and where in that mod it comes from.
 */
public final class Topics {
	private Topics() {}

	public static final Topic INTERFACE = new Topic("Interface", "HUD elements, overlays, the scoreboard, tab list and menus.",
			"item_frame", 0xFF72C6F2, true,
			"hud, gui, overlay, display, scoreboard, sidebar, tab list, tablist, widget, ui, visual, visuals, menu, screen, "
					+ "status bar, health bar, mana bar, title, notification, toast, theme, position, scale, fancy, compact tab, ui visual")
			.sub("Scoreboard & Tab", "oak_sign", "scoreboard, sidebar, tab list, tablist, tab, player list")
			.sub("Status Bars", "glistering_melon_slice", "status bar, health bar, mana bar, bar, defense, speed, xp bar")
			.sub("Overlays & Widgets", "painting", "overlay, widget, hud, display, counter, timer")
			.sub("Titles & Alerts", "bell", "title, notification, alert, toast, sound, warning")
			.sub("Menus & Screens", "book", "menu, screen, gui, container, quick nav, quick navigation, inventory screen, search");

	public static final Topic GARDEN = new Topic("Garden", "Farming, crops, visitors, pests and Jacob's contests.",
			"wheat", 0xFF7CCB4A, false,
			"garden, farming, farm, crop, visitor, pest, jacob, contest, composter, plot, greenhouse, farming fortune, wheat, carrot, "
					+ "potato, pumpkin, melon, cactus, cocoa, sugar cane, nether wart, mushroom, sunflower, moonflower, wild rose, "
					+ "sprayonator, vacuum, pesthunter, anita, farming tool, hoe, dicer, copper, organic matter, mooshroom, chip")
			.sub("Visitors", "emerald", "visitor, offer, accept, refuse, visitor reward")
			.sub("Pests", "cobweb", "pest, vacuum, spray, sprayonator, infest, pesthunter, plot pest")
			.sub("Jacob's Contests", "golden_hoe", "jacob, contest, medal, anita, contest timer")
			.sub("Crops & Tools", "carrot", "crop, fortune, farming tool, hoe, dicer, cultivating, yaw, pitch, lane, farming speed, keybind, crop milestone, milestone")
			.sub("Composter", "bone_meal", "composter, compost, organic matter, fuel")
			.sub("Plots & Greenhouse", "map", "plot, greenhouse, barn skin, plot border");

	public static final Topic CRIMSON = new Topic("Crimson Isle", "The Crimson Isle, Kuudra, the Dojo and factions.",
			"magma_cream", 0xFFFF8C2E, false,
			"crimson, crimson isle, nether, kuudra, ballista, supply, pearl, pre spot, fresh tool, vesuvius, dojo, reputation, faction, "
					+ "mage, barbarian, ashfang, matriarch, vanquisher, magma boss, bladesoul, blade soul, mini boss, infernal, kuudra key")
			.sub("Kuudra", "fire_charge", "kuudra, ballista, supply, pearl, pre, pre spot, fresh tool, vesuvius, crate, build, perk, kuudra key, tentacle")
			.sub("Dojo", "bamboo", "dojo, discipline, swiftness, tenacity, mastery, stamina, control, force")
			.sub("Reputation & Quests", "paper", "reputation, quest, faction, daily, rep, mage, barbarian");

	public static final Topic RIFT = new Topic("The Rift", "Everything in The Rift dimension.",
			"ender_eye", 0xFF9B6BFF, false,
			"rift, the rift, mote, timecharm, enigma soul, enigma, montezuma, wizardman, mirrorverse, wilted, crux, living metal, larva, "
					+ "blobbercyst, colosseum, agaricus, effigy, ubik, dreadfarm, west village, barry, leech, silkworm, rift time")
			.sub("Enigma Souls & Timecharms", "clock", "enigma, enigma soul, soul, timecharm, montezuma")
			.sub("Areas", "map", "mirrorverse, colosseum, village, dreadfarm, mountaintop, crux, living cave, wizard tower, lagoon, stillgore");

	public static final Topic FISHING = new Topic("Fishing", "Sea creatures, trophy fish, lava fishing and hotspots.",
			"fishing_rod", 0xFF3C8DDA, false,
			"fishing, fish, fisher, sea creature, trophy, trophy fish, lava fishing, hotspot, bobber, fishing rod, rod, bait, reel, "
					+ "thunder, jawbus, lord jawbus, golden fish, angler, fishing festival, shark, flaming worm, chum, totem, plhlegblast, "
					+ "sea, water, squid, marina, catch")
			.sub("Sea Creatures", "cod", "sea creature, creature, jawbus, thunder, kraken, rare, spawn, mob, alert, ragnarok, wiki tiki, titanoboa")
			.sub("Trophy Fish", "tropical_fish", "trophy, trophy fish, odger, golden fish")
			.sub("Lava Fishing", "lava_bucket", "lava, magma, plhlegblast, flaming worm, lava fishing")
			.sub("Hotspots & Bobber", "string", "hotspot, bobber, timer, reel, catch, totem, bait, rod, hook")
			.sub("Trackers", "paper", "tracker, profit, drop, loot, stat");

	public static final Topic MINING = new Topic("Mining", "Dwarven Mines, the Crystal Hollows, Glacite tunnels, HotM and powder.",
			"diamond_pickaxe", 0xFF5FB4E0, false,
			"mining, mine, miner, dwarven, dwarven mine, crystal hollow, hollow, glacite, mineshaft, tunnel, fossil, excavator, hotm, "
					+ "heart of the mountain, powder, mithril, gemstone, commission, nucleus, scatha, worm, corpse, vanguard, goblin, "
					+ "sky mall, drill, pickaxe, pickonimbus, king talisman, fetchur, puzzler, emissary, star cult, monolith, metal detector, "
					+ "divan, jungle temple, deep cavern, umber, tungsten, ore, treasure chest, lock pick, mining event, raffle, mole, "
					+ "block break, mining speed, titanium")
			.sub("HotM & Powder", "gunpowder", "hotm, heart of the mountain, powder, sky mall, perk, token, mining speed, level stack, powder spent")
			.sub("Commissions", "paper", "commission, emissary, pigeon, royal pigeon, commission waypoint")
			.sub("Dwarven Mines", "iron_pickaxe", "dwarven, dwarven mine, fetchur, puzzler, star cult, fallen star, monolith, king, goblin, mithril, titanium, deep cavern")
			.sub("Crystal Hollows", "amethyst_shard", "crystal hollow, hollow, nucleus, divan, metal detector, jungle, temple, treasure chest, lock pick, crystal, "
					+ "bal, worm, scatha, area wall, precursor, goblin queen, powder chest, chest timer")
			.sub("Glacite & Mineshafts", "prismarine_crystals", "glacite, mineshaft, tunnel, corpse, vanguard, cold, umber, tungsten, fossil, excavator, basecamp, tunnel map")
			.sub("Mining Events", "firework_rocket", "mining event, event tracker, raffle, goblin raid, gone with the wind, better together, mithril gourmand");

	public static final Topic FORAGING = new Topic("Foraging", "Trees, Galatea and the Moonglade.",
			"oak_sapling", 0xFF5BAA3A, false,
			"foraging, forage, tree, axe, log, galatea, moonglade, park, agatha, lumber, sweep, treecapitator, fig, mangrove, "
					+ "lushlilac, tree gift, forest, whisper");

	public static final Topic HUNTING = new Topic("Hunting", "Hunting mobs for shards and attributes.",
			"lead", 0xFFC9A46A, false,
			"hunting, hunt, shard, attribute, trap, lasso, fusion, hunting box, shard tracker");

	public static final Topic COMBAT = new Topic("Combat", "Mobs, bosses, abilities and combat gear.",
			"iron_sword", 0xFFD04848, false,
			"combat, damage, mob, health, bestiary, ender dragon, the end, end island, zealot, summoning eye, golem, arachne, ghost, kill, ragnarock, "
					+ "ability, flare, power orb, deployable, quiver, arrow, crit, ferocity, damage indicator, boss bar, gyro, wand, reaper")
			.sub("Mobs & Bosses", "iron_sword", "mob, boss, ender dragon, zealot, golem, arachne, ghost, the end, damage indicator, health")
			.sub("Abilities & Gear", "bow", "ability, cooldown, ragnarock, flare, orb, power orb, deployable, quiver, arrow, gyro, wand, reaper, armor")
			.sub("Bestiary", "book", "bestiary");

	public static final Topic SLAYERS = new Topic("Slayers", "Revenant, Tarantula, Sven, Voidgloom, Inferno and Riftstalker.",
			"rotten_flesh", 0xFFB0283C, false,
			"slayer, revenant, zombie slayer, tarantula, broodfather, spider slayer, sven, packmaster, wolf slayer, voidgloom, "
					+ "enderman slayer, seraph, inferno, demonlord, blaze slayer, riftstalker, vampire, bloodfiend, miniboss, slayer quest, "
					+ "slayer boss, atoned horror, voidling, nukekubi, fire pillar, yang glyph, glyph, hellion, twinclaw")
			.sub("Revenant Horror", "rotten_flesh", "revenant, zombie slayer, atoned horror, zombie")
			.sub("Tarantula", "spider_eye", "tarantula, broodfather, spider, spider slayer, brood")
			.sub("Sven Packmaster", "bone", "sven, packmaster, wolf, wolf slayer")
			.sub("Voidgloom Seraph", "ender_pearl", "voidgloom, seraph, enderman, enderman slayer, glyph, yang glyph, beacon, nukekubi, voidling")
			.sub("Inferno Demonlord", "blaze_powder", "inferno, demonlord, blaze slayer, fire pillar, pillar, hellion, demon, quazii, typhoeus")
			.sub("Riftstalker", "redstone", "riftstalker, vampire, bloodfiend, twinclaw, ichor, steak stake");

	public static final Topic DUNGEONS = new Topic("Dungeons", "The Catacombs: puzzles, maps, Floor 7 and loot.",
			"bone", 0xFFB05CFF, false,
			"dungeon, catacomb, floor, master mode, m7, f7, croesus, puzzle, terminal, secret, blessing, mimic, spirit leap, leap, "
					+ "party finder, blood, watcher, livid, necron, goldor, storm, maxor, wither king, sadan, thorn, bonzo, scarf, "
					+ "professor, wither door, blood door, dungeon map, score, spirit bear, simon say, arrow align, relic, ice fill, "
					+ "water board, waterboard, creeper beam, three weirdo, tic tac toe, boulder, teleport maze, trivia, mage beam, "
					+ "dungeon breaker, crypt, kismet, m7 dragon, wither dragon, device, lever, melody")
			.sub("Floor 7 & Bosses", "nether_star", "terminal, device, simon say, arrow align, melody, goldor, necron, storm, maxor, wither king, relic, "
					+ "dragon, m7, f7, boss, livid, sadan, tick timer, lever, sharp shooter, phase, terracotta, thorn, bonzo, scarf, professor")
			.sub("Puzzles", "lever", "puzzle, ice fill, water board, waterboard, creeper beam, three weirdo, tic tac toe, boulder, teleport maze, "
					+ "tp maze, trivia, quiz, blaze, silverfish, ice path, higher lower, beam")
			.sub("Map & Score", "map", "map, score, secret, room, mimic, prince, death, crypt, door")
			.sub("Party Finder", "name_tag", "party finder, party, kick, requeue, queue, dungeon queue")
			.sub("Loot & Chests", "chest_minecart", "croesuss, chest, loot, kismet, profit, reward, chest profit")
			.sub("Classes & Items", "bow", "blessing, mage beam, breaker, class, invincibility, leap, spirit leap, ultimate, healer, tank, archer, berserk");

	public static final Topic DIANA = new Topic("Diana", "Mythological Ritual: burrows, guesses and rare mobs.",
			"iron_shovel", 0xFFE4573F, false,
			"diana, mythological, burrow, griffin, spade, ancestral spade, inquisitor, minos, minotaur, gaia, champion, sphinx, "
					+ "manticore, king mino, chimera, mytho, arrow guess, spade guess, rare mob, mythological creature, chain")
			.sub("Burrows & Guesses", "iron_shovel", "burrow, guess, arrow guess, spade guess, spade, waypoint, chain, particle")
			.sub("Rare Mobs", "golden_axe", "inquisitor, rare mob, rare, sphinx, manticore, minos, king mino, champion, minotaur, mob, spawn, inq")
			.sub("Trackers & Loot", "gold_nugget", "tracker, loot, drop, profit, chimera, stat, rng")
			.sub("Warps", "ender_pearl", "warp, hub warp");

	public static final Topic EVENTS = new Topic("Events", "Hoppity, Jerry's Workshop, Spooky, the Carnival and mayors.",
			"cake", 0xFFF2C744, false,
			"event, hoppity, chocolate, chocolate factory, rabbit, egg, jerry, spooky, great spook, carnival, mayor, election, century, "
					+ "new year, season of jerry, winter, gift, festival, fear, trick or treat, halloween, easter, primal")
			.sub("Hoppity & Chocolate", "cocoa_beans", "hoppity, chocolate, rabbit, egg, factory, easter, stray")
			.sub("Winter & Jerry", "snowball", "jerry, winter, gift, reindrake, season of jerry, frosty, workshop")
			.sub("Spooky", "pumpkin_pie", "spooky, great spook, fear, trick or treat, halloween, primal fear")
			.sub("Carnival", "firework_rocket", "carnival, catch a fish, zombie shootout, fruit digging")
			.sub("Mayors", "golden_helmet", "mayor, election, minister, aatrox, diaz, marina, paul, foxy, finnegan, jerry perk");

	public static final Topic ITEMS = new Topic("Items & Inventory", "Item tooltips, storage, pets, the wardrobe and your hotbar.",
			"bundle", 0xFFC9A43A, true,
			"inventory, item, tooltip, storage, backpack, ender chest, wardrobe, pet, sack, hotbar, slot, slot bind, loadout, "
					+ "equipment, accessory, talisman, magical power, enchant, enchantment, reforge, rarity, stack size, museum, anvil, "
					+ "craft, recipe, minion, collection, dye, item ability, item number, item star")
			.sub("Tooltips", "name_tag", "tooltip, lore, item info, item number, stack size, item star, rarity")
			.sub("Storage & Sacks", "leather", "storage, backpack, ender chest, sack, vault, chest")
			.sub("Pets & Wardrobe", "leather_chestplate", "pet, wardrobe, equipment, loadout, armor")
			.sub("Hotbar & Slots", "tripwire_hook", "hotbar, slot, slot bind, slot lock, lock slot")
			.sub("Minions", "hopper", "minion, hopper, compactor")
			.sub("Accessories", "heart_of_the_sea", "accessory, talisman, magical power, enrichment, bag");

	public static final Topic ECONOMY = new Topic("Economy", "The Auction House, Bazaar, prices and profit.",
			"gold_ingot", 0xFFFFD34D, true,
			"auction, auction house, ah, bazaar, bz, price, coin, profit, money, npc price, lowest bin, lbin, flip, sell, buy, order, "
					+ "trade, dark auction, cost, worth, value, networth, net worth, estimated value, motes price")
			.sub("Auction House", "emerald", "auction, auction house, ah, bin, bid, lowest bin, dark auction")
			.sub("Bazaar", "paper", "bazaar, bz, order, insta sell, instabuy")
			.sub("Prices & Value", "gold_nugget", "price, value, worth, networth, net worth, profit, cost, npc price, estimated");

	public static final Topic CHAT = new Topic("Chat", "Chat filters, party and guild messages, and formatting.",
			"writable_book", 0xFF8FD6B4, true,
			"chat, message, filter, spam, party chat, guild, private message, chat command, chat formatting, emoji, hide message, "
					+ "compact, player chat, chat tab, friend, boop")
			.sub("Filters & Spam", "barrier", "filter, hide, spam, compact, block, hide message")
			.sub("Party & Guild", "name_tag", "party, guild, friend, command, party command, chat command")
			.sub("Formatting", "ink_sac", "format, formatting, color, rank, emoji, timestamp, chat tab, chat formatting");

	public static final Topic SKILLS = new Topic("Skills & Progress", "Skill progress, levels, collections and the SkyBlock level.",
			"experience_bottle", 0xFF7FD67F, true,
			"skill, skill progress, xp, experience, level, collection, skyblock level, sb level, milestone, progress, skill overflow");

	public static final Topic WORLD = new Topic("World & Rendering", "Waypoints, highlights, other players, the camera and performance.",
			"spyglass", 0xFFA9E4EE, true,
			"render, rendering, waypoint, highlight, glow, outline, entity, hide player, other player, camera, fov, fog, particle, "
					+ "fullbright, etherwarp, teleport, lighting, tracer, esp, nametag, skin, performance, optimizer, fps")
			.sub("Waypoints", "compass", "waypoint, coordinate, coord, temporary waypoint")
			.sub("Highlights", "glowstone_dust", "highlight, glow, outline, esp, box")
			.sub("Players", "armor_stand", "player, hide player, nametag, skin, player size, other player")
			.sub("Camera & Visuals", "spyglass", "camera, fov, fog, particle, fullbright, render, rendering, weather, lighting, etherwarp")
			.sub("Performance", "redstone", "performance, optimizer, fps, lag, ping, tps");

	public static final Topic GENERAL = new Topic("General", "Keybinds, commands, updates and everything else.",
			"comparator", 0xFF9AA3AD, true,
			"misc, miscellaneous, general, other, utility, qol, keybind, command, shortcut, quick nav, quick navigation, about, "
					+ "update, debug, dev, developer, config, discord, rpc, privacy, helper")
			.sub("Keybinds & Commands", "tripwire_hook", "keybind, command, shortcut, quick nav, quick navigation, navigation, hotkey")
			.sub("Updates & About", "book", "update, about, version, changelog, auto update, stream")
			.sub("Developer", "repeater", "debug, dev, developer, test, log");

	/** Display order in the sidebar. */
	public static final List<Topic> ALL = List.of(
			INTERFACE, GARDEN, CRIMSON, RIFT, FISHING, MINING, FORAGING, HUNTING, COMBAT, SLAYERS, DUNGEONS, DIANA, EVENTS,
			ITEMS, ECONOMY, CHAT, SKILLS, WORLD, GENERAL);

	/** Where a feature goes. */
	public record Place(Topic topic, Topic.Sub sub) {}

	/** The place with these names, or null when there's no such topic or subcategory. */
	public static Place find(String topicName, String subName) {
		for (Topic topic : ALL) {
			if (!topic.name.equals(topicName)) continue;
			for (Topic.Sub sub : topic.allSubs()) if (sub.name.equals(subName)) return new Place(topic, sub);
		}
		return null;
	}

	/**
	 * Picks the topic and subcategory for one feature.
	 *
	 * @param category the mod's own menu path to it, outermost first ("Mining", "HotM")
	 * @param group    the sections inside that ("Powder Tracker")
	 */
	public static Place classify(String modId, List<String> category, List<String> group, String title, String description) {
		return KNOWN.computeIfAbsent(new Asked(modId, category, group, title, description), Topics::sort);
	}

	private record Asked(String modId, List<String> category, List<String> group, String title, String description) {}

	/** Where features were sorted to earlier. The same feature always goes to the same place. */
	private static final Map<Asked, Place> KNOWN = new ConcurrentHashMap<>();

	private static Place sort(Asked asked) {
		List<List<String>> category = asked.category.stream().map(Words::tokens).toList();
		List<List<String>> group = asked.group.stream().map(Words::tokens).toList();
		List<String> title = Words.tokens(asked.title), description = Words.tokens(asked.description);
		Topic best = null;
		double bestScore = 0;
		for (Topic topic : ALL) {
			double score = prior(asked.modId, asked.category, topic);
			for (int i = 0; i < category.size(); i++) score += topic.keywords.hits(category.get(i)) * (i == 0 ? 5 : 4);
			for (List<String> part : group) score += topic.keywords.hits(part) * 3;
			score += topic.keywords.hits(title) * 3;
			score += Math.min(2, topic.keywords.hits(description));
			if (topic.generic) score *= 0.8;
			if (score > bestScore) {
				bestScore = score;
				best = topic;
			}
		}
		if (best == null) best = GENERAL;
		return new Place(best, sub(best, category, group, title, description));
	}

	private static Topic.Sub sub(Topic topic, List<List<String>> category, List<List<String>> group, List<String> title, List<String> description) {
		Topic.Sub best = topic.general;
		double bestScore = 0;
		for (Topic.Sub sub : topic.subs) {
			double score = 0;
			// The outermost category is usually the topic itself ("Mining"), the next one is the useful bit ("HotM")
			for (int i = 1; i < category.size(); i++) score += sub.keywords.hits(category.get(i)) * 4;
			if (category.size() == 1) score += sub.keywords.hits(category.get(0)) * 2;
			for (List<String> part : group) score += sub.keywords.hits(part) * 3;
			score += sub.keywords.hits(title) * 3;
			score += Math.min(2, sub.keywords.hits(description));
			if (score > bestScore) {
				bestScore = score;
				best = sub;
			}
		}
		return best;
	}

	/** What the mod itself says, where it says something useful about topics. */
	private static double prior(String modId, List<String> category, Topic topic) {
		String id = modId.toLowerCase(Locale.ROOT);
		String top = category.isEmpty() ? "" : category.get(0).toLowerCase(Locale.ROOT);
		// Switches for the mod's developers are named after the feature they cut off
		if (top.equals("dev")) return topic == GENERAL ? 40 : 0;
		return switch (id) {
			case "feesh" -> topic == FISHING ? 6 : 0;
			case "sbo" -> topic == DIANA ? 8 : 0;
			case "odin" -> switch (top) {
				case "dungeon", "boss" -> topic == DUNGEONS ? 8 : 0;
				case "nether" -> topic == CRIMSON ? 8 : 0;
				case "render" -> topic == WORLD ? 3 : 0;
				default -> 0;
			};
			default -> 0;
		};
	}
}
