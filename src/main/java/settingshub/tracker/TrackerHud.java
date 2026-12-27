package settingshub.tracker;

import java.util.ArrayList;
import java.util.List;
import settingshub.ui.Draw;

/**
 * The tracker's box on screen, drawn through {@link Draw} so it has no Minecraft in it.
 * Drawn at (0, 0); whoever calls it moves and scales it into place.
 */
public final class TrackerHud {
	private static final int PAD = 4, ROW = 12, ICON = 16, GOAL = 14;
	private static final int TITLE = 0xFFE8B04A, TEXT = 0xFFECEFF2, DIM = 0xFF9AA3AD, FAINT = 0xFF7A828C, COINS = 0xFFFFC94D;
	private static final int DONE = 0xFF55D86A, BAR_BACK = 0x50FFFFFF;

	private TrackerHud() {}

	private static List<MiningTracker.Resource> rows(MiningTracker t, TrackerConfig c) {
		List<MiningTracker.Resource> out = new ArrayList<>();
		for (MiningTracker.Resource r : MiningTracker.Resource.values()) {
			// A goal always shows, even before anything is mined and even if the item is hidden
			if (c.goals.has(r) || t.total(r) > 0 && !c.hidden.contains(r)) out.add(r);
		}
		return out;
	}

	/** The line under a row with a goal: "34% · 65,500 left · 1h 12m", or "Goal done: 100k". */
	public static String goalLine(MiningTracker t, Goals g, MiningTracker.Resource r) {
		if (g.done(r)) return "Goal done: " + MiningTracker.format(g.target(r));
		int pct = (int) Math.floor(g.fraction(r) * 100);
		String line = pct + "% \u00b7 " + MiningTracker.format(g.left(r)) + " left";
		long eta = Goals.eta(g.left(r), t.perHour(r));
		return eta < 0 ? line : line + " \u00b7 " + Goals.eta(eta);
	}

	private static int rowHeight(TrackerConfig c, MiningTracker.Resource r) {
		return ROW + 2 + (c.goals.has(r) ? GOAL : 0);
	}

	private static String title() {
		return "Mining Tracker";
	}

	private static String time(MiningTracker t, long now) {
		return t.active(now) ? MiningTracker.duration(t.activeMs()) : "paused";
	}

	private static String rate(MiningTracker t, MiningTracker.Resource r) {
		double h = t.perHour(r);
		return h < 0 ? "" : MiningTracker.format(Math.round(h)) + "/h";
	}

	private static String coins(MiningTracker t, MiningTracker.Resource r) {
		double h = t.perHour(r) * Prices.INSTANCE.of(r);
		return h <= 0 ? "" : Prices.coins(h) + "/h";
	}

	/** The line under everything: what it's all worth, and per hour. Null when there's nothing to say. */
	private static String[] coinLine(MiningTracker t, TrackerConfig c, List<MiningTracker.Resource> rows) {
		if (!c.showCoins || rows.isEmpty()) return null;
		if (Prices.INSTANCE.unreachable()) return new String[] {"No prices right now", ""};
		double all = t.coins(Prices.INSTANCE), hour = t.coinsPerHour(Prices.INSTANCE);
		if (all <= 0) return null;
		return new String[] {Prices.coins(all) + " coins", hour < 0 ? "" : Prices.coins(hour) + "/h"};
	}

	/** Where the columns go. */
	private record Columns(int name, int count, int rate, int coins) {
		static Columns of(Draw d, MiningTracker t, TrackerConfig c, List<MiningTracker.Resource> rows) {
			int name = 0, count = 0, rate = 0, coins = 0;
			for (MiningTracker.Resource r : rows) {
				name = Math.max(name, d.width(r.label, false));
				count = Math.max(count, d.width(MiningTracker.format(t.total(r)), false));
				if (c.showPerHour) rate = Math.max(rate, d.width(TrackerHud.rate(t, r), false));
				if (c.showCoins) coins = Math.max(coins, d.width(TrackerHud.coins(t, r), false));
			}
			return new Columns(name, count, rate, coins);
		}

		int width() {
			return ICON + 3 + name + 8 + count + (rate > 0 ? 8 + rate : 0) + (coins > 0 ? 8 + coins : 0);
		}
	}

	/** Width and height of the box. */
	public static int[] size(Draw d, MiningTracker t, TrackerConfig c, long now) {
		List<MiningTracker.Resource> rows = rows(t, c);
		int rowW = Columns.of(d, t, c, rows).width();
		for (MiningTracker.Resource r : rows) {
			if (c.goals.has(r)) rowW = Math.max(rowW, ICON + 3 + d.width(goalLine(t, c.goals, r), false));
		}
		String[] coins = coinLine(t, c, rows);
		if (coins != null) rowW = Math.max(rowW, ICON + 3 + d.width(coins[0], false) + (coins[1].isEmpty() ? 0 : 10 + d.width(coins[1], false)));
		int titleW = d.width(title(), true) + (c.showTime ? 10 + d.width(time(t, now), false) : 0);
		int emptyW = rows.isEmpty() ? d.width("Mine something to start", false) : 0;
		int w = PAD * 2 + Math.max(Math.max(rowW, titleW), emptyW);
		int rowsH = 0;
		for (MiningTracker.Resource r : rows) rowsH += rowHeight(c, r);
		int h = PAD * 2 + 10 + 3 + (rows.isEmpty() ? 10 : rowsH) + (coins == null ? 0 : ROW + 5);
		return new int[] {w, h};
	}

	public static void draw(Draw d, MiningTracker t, TrackerConfig c, long now) {
		int[] size = size(d, t, c, now);
		int w = size[0], h = size[1];
		d.fill(0, 0, w, h, 0x9A0E1014);
		d.fill(0, 0, w, 1, 0x40FFFFFF);
		d.fill(0, 0, 2, h, TITLE);

		d.text(title(), PAD + 1, PAD, TITLE, true, true);
		if (c.showTime) {
			String time = time(t, now);
			d.text(time, w - PAD - d.width(time, false), PAD, t.active(now) ? DIM : FAINT, false, true);
		}
		int y = PAD + 13;
		List<MiningTracker.Resource> rows = rows(t, c);
		if (rows.isEmpty()) {
			d.text("Mine something to start", PAD + 1, y, FAINT, false, true);
			return;
		}

		Columns cols = Columns.of(d, t, c, rows);
		int nameX = PAD + ICON + 3, countRight = nameX + cols.name + 8 + cols.count;
		for (MiningTracker.Resource r : rows) {
			d.item(r.icon, PAD, y - 2);
			d.text(r.label, nameX, y + 2, r.color, false, true);
			String count = MiningTracker.format(t.total(r));
			d.text(count, countRight - d.width(count, false), y + 2, TEXT, false, true);
			if (c.showPerHour) {
				String rate = rate(t, r);
				if (!rate.isEmpty()) d.text(rate, countRight + 8, y + 2, DIM, false, true);
			}
			if (c.showCoins) {
				// Lined up on the right, in gold like coins are everywhere in SkyBlock
				String coins = coins(t, r);
				if (!coins.isEmpty()) d.text(coins, w - PAD - d.width(coins, false), y + 2, COINS, false, true);
			}
			if (c.goals.has(r)) {
				Goals g = c.goals;
				boolean done = g.done(r);
				int barX = nameX, barW = w - PAD - nameX;
				d.fill(barX, y + 13, barX + barW, y + 15, BAR_BACK);
				int filled = (int) Math.round(barW * g.fraction(r));
				if (filled > 0) d.fill(barX, y + 13, barX + filled, y + 15, done ? DONE : r.color);
				d.text(goalLine(t, g, r), nameX, y + 17, done ? DONE : DIM, false, true);
			}
			y += rowHeight(c, r);
		}

		String[] coins = coinLine(t, c, rows);
		if (coins == null) return;
		d.fill(PAD + 1, y + 1, w - PAD, y + 2, 0x30FFFFFF);
		boolean none = Prices.INSTANCE.unreachable();
		d.item("gold_nugget", PAD, y + 3);
		d.text(coins[0], nameX, y + 7, none ? FAINT : COINS, false, true);
		if (!coins[1].isEmpty()) d.text(coins[1], w - PAD - d.width(coins[1], false), y + 7, COINS, false, true);
	}
}
