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

	private static final String TITLE_TEXT = "Mining Tracker", EMPTY = "Mine something to start";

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
	private static String[] coinLine(MiningTracker t, TrackerConfig c, boolean empty) {
		if (!c.showCoins || empty) return null;
		if (Prices.INSTANCE.unreachable()) return new String[] {"No prices right now", ""};
		double all = t.coins(Prices.INSTANCE), hour = t.coinsPerHour(Prices.INSTANCE);
		if (all <= 0) return null;
		return new String[] {Prices.coins(all) + " coins", hour < 0 ? "" : Prices.coins(hour) + "/h"};
	}

	/** One item's line in the box, as text. {@code goal} is null when it has none. */
	private record Row(MiningTracker.Resource item, String count, int countW, String rate, String coins, int coinsW, String goal, boolean done, double filled) {
		int height() {
			return ROW + 2 + (goal == null ? 0 : GOAL);
		}
	}

	/**
	 * Everything in the box and where it goes. The game draws it far more often than it changes, so
	 * whoever draws it keeps this for a moment instead of working it out for every frame.
	 */
	public static final class Box {
		public final int width, height;
		private final List<Row> rows = new ArrayList<>();
		/** Null when it's hidden. */
		private final String time;
		private final int timeW;
		private final boolean active, noPrices;
		private final int countRight;
		/** What it's all worth and per hour, null when there's nothing to say. */
		private final String[] total;
		private final int totalW;

		private Box(Draw d, MiningTracker t, TrackerConfig c, long now) {
			active = t.active(now);
			noPrices = Prices.INSTANCE.unreachable();
			int name = 0, count = 0, rate = 0, coins = 0, wide = 0, tall = 0;
			for (MiningTracker.Resource r : rows(t, c)) {
				String goal = c.goals.has(r) ? goalLine(t, c.goals, r) : null;
				String counted = MiningTracker.format(t.total(r)), perHour = c.showPerHour ? rate(t, r) : "", worth = c.showCoins ? coins(t, r) : "";
				Row row = new Row(r, counted, d.width(counted, false), perHour, worth, d.width(worth, false), goal, c.goals.done(r), c.goals.fraction(r));
				rows.add(row);
				name = Math.max(name, d.width(r.label, false));
				count = Math.max(count, row.countW);
				rate = Math.max(rate, d.width(perHour, false));
				coins = Math.max(coins, row.coinsW);
				if (goal != null) wide = Math.max(wide, ICON + 3 + d.width(goal, false));
				tall += row.height();
			}
			countRight = PAD + ICON + 3 + name + 8 + count;
			wide = Math.max(wide, ICON + 3 + name + 8 + count + (rate > 0 ? 8 + rate : 0) + (coins > 0 ? 8 + coins : 0));
			total = coinLine(t, c, rows.isEmpty());
			totalW = total == null ? 0 : d.width(total[1], false);
			if (total != null) wide = Math.max(wide, ICON + 3 + d.width(total[0], false) + (totalW == 0 ? 0 : 10 + totalW));
			time = c.showTime ? time(t, now) : null;
			timeW = time == null ? 0 : d.width(time, false);
			int titleW = d.width(TITLE_TEXT, true) + (time == null ? 0 : 10 + timeW);
			if (rows.isEmpty()) wide = d.width(EMPTY, false);
			width = PAD * 2 + Math.max(wide, titleW);
			height = PAD * 2 + 10 + 3 + (rows.isEmpty() ? 10 : tall) + (total == null ? 0 : ROW + 5);
		}
	}

	public static Box box(Draw d, MiningTracker t, TrackerConfig c, long now) {
		return new Box(d, t, c, now);
	}

	/** Width and height of the box. */
	public static int[] size(Draw d, MiningTracker t, TrackerConfig c, long now) {
		Box box = box(d, t, c, now);
		return new int[] {box.width, box.height};
	}

	public static void draw(Draw d, MiningTracker t, TrackerConfig c, long now) {
		draw(d, box(d, t, c, now));
	}

	public static void draw(Draw d, Box box) {
		int w = box.width, h = box.height;
		d.fill(0, 0, w, h, 0x9A0E1014);
		d.fill(0, 0, w, 1, 0x40FFFFFF);
		d.fill(0, 0, 2, h, TITLE);

		d.text(TITLE_TEXT, PAD + 1, PAD, TITLE, true, true);
		if (box.time != null) d.text(box.time, w - PAD - box.timeW, PAD, box.active ? DIM : FAINT, false, true);
		int y = PAD + 13;
		if (box.rows.isEmpty()) {
			d.text(EMPTY, PAD + 1, y, FAINT, false, true);
			return;
		}

		int nameX = PAD + ICON + 3;
		for (Row row : box.rows) {
			d.item(row.item.icon, PAD, y - 2);
			d.text(row.item.label, nameX, y + 2, row.item.color, false, true);
			d.text(row.count, box.countRight - row.countW, y + 2, TEXT, false, true);
			if (!row.rate.isEmpty()) d.text(row.rate, box.countRight + 8, y + 2, DIM, false, true);
			// Lined up on the right, in gold like coins are everywhere in SkyBlock
			if (!row.coins.isEmpty()) d.text(row.coins, w - PAD - row.coinsW, y + 2, COINS, false, true);
			if (row.goal != null) {
				int barW = w - PAD - nameX, filled = (int) Math.round(barW * row.filled);
				d.fill(nameX, y + 13, nameX + barW, y + 15, BAR_BACK);
				if (filled > 0) d.fill(nameX, y + 13, nameX + filled, y + 15, row.done ? DONE : row.item.color);
				d.text(row.goal, nameX, y + 17, row.done ? DONE : DIM, false, true);
			}
			y += row.height();
		}

		if (box.total == null) return;
		d.fill(PAD + 1, y + 1, w - PAD, y + 2, 0x30FFFFFF);
		d.item("gold_nugget", PAD, y + 3);
		d.text(box.total[0], nameX, y + 7, box.noPrices ? FAINT : COINS, false, true);
		if (box.totalW > 0) d.text(box.total[1], w - PAD - box.totalW, y + 7, COINS, false, true);
	}
}
