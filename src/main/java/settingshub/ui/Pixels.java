package settingshub.ui;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

/** The small shapes and text helpers the menu is built from, all made of plain rectangles. */
final class Pixels {
	private Pixels() {}

	static final int BLACK = 0xFF000000;

	// ---- colours ---------------------------------------------------------------------------

	static int withAlpha(int color, int alpha) {
		return (alpha << 24) | (color & 0xFFFFFF);
	}

	static int lerp(int a, int b, float t) {
		int aa = a >>> 24, ar = (a >> 16) & 0xFF, ag = (a >> 8) & 0xFF, ab = a & 0xFF;
		int ba = b >>> 24, br = (b >> 16) & 0xFF, bg = (b >> 8) & 0xFF, bb = b & 0xFF;
		return (Math.round(aa + (ba - aa) * t) << 24) | (Math.round(ar + (br - ar) * t) << 16)
				| (Math.round(ag + (bg - ag) * t) << 8) | Math.round(ab + (bb - ab) * t);
	}

	// ---- boxes -----------------------------------------------------------------------------

	static void outline(Draw d, int x, int y, int w, int h, int color) {
		d.fill(x, y, x + w, y + 1, color);
		d.fill(x, y + h - 1, x + w, y + h, color);
		d.fill(x, y + 1, x + 1, y + h - 1, color);
		d.fill(x + w - 1, y + 1, x + w, y + h - 1, color);
	}

	/** Light along the top and left, dark along the bottom and right: the raised look of a button. */
	static void bevel(Draw d, int x, int y, int w, int h, int light, int dark) {
		d.fill(x, y, x + w, y + 1, light);
		d.fill(x, y + 1, x + 1, y + h, light);
		d.fill(x + 1, y + h - 1, x + w, y + h, dark);
		d.fill(x + w - 1, y + 1, x + w, y + h - 1, dark);
	}

	/** A raised block with a black edge. */
	static void block(Draw d, int x, int y, int w, int h, int color) {
		outline(d, x, y, w, h, BLACK);
		d.fill(x + 1, y + 1, x + w - 1, y + h - 1, color);
		bevel(d, x + 1, y + 1, w - 2, h - 2, 0x38FFFFFF, 0x70000000);
	}

	/** Fades sideways from {@code left} to {@code right} in blocky steps. */
	static void fadeRight(Draw d, int x0, int y0, int x1, int y1, int left, int right) {
		int steps = Math.min(20, Math.max(1, (x1 - x0) / 4));
		for (int i = 0; i < steps; i++) {
			int a = x0 + (x1 - x0) * i / steps, b = x0 + (x1 - x0) * (i + 1) / steps;
			d.fill(a, y0, b, y1, lerp(left, right, steps == 1 ? 0 : i / (float) (steps - 1)));
		}
	}

	static void scrollbar(Draw d, int x, int y, int h, double scroll, int total, int color) {
		d.fill(x, y, x + 3, y + h, 0x30000000);
		int thumbH = Math.min(h, Math.max(12, (int) ((long) h * h / Math.max(1, total))));
		int thumbY = y + (int) ((h - thumbH) * (scroll / Math.max(1, total - h)));
		d.fill(x, thumbY, x + 3, thumbY + thumbH, color);
	}

	// ---- controls ---------------------------------------------------------------------------

	static final int SWITCH_W = 28, SWITCH_H = 12;

	/** The red and green switch. {@code t} runs from 0 (off) to 1 (on). */
	static void toggle(Draw d, int x, int y, float t, boolean hover) {
		int track = lerp(0xFF3A2A30, 0xFF2F8F3A, t), low = lerp(0xFF241A1E, 0xFF1C5C25, t);
		if (t > 0.5f) d.fill(x - 1, y - 1, x + SWITCH_W + 1, y + SWITCH_H + 1, 0x402F8F3A);
		d.fill(x, y, x + SWITCH_W, y + SWITCH_H, BLACK);
		d.fill(x + 1, y + 1, x + SWITCH_W - 1, y + SWITCH_H - 1, track);
		d.fill(x + 1, y + 1, x + SWITCH_W - 1, y + 2, low);
		d.fill(x + 1, y + 2, x + 2, y + SWITCH_H - 1, low);
		int kx = x - 1 + Math.round(t * 20), ky = y - 1;
		int knob = lerp(0xFFD6505A, 0xFF6FE07A, t);
		if (hover) knob = lerp(knob, 0xFFFFFFFF, 0.25f);
		d.fill(kx, ky, kx + 10, ky + 14, BLACK);
		d.fill(kx + 1, ky + 1, kx + 9, ky + 13, knob);
		bevel(d, kx + 1, ky + 1, 8, 12, lerp(0xFFFF9AA0, 0xFFC5FFC9, t), lerp(0xFF8F2B35, 0xFF3A9E48, t));
	}

	// ---- small shapes -----------------------------------------------------------------------

	static void chevronRight(Draw d, int x, int cy, int color) {
		for (int i = 0; i < 3; i++) d.fill(x + i, cy - 3 + i, x + i + 1, cy + 4 - i, color);
	}

	static void chevronLeft(Draw d, int x, int cy, int color) {
		for (int i = 0; i < 3; i++) d.fill(x + 2 - i, cy - 3 + i, x + 3 - i, cy + 4 - i, color);
	}

	/** A five-point star, 7 x 7. */
	static void star(Draw d, int x, int y, int color) {
		d.fill(x + 3, y, x + 4, y + 2, color);
		d.fill(x, y + 2, x + 7, y + 3, color);
		d.fill(x + 1, y + 3, x + 6, y + 4, color);
		d.fill(x + 2, y + 4, x + 5, y + 5, color);
		d.fill(x + 1, y + 5, x + 3, y + 6, color);
		d.fill(x + 4, y + 5, x + 6, y + 6, color);
		d.fill(x + 1, y + 6, x + 2, y + 7, color);
		d.fill(x + 5, y + 6, x + 6, y + 7, color);
	}

	/** A tiny floating island, 10 x 8: the mark on cards that have one. */
	static void islandMark(Draw d, int x, int y, int color) {
		d.fill(x, y, x + 10, y + 3, color);
		d.fill(x + 1, y + 3, x + 9, y + 5, color);
		d.fill(x + 4, y + 5, x + 6, y + 8, color);
	}

	/** An X, 8 x 8. */
	static void cross(Draw d, int x, int y, int color) {
		for (int i = 0; i < 7; i++) {
			d.fill(x + i, y + i, x + i + 2, y + i + 1, color);
			d.fill(x + 6 - i, y + i, x + 8 - i, y + i + 1, color);
		}
	}

	// ---- text -------------------------------------------------------------------------------

	private static final int ANY = Integer.MAX_VALUE;

	private static List<String> remember(Draw d, String text, int max, int count, Supplier<List<String>> work) {
		Map<Draw.Fitted, List<String>> memory = d.memory();
		if (memory == null) return work.get();
		Draw.Fitted key = new Draw.Fitted(text, max, count);
		List<String> known = memory.get(key);
		if (known == null) memory.put(key, known = List.copyOf(work.get()));
		return known;
	}

	/** Cuts text to fit, adding "..." when it had to. */
	static String fit(Draw d, String text, int max) {
		if (text == null || max <= 0) return "";
		if (d.width(text, false) <= max) return text;
		return remember(d, text, max, 0, () -> List.of(cut(d, text, max))).get(0);
	}

	private static String cut(Draw d, String text, int max) {
		int lo = 0, hi = text.length();
		while (lo < hi) {
			int mid = (lo + hi + 1) / 2;
			if (d.width(text.substring(0, mid) + "...", false) <= max) lo = mid;
			else hi = mid - 1;
		}
		return text.substring(0, lo).stripTrailing() + "...";
	}

	/** The end of the text that fits, for text boxes that scroll as you type. */
	static String tail(Draw d, String text, int max) {
		int start = 0;
		while (start < text.length() && d.width(text.substring(start), false) > max) start++;
		return text.substring(start);
	}

	/** Every line of it. Not to be changed: the next frame may get the same list. */
	static List<String> wrap(Draw d, String text, int max) {
		return remember(d, text, max, ANY, () -> split(d, text, max, ANY));
	}

	/** Wrapped to at most {@code count} lines, the last one cut with "..." if there was more. */
	static List<String> lines(Draw d, String text, int max, int count) {
		return remember(d, text, max, count, () -> {
			// One more than asked, to know there is more. The rest of a long description is never measured
			List<String> all = split(d, text, max, count + 1);
			List<String> out = new ArrayList<>();
			for (int i = 0; i < all.size() && i < count; i++) {
				boolean cut = i == count - 1 && all.size() > count;
				out.add(fit(d, cut ? all.get(i) + " " + all.get(i + 1) + "..." : all.get(i), max));
			}
			return out;
		});
	}

	/** The first lines of it, {@code most} of them or a few more. */
	private static List<String> split(Draw d, String text, int max, int most) {
		List<String> lines = new ArrayList<>();
		for (String paragraph : text.split("\n")) {
			String line = "";
			for (String word : paragraph.split(" ")) {
				if (word.isEmpty()) continue;
				String next = line.isEmpty() ? word : line + " " + word;
				if (!line.isEmpty() && d.width(next, false) > max) {
					lines.add(line);
					if (lines.size() >= most) return lines;
					next = word;
				}
				line = next;
			}
			if (!line.isEmpty()) lines.add(line);
			if (lines.size() >= most) return lines;
		}
		return lines;
	}

	static String firstSentence(String text) {
		String flat = text.replace('\n', ' ').trim();
		int end = flat.indexOf(". ");
		return end > 20 ? flat.substring(0, end + 1) : flat;
	}
}
