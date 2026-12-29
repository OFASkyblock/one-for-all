package settingshub.core;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.ModContainer;
import net.fabricmc.loader.api.metadata.ModMetadata;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import settingshub.adapter.Adapter;
import settingshub.adapter.ButcherAdapter;
import settingshub.adapter.MoulConfigAdapter;
import settingshub.adapter.OdinAdapter;
import settingshub.adapter.ResourcefulConfigAdapter;
import settingshub.adapter.SboAdapter;
import settingshub.adapter.YaclAdapter;

/** Finds the installed Skyblock mods and asks the right adapter to read each one. */
public final class Hub {
	public static final Logger LOG = LoggerFactory.getLogger("One For All");
	public static final String MOD_ID = "oneforall";
	/** Where the menu's "Donate" goes. */
	public static final String DONATE_URL = "https://ko-fi.com/ofaskyblock";
	public static final String GITHUB_URL = "https://github.com/OFASkyblock/one-for-all";

	/** Mods that are always treated as Skyblock mods, whatever their description says. */
	private static final Set<String> KNOWN = Set.of(
			"skyblocker", "skyhanni", "feesh", "skyocean", "sbo", "butcher", "odin", "firmament",
			"skyblock-overhaul", "skycofl", "soopyaddons", "catharsis", "dulkirmod", "skyblocktweaks", "skytils");

	/** Libraries that mention Hypixel or SkyBlock but have nothing to configure. */
	private static final Set<String> IGNORED = Set.of(MOD_ID, "hm-api", "hypixel-mod-api", "render-chest", "meowdding-lib",
			"resourcefullib", "resourcefulconfig", "resourcefulconfigkt", "yet_another_config_lib_v3", "olympus");

	/** Most specific first: the first adapter that supports a mod reads it. */
	private static final List<Adapter> ADAPTERS = List.of(
			new MoulConfigAdapter(),
			new SboAdapter(),
			new ButcherAdapter(),
			new OdinAdapter(),
			new ResourcefulConfigAdapter(),
			new YaclAdapter());

	private static List<ModEntry> mods = List.of();
	private static long lastRefresh;

	private Hub() {}

	public static List<ModEntry> mods() {
		return mods;
	}

	public static long lastRefresh() {
		return lastRefresh;
	}

	/** The mods {@link #warmUp} still has to read, null before it started. */
	private static Iterator<ModContainer> toWarm;
	private static final List<ModEntry> warmed = new ArrayList<>();
	private static int warmTicks;
	private static long warmLongest;

	/**
	 * Reading a mod the first time in a game is slow, because its settings code has to load first. So
	 * once the game is up this reads every mod one time, one after the other with a pause in between,
	 * and the first time you open the hub is as quick as the others. The result is thrown away: the hub
	 * always reads the mods again, to show what's true right then. Call every tick.
	 */
	public static void warmUp() {
		if (toWarm != null && !toWarm.hasNext() || ++warmTicks % 5 != 0) return;
		if (toWarm == null) {
			toWarm = FabricLoader.getInstance().getAllMods().stream().filter(Hub::isSkyblockMod).toList().iterator();
			return;
		}
		long start = System.nanoTime();
		warmed.add(load(toWarm.next(), null));
		warmLongest = Math.max(warmLongest, (System.nanoTime() - start) / 1_000_000);
		if (toWarm.hasNext()) return;
		LOG.info("[One For All] read {} mods ahead of time, {} ms at most for one", warmed.size(), warmLongest);
		// Sorting only looks at what was just read, so it doesn't have to hold up the game
		List<ModEntry> read = List.copyOf(warmed);
		warmed.clear();
		Thread thread = new Thread(() -> {
			try {
				Library.sort(read);
			} catch (Throwable t) {
				LOG.warn("[One For All] couldn't sort the settings ahead of time", t);
			}
		}, "One For All warm-up");
		thread.setDaemon(true);
		thread.start();
	}

	/** Re-reads every mod. Runs each time the hub opens, so it has to stay quick. */
	public static void refresh(Screen host) {
		long start = System.nanoTime();
		// Opened before the warm-up was done: no use in going on with it
		toWarm = Collections.emptyIterator();
		warmed.clear();
		List<ModEntry> found = new ArrayList<>();
		for (ModContainer mod : FabricLoader.getInstance().getAllMods()) {
			if (!isSkyblockMod(mod)) continue;
			ModEntry entry = load(mod, host);
			if (!entry.settings.isEmpty() || entry.hasOpener() || entry.problem != null) found.add(entry);
		}
		// One For All's own features (the mining tracker)
		ModEntry own = settingshub.tracker.OwnSettings.entry(MOD_ID);
		FabricLoader.getInstance().getModContainer(MOD_ID).ifPresent(mod -> own.version = mod.getMetadata().getVersion().getFriendlyString());
		found.add(own);
		found.sort(Comparator.comparing((ModEntry e) -> e.name.toLowerCase(Locale.ROOT)));
		mods = List.copyOf(found);
		News.compare(mods);
		lastRefresh = System.currentTimeMillis();
		int total = found.stream().mapToInt(e -> e.settings.size()).sum();
		LOG.info("[One For All] read {} settings from {} mods in {} ms", total, found.size(), (System.nanoTime() - start) / 1_000_000);
	}

	private static ModEntry load(ModContainer mod, Screen host) {
		ModMetadata meta = mod.getMetadata();
		ModEntry entry = new ModEntry(meta.getId(), meta.getName());
		entry.version = meta.getVersion().getFriendlyString();
		for (Adapter adapter : ADAPTERS) {
			boolean supported;
			try {
				supported = adapter.supports(mod);
			} catch (Throwable t) {
				supported = false;
			}
			if (!supported) continue;
			try {
				entry.source = adapter.name();
				adapter.load(mod, entry, host);
				return entry;
			} catch (Throwable t) {
				LOG.warn("[One For All] {} couldn't read {}", adapter.name(), meta.getName(), t);
				entry.settings.clear();
				entry.problem = adapter.name() + " couldn't read its settings: " + Setting.describe(t);
			}
		}
		// Nothing could read it: still offer its own menu if Mod Menu knows one
		entry.setOpener(ModMenuBridge.plainOpener(meta.getId()));
		if (entry.hasOpener()) {
			if (entry.source.isEmpty()) entry.source = "Mod Menu";
			entry.settings.add(Setting.link(entry, "Open " + entry.name + " settings",
					"One For All can't read this mod's settings one by one, but it can open the mod's own menu.", "", () -> ""));
		}
		return entry;
	}

	static boolean isSkyblockMod(ModContainer mod) {
		ModMetadata meta = mod.getMetadata();
		String id = meta.getId().toLowerCase(Locale.ROOT);
		if (IGNORED.contains(id) || "builtin".equals(meta.getType())) return false;
		// Jar-in-jar libraries are never mods you configure on their own
		if (mod.getContainingMod().isPresent()) return false;
		if (KNOWN.contains(id)) return true;
		String text = (id + " " + meta.getName() + " " + meta.getDescription()).toLowerCase(Locale.ROOT);
		return text.contains("skyblock") || text.contains("sky block") || text.contains("hypixel");
	}

	/** Saves every mod that was changed from the hub. */
	public static void saveAll() {
		for (ModEntry entry : mods) entry.save();
	}

	public static void setScreen(Screen screen) {
		Minecraft.getInstance().gui.setScreen(screen);
	}

	public static Screen currentScreen() {
		return Minecraft.getInstance().gui.screen();
	}
}
