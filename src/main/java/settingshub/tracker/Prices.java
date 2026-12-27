package settingshub.tracker;

import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import settingshub.core.Hub;
import settingshub.core.Web;
import settingshub.tracker.MiningTracker.Resource;

/**
 * What the things you mine sell for, from Hypixel's public Bazaar prices.
 *
 * Each one is worth what it brings in the form that sells best right now: Rough Rubies sell for
 * less than the same Rubies crafted into Fine ones, so those count as Fine. It's always the price
 * for selling on the spot. Sell offers can bring more, but for items that hardly trade the listed
 * price is fantasy (Flawed Amethyst can be listed at six times what anybody pays). Selling to an
 * NPC is the least anything is worth.
 */
public final class Prices {
	public static final Prices INSTANCE = new Prices();

	private static final String BAZAAR = "https://api.hypixel.net/v2/skyblock/bazaar";
	private static final long EVERY = 10 * 60_000, RETRY = 2 * 60_000;

	/** For one base item, from Hypixel's item list. The bigger forms all sell for the same per item. */
	private static final Map<Resource, Double> NPC = new EnumMap<>(Resource.class);

	static {
		npc(8, Resource.MITHRIL, Resource.DIAMOND);
		npc(20, Resource.TITANIUM);
		npc(12, Resource.GLACITE);
		npc(10, Resource.UMBER, Resource.TUNGSTEN, Resource.SULPHUR);
		npc(7, Resource.OBSIDIAN);
		npc(6, Resource.EMERALD);
		npc(5, Resource.RED_SAND, Resource.MYCELIUM);
		npc(4, Resource.QUARTZ, Resource.FLINT);
		npc(3, Resource.GOLD, Resource.IRON, Resource.GRAVEL);
		npc(2, Resource.GLOWSTONE, Resource.SAND, Resource.END_STONE);
		npc(1, Resource.COAL, Resource.REDSTONE, Resource.NETHERRACK, Resource.SNOW, Resource.HARD_STONE, Resource.COBBLESTONE, Resource.STONE);
		npc(0.5, Resource.LAPIS, Resource.COPPER, Resource.ICE);
		for (Resource r : Resource.values()) if (r.gemstone) npc(3, r);
	}

	private static void npc(double price, Resource... resources) {
		for (Resource r : resources) NPC.put(r, price);
	}

	private static final Pattern STATUS = Pattern.compile("\"quick_status\"\\s*:\\s*\\{([^{}]*)}");
	private static final Pattern PRODUCT = Pattern.compile("\"productId\"\\s*:\\s*\"([^\"]+)\"");
	private static final Pattern SELL = Pattern.compile("\"sellPrice\"\\s*:\\s*([0-9.eE+-]+)");

	private volatile Map<Resource, Double> prices = Map.of();
	private volatile boolean busy, failed;
	private volatile long nextTry;

	/** Coins for one, 0 when it isn't known (yet) or can't be sold, like powder. */
	public double of(Resource r) {
		return prices.getOrDefault(r, 0.0);
	}

	public boolean known() {
		return !prices.isEmpty();
	}

	/** Asked and got no answer, and there's nothing from before. */
	public boolean unreachable() {
		return failed && !known();
	}

	/** Call while prices are on screen: gets them in the background when they're due. */
	public void wanted(long now) {
		if (busy || now < nextTry) return;
		busy = true;
		Web.background("One For All prices", () -> {
			boolean ok = false;
			try {
				ok = load(Web.get(BAZAAR, 30_000_000));
				if (!ok) Hub.LOG.info("[One For All] the Bazaar's answer had no prices in it");
			} catch (Exception e) {
				Hub.LOG.info("[One For All] couldn't get Bazaar prices: {}", e.toString());
			}
			failed = !ok;
			nextTry = System.currentTimeMillis() + (ok ? EVERY : RETRY);
			busy = false;
		});
	}

	/** Reads the Bazaar's answer. @return false when there's nothing useful in it */
	public boolean load(String json) {
		Map<String, MiningTracker.Unit> units = MiningTracker.units();
		Map<Resource, Double> best = new HashMap<>();
		Matcher status = STATUS.matcher(json);
		while (status.find()) {
			String body = status.group(1);
			Matcher product = PRODUCT.matcher(body), sell = SELL.matcher(body);
			if (!product.find() || !sell.find()) continue;
			MiningTracker.Unit unit = units.get(product.group(1));
			if (unit == null) continue;
			try {
				double each = Double.parseDouble(sell.group(1)) / unit.weight();
				if (each > 0 && each < 1e9) best.merge(unit.resource(), each, Math::max);
			} catch (NumberFormatException e) {
				// Not a price
			}
		}
		if (best.isEmpty()) return false;
		NPC.forEach((r, price) -> best.merge(r, price, Math::max));
		prices = Map.copyOf(best);
		return true;
	}

	/** For the tests and previews. */
	void clear() {
		prices = Map.of();
		failed = false;
		nextTry = 0;
	}

	/** "950", "12.4k", "4.25M" or "1.2B". */
	public static String coins(double n) {
		if (n >= 999_950_000) return cut(n / 1e9, 2) + "B";
		if (n >= 999_500) return cut(n / 1e6, n >= 99_950_000 ? 0 : n >= 9_995_000 ? 1 : 2) + "M";
		if (n >= 1_000) return cut(n / 1e3, n >= 99_950 ? 0 : 1) + "k";
		return Long.toString(Math.round(n));
	}

	private static String cut(double n, int digits) {
		String text = String.format(java.util.Locale.ROOT, "%." + digits + "f", n);
		return digits == 0 ? text : text.replaceAll("0+$", "").replaceAll("\\.$", "");
	}
}
