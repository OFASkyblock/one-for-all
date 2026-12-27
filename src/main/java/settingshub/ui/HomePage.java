package settingshub.ui;

import static settingshub.ui.Pixels.*;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import settingshub.core.Feature;
import settingshub.core.Hub;
import settingshub.core.ModEntry;
import settingshub.core.News;
import settingshub.core.Setting;
import settingshub.core.Updates;
import settingshub.tracker.OwnSettings;

/**
 * The first page of the menu: what you have, what needs a look, the menu's own settings, and a
 * button for everything that isn't a mod's setting.
 */
final class HomePage {
	private static final int ROW = 20, HEAD = 14, SPACE = 8;

	private final HubView v;
	/** Counting what's on asks every mod, so not every frame. */
	private int on;
	private long countedAt;

	HomePage(HubView view) {
		v = view;
	}

	/** Draws it from (x, y) down and returns how tall it is. */
	int draw(Draw d, int x, int y, int w) {
		int top = y;
		Theme t = Theme.OWN;

		// ---- what you have ----
		if (System.currentTimeMillis() - countedAt > 1000) {
			countedAt = System.currentTimeMillis();
			on = 0;
			for (Feature f : v.lib().features) if (f.isOn()) on++;
		}
		int mods = 0;
		for (ModEntry mod : v.lib().mods) if (!mod.id.equals(Hub.MOD_ID)) mods++;
		String mc = v.host.minecraft();
		d.text(fit(d, "Version " + v.host.version() + (mc.isEmpty() ? "" : " for Minecraft " + mc), w), x, y, HubView.TEXT, false, false);
		d.text(fit(d, many(mods, "mod") + ", " + many(v.lib().features.size(), "feature") + ", " + number(on) + " switched on", w), x, y + 11, HubView.FAINT, false, false);
		y += 26;

		// ---- what needs a look ----
		String newer = Updates.newerThan(v.host.version());
		if (newer != null) {
			y = note(d, x, y, w, HubView.GOLD, "One For All " + newer + " is out", "You have " + v.host.version() + ".",
					new Act("Get it", () -> v.host.openLink(Hub.GITHUB_URL + "/releases/latest")), null);
		}
		for (News.Update u : News.updates()) {
			y = note(d, x, y, w, Theme.NEWS.mid(), u.mod().name + " was updated to " + u.to(), many(u.count(), "new setting") + (u.from().isEmpty() ? "" : " since " + u.from()),
					new Act("See them", () -> {
						v.select(HubView.Special.NEW);
						v.filter(u.mod());
					}), new Act("Got it", () -> News.dismiss(u.mod())));
		}
		int clashes = v.lib().conflicts(null).size();
		if (clashes > 0) {
			y = note(d, x, y, w, HubView.RED, many(clashes, "feature") + (clashes == 1 ? " is" : " are") + " on in two mods at once", "Pick which mod should run " + (clashes == 1 ? "it." : "each one."),
					new Act("See them", () -> v.select(HubView.Special.CONFLICTS)), null);
		}
		for (ModEntry mod : v.lib().mods) {
			if (mod.problem == null) continue;
			y = note(d, x, y, w, HubView.RED, "Something's wrong with " + mod.name, mod.problem, new Act("Mods", () -> v.show(HubView.Popup.MODS)), null);
		}

		// ---- buttons ----
		y += 3;
		y = heading(d, "Your setup", x, y, t);
		y = buttons(d, x, y, w, List.of(
				new Act("Share my setup", () -> v.show(HubView.Popup.SHARE), "Your settings as a code a friend can paste.", HubView.TEXT),
				new Act("Paste a setup", () -> v.show(HubView.Popup.PASTE), "Copy a friend's code first. You see what would change before anything does.", HubView.TEXT),
				new Act("Changes", () -> v.show(HubView.Popup.CHANGES), "Everything you changed since the game started, with undo.", HubView.TEXT),
				new Act("Backups", () -> v.show(HubView.Popup.BACKUPS), "Backups of your mods' settings.", HubView.TEXT)));

		// ---- the menu's own settings ----
		y = heading(d, "Menu settings", x, y, t);
		List<Setting> settings = new ArrayList<>();
		for (ModEntry mod : v.lib().mods) {
			if (!mod.id.equals(Hub.MOD_ID)) continue;
			for (Setting s : mod.settings) if (s.group.contains(OwnSettings.MENU)) settings.add(s);
		}
		HubView.panel(d, x, y, w, (settings.size() + 1) * ROW + 4);
		y += 2;
		keyRow(d, x, y, w, t);
		y += ROW;
		for (Setting s : settings) {
			row(d, x, y, w, s.name, HubView.TEXT, List.of(s.name, s.description));
			v.control(d, s, x + w - 8, y + ROW / 2, 110, t);
			y += ROW;
		}
		y += 2 + SPACE;

		// ---- its own features ----
		List<Feature> own = new ArrayList<>();
		for (Feature f : v.own()) if (!f.title.equals(OwnSettings.MENU)) own.add(f);
		if (!own.isEmpty()) {
			y = heading(d, "Added by One For All", x, y, t);
			int cols = w >= 330 ? 2 : 1, cardW = (w - (cols - 1) * HubView.GAP) / cols, cardH = v.compact ? 42 : 50;
			for (int i = 0; i < own.size(); i++) v.card(d, own.get(i), x + i % cols * (cardW + HubView.GAP), y + i / cols * (cardH + HubView.GAP), cardW, cardH);
			y += (own.size() + cols - 1) / cols * (cardH + HubView.GAP) + SPACE - HubView.GAP;
		}

		// ---- the rest ----
		y = heading(d, "One For All", x, y, t);
		y = buttons(d, x, y, w, List.of(
				new Act("Mods", () -> v.show(HubView.Popup.MODS), "Every mod in this menu, and whether it could be read.", HubView.TEXT),
				new Act("GitHub", () -> v.host.openLink(Hub.GITHUB_URL), "The code, every version, and what changed in each.", HubView.TEXT),
				new Act("Report a problem", () -> v.host.openLink(Hub.GITHUB_URL + "/issues"), "Opens the list of problems on GitHub, where you can add yours.", HubView.TEXT),
				new Act("Donate", () -> v.host.openLink(Hub.DONATE_URL), "Opens Ko-fi.", HubView.GOLD_BRIGHT)));
		for (String line : wrap(d, "Type anywhere to search. Right-click a card to move it to another category. Ctrl+Z undoes your last change.", w)) {
			d.text(line, x, y, HubView.FAINT, false, false);
			y += 10;
		}
		return y + 6 - top;
	}

	private record Act(String label, Runnable action, String tip, int color) {
		Act(String label, Runnable action) {
			this(label, action, null, HubView.TEXT);
		}
	}

	private static int heading(Draw d, String text, int x, int y, Theme t) {
		d.text(text, x, y, t.light(), false, true);
		return y + HEAD;
	}

	/** Buttons in as many columns as fit. */
	private int buttons(Draw d, int x, int y, int w, List<Act> acts) {
		int widest = 0;
		for (Act act : acts) widest = Math.max(widest, d.width(act.label, false) + 14);
		int cols = Math.max(1, Math.min(acts.size(), (w + 4) / (widest + 4)));
		// Three and one below it looks like a mistake
		if (acts.size() == 4 && cols == 3) cols = 2;
		for (int i = 0; i < acts.size(); i++) {
			Act act = acts.get(i);
			int left = i % cols * (w + 4) / cols, bw = (i % cols + 1) * (w + 4) / cols - 4 - left;
			v.button(d, x + left, y + i / cols * 22, bw, 18, act.label, HubView.BUTTON, act.color, act.action, List.of(act.label, act.tip));
		}
		return y + (acts.size() + cols - 1) / cols * 22 - 4 + SPACE;
	}

	/** A line that wants attention, with one or two buttons. */
	private int note(Draw d, int x, int y, int w, int color, String title, String text, Act first, Act second) {
		int h = 26;
		outline(d, x, y, w, h, BLACK);
		fadeRight(d, x + 1, y + 1, x + w - 1, y + h - 1, lerp(HubView.INSET, color, 0.22f), HubView.INSET);
		d.fill(x + 1, y + 1, x + 4, y + h - 1, color);
		int right = x + w - 6;
		if (second != null) right = v.button(d, right, y + 6, second.label, HubView.DIM, second.action, null) - 4;
		right = v.button(d, right, y + 6, first.label, 0xFFFFFFFF, first.action, null) - 6;
		v.hit(x + 4, y, right, y + h, c -> {}, List.of(title, text));
		d.text(fit(d, title, right - x - 10), x + 10, y + 4, 0xFFFFFFFF, false, false);
		d.text(fit(d, text, right - x - 10), x + 10, y + 14, HubView.DIM, false, false);
		return y + h + 5;
	}

	private void row(Draw d, int x, int y, int w, String name, int color, List<String> tip) {
		if (v.over(x + 1, y, x + w - 1, y + ROW)) d.fill(x + 1, y, x + w - 1, y + ROW, 0x12FFFFFF);
		v.hit(x + 1, y, x + w - 1, y + ROW, c -> {}, tip);
		d.text(fit(d, name, w - 70), x + 8, y + 6, color, false, false);
	}

	private void keyRow(Draw d, int x, int y, int w, Theme t) {
		String clash = v.host.keyClash();
		row(d, x, y, w, "Key that opens this menu", HubView.TEXT, List.of("Key that opens this menu",
				"Click the button, then press the key you want. Esc leaves it as it is. /ofa opens the menu too."));
		String label = v.pickingKey ? "Press a key..." : v.host.keyName();
		int bw = Math.min(110, d.width(label, false) + 14), bx = x + w - 8 - bw;
		v.button(d, bx, y + 3, bw, 14, label, v.pickingKey ? t.dark() : 0xFF33333F, v.pickingKey ? 0xFFFFFFFF : t.light(), () -> v.pickingKey = true, null);
		if (clash == null || v.pickingKey) return;
		int nx = x + 8 + d.width("Key that opens this menu", false) + 8;
		String text = fit(d, "also " + clash, bx - 6 - nx);
		if (bx - 6 - nx < 30) return;
		d.text(text, nx, y + 6, 0xFFFFB3A8, false, false);
		v.hit(nx, y, bx - 6, y + ROW, c -> {}, List.of("Another key bind uses this key too", clash + ". If the menu doesn't open, pick another key."));
	}

	static String number(int n) {
		return String.format(Locale.ROOT, "%,d", n);
	}

	static String many(int n, String what) {
		return number(n) + " " + what + (n == 1 ? "" : "s");
	}
}
