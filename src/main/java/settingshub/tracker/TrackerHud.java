package settingshub.tracker;

import java.util.ArrayList;
import java.util.List;
import settingshub.ui.Draw;

/**
 * The tracker's box on screen, drawn through {@link Draw} so it has no Minecraft in it.
 * Drawn at (0, 0); whoever calls it moves and scales it into place.
 */
public final class TrackerHud {
	private static final int PAD = 4, ROW = 12, ICON = 16;
	private static final int TITLE = 0xFFE8B04A, TEXT = 0xFFECEFF2, DIM = 0xFF9AA3AD, FAINT = 0xFF7A828C;

	private TrackerHud() {}

	private static List<MiningTracker.Resource> rows(MiningTracker t, TrackerConfig c) {
		List<MiningTracker.Resource> out = new ArrayList<>();
		for (MiningTracker.Resource r : t.mined()) if (!c.hidden.contains(r)) out.add(r);
		return out;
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

	/** Width and height of the box. */
	public static int[] size(Draw d, MiningTracker t, TrackerConfig c, long now) {
		List<MiningTracker.Resource> rows = rows(t, c);
		int nameW = 0, countW = 0, rateW = 0;
		for (MiningTracker.Resource r : rows) {
			nameW = Math.max(nameW, d.width(r.label, false));
			countW = Math.max(countW, d.width(MiningTracker.format(t.total(r)), false));
			if (c.showPerHour) rateW = Math.max(rateW, d.width(rate(t, r), false));
		}
		int rowW = ICON + 3 + nameW + 8 + countW + (rateW > 0 ? 8 + rateW : 0);
		int titleW = d.width(title(), true) + (c.showTime ? 10 + d.width(time(t, now), false) : 0);
		int emptyW = rows.isEmpty() ? d.width("Mine something to start", false) : 0;
		int w = PAD * 2 + Math.max(Math.max(rowW, titleW), emptyW);
		int h = PAD * 2 + 10 + 3 + Math.max(1, rows.size()) * (rows.isEmpty() ? 10 : ROW + 2);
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

		int nameW = 0, countW = 0;
		for (MiningTracker.Resource r : rows) {
			nameW = Math.max(nameW, d.width(r.label, false));
			countW = Math.max(countW, d.width(MiningTracker.format(t.total(r)), false));
		}
		int nameX = PAD + ICON + 3, countRight = nameX + nameW + 8 + countW;
		for (MiningTracker.Resource r : rows) {
			d.item(r.icon, PAD, y - 2);
			d.text(r.label, nameX, y + 2, r.color, false, true);
			String count = MiningTracker.format(t.total(r));
			d.text(count, countRight - d.width(count, false), y + 2, TEXT, false, true);
			if (c.showPerHour) {
				String rate = rate(t, r);
				if (!rate.isEmpty()) d.text(rate, countRight + 8, y + 2, DIM, false, true);
			}
			y += ROW + 2;
		}
	}
}
