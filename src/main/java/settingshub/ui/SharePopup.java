package settingshub.ui;

import static settingshub.ui.Pixels.*;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import settingshub.core.Feature;
import settingshub.core.Impl;
import settingshub.core.ModEntry;
import settingshub.core.Setting;
import settingshub.core.Share;
import settingshub.core.Topic;

/** The two windows for sending your setup to someone and for using theirs. */
final class SharePopup {
	/** Discord's limit for one message. Anything longer it turns into a text file. */
	private static final int MESSAGE = 2000;

	/** Something to make a code of. {@code only} is null for everything. */
	private static final class Scope {
		final String name;
		final int color;
		final Collection<Setting> only;
		Share.Code code;

		Scope(String name, int color, Collection<Setting> only) {
			this.name = name;
			this.color = color;
			this.only = only;
		}
	}

	private final HubView v;
	private List<Scope> scopes = List.of();
	private String said = "";
	private Share.Plan plan;
	private String problem;

	SharePopup(HubView view) {
		v = view;
	}

	// ---- sharing -------------------------------------------------------------------------------

	void openShare() {
		said = "";
		scopes = new ArrayList<>();
		scopes.add(new Scope("Everything", HubView.GOLD, null));
		List<Feature> favourites = v.lib().favourites(null);
		if (!favourites.isEmpty()) scopes.add(new Scope("Favourites", Theme.FAVOURITES.mid(), settings(favourites)));
		for (ModEntry mod : v.lib().mods) scopes.add(new Scope(mod.name, mod.color, mod.settings));
		for (Topic t : Theme.ORDER) {
			List<Feature> in = v.lib().in(t, null, null);
			if (!in.isEmpty()) scopes.add(new Scope(Theme.of(t).name() + " category", Theme.of(t).mid(), settings(in)));
		}
	}

	private static List<Setting> settings(List<Feature> features) {
		List<Setting> out = new ArrayList<>();
		for (Feature f : features) for (Impl impl : f.impls) out.addAll(impl.settings());
		return out;
	}

	void drawShare(Draw d) {
		int pw = Math.min(330, v.sw - 40), ph = Math.min(v.sh - 24, 290), px = (v.sw - pw) / 2, py = (v.sh - ph) / 2;
		v.popupFrame(d, px, py, pw, ph, HubView.GOLD);
		d.text("Share your setup", px + 10, py + 8, 0xFFFFFFFF, false, true);
		int y = py + 20;
		for (String line : wrap(d, "Copy a code and send it to a friend. They paste it on their Home page and see what would change first.", pw - 20)) {
			d.text(line, px + 10, y, HubView.DIM, false, false);
			y += 10;
		}
		String left = said.isEmpty() ? "Left out: text you typed (names, API keys), colours, keys, lists and positions." : said;
		List<String> note = lines(d, left, pw - 20, 2);
		int by = py + ph - 19, noteY = by - 4 - note.size() * 10;
		int top = y + 3, bottom = noteY - 4, rowH = 24;
		list(d, px, pw, top, bottom, scopes.size() * rowH + 4);
		int ry = top + 2 - (int) v.popupScroll;
		for (Scope scope : scopes) {
			if (ry + rowH >= top && ry <= bottom) {
				if (scope.code == null) scope.code = Share.make(v.lib().mods, scope.only);
				Share.Code code = scope.code;
				if (v.over(px + 9, ry, px + pw - 9, ry + rowH)) d.fill(px + 9, ry, px + pw - 9, ry + rowH, 0x12FFFFFF);
				d.fill(px + 14, ry + 5, px + 17, ry + rowH - 5, scope.color);
				int right = px + pw - 16;
				if (code.count() > 0) right = v.button(d, right, ry + 5, "Copy", HubView.GOLD_BRIGHT, () -> copy(scope), null) - 6;
				d.text(fit(d, scope.name, right - px - 22), px + 22, ry + 3, 0xFFFFFFFF, false, false);
				String info = code.count() == 0 ? "Nothing in it that can be shared"
						: HomePage.many(code.count(), "setting") + ", " + HomePage.many(code.text().length(), "character");
				d.text(fit(d, info, right - px - 22), px + 22, ry + 13, HubView.FAINT, false, false);
			}
			ry += rowH;
		}
		endList(d, px, pw, top);
		for (String line : note) {
			d.text(line, px + 10, noteY, said.isEmpty() ? HubView.FAINT : HubView.GOLD_BRIGHT, false, false);
			noteY += 10;
		}
		v.button(d, px + pw - 10, by, "Close", HubView.TEXT, v::closePopups, null);
	}

	private void copy(Scope scope) {
		// Made again, in case something changed while the window was open
		scope.code = Share.make(v.lib().mods, scope.only);
		v.host.copy(scope.code.text());
		said = "Copied: " + scope.name + "." + (scope.code.text().length() > MESSAGE
				? " It's too long for one Discord message, so Discord sends it as a file. That works too." : " Paste it anywhere.");
	}

	// ---- using one -----------------------------------------------------------------------------

	void openPaste() {
		plan = null;
		problem = null;
		try {
			plan = Share.read(v.host.clipboard(), v.lib().mods);
		} catch (Share.Broken e) {
			problem = e.getMessage();
		}
	}

	void drawPaste(Draw d) {
		int pw = Math.min(380, v.sw - 40), ph = problem != null || plan.changes().isEmpty() ? 100 : Math.min(v.sh - 24, 290);
		int px = (v.sw - pw) / 2, py = (v.sh - ph) / 2, by = py + ph - 19;
		v.popupFrame(d, px, py, pw, ph, HubView.GOLD);
		d.text("Paste a setup", px + 10, py + 8, 0xFFFFFFFF, false, true);
		int left = v.button(d, px + pw - 10, by, problem != null || plan.changes().isEmpty() ? "Close" : "Cancel", HubView.TEXT, v::closePopups, null);
		if (problem != null) {
			v.button(d, left - 4, by, "Try again", HubView.GOLD, this::openPaste, List.of("Reads what you've copied again."));
			int y = py + 24;
			for (String line : wrap(d, problem + "\nCopy the code your friend sent (Ctrl+C), then click Try again.", pw - 20)) {
				d.text(line, px + 10, y, HubView.DIM, false, false);
				y += 10;
			}
			return;
		}

		List<String> rest = rest();
		if (plan.changes().isEmpty()) {
			int y = py + 24;
			String text = plan.same() > 0 ? "Nothing to change: you already have it like this." : "Nothing in this code fits the mods you have.";
			for (String line : wrap(d, text + "\n" + String.join(" ", rest), pw - 20)) {
				d.text(line, px + 10, y, HubView.DIM, false, false);
				y += 10;
			}
			return;
		}

		int taking = 0;
		for (Share.Change c : plan.changes()) if (!c.skip) taking++;
		d.text(fit(d, "This is what would change. Click a setting to leave it as it is.", pw - 20), px + 10, py + 20, HubView.DIM, false, false);
		List<String> note = lines(d, String.join(" ", rest), pw - 20, 2);
		int noteY = by - 4 - note.size() * 10, top = py + 33, bottom = noteY - 4, rowH = 22;
		list(d, px, pw, top, bottom, plan.changes().size() * rowH + 4);
		int y = top + 2 - (int) v.popupScroll;
		for (Share.Change c : plan.changes()) {
			if (y + rowH >= top && y <= bottom) row(d, c, px, pw, y, rowH);
			y += rowH;
		}
		endList(d, px, pw, top);
		for (String line : note) {
			d.text(line, px + 10, noteY, HubView.FAINT, false, false);
			noteY += 10;
		}
		if (!rest.isEmpty()) v.hit(px + 10, by - 4 - note.size() * 10, px + pw - 10, by - 4, c -> {}, rest);
		if (taking > 0) left = v.button(d, left - 4, by, "Change " + HomePage.many(taking, "setting"), HubView.GOLD_BRIGHT, this::apply, List.of("Ctrl+Z puts all of them back."));
		boolean none = taking == 0;
		v.button(d, left - 4, by, none ? "Take all" : "Leave all out", HubView.DIM, () -> plan.changes().forEach(c -> c.skip = !none), null);
	}

	private void row(Draw d, Share.Change c, int px, int pw, int y, int h) {
		Setting s = c.setting;
		if (v.over(px + 9, y, px + pw - 9, y + h)) d.fill(px + 9, y, px + pw - 9, y + h, 0x12FFFFFF);
		d.fill(px + 14, y + 3, px + 16, y + h - 3, c.skip ? 0xFF3A3A48 : s.mod.color);
		int right = px + pw - 16, x = px + 21;
		String change = c.skip ? "left as it is" : fit(d, c.before, 70) + " -> " + fit(d, c.after, 90);
		int cw = d.width(change, false);
		d.text(change, right - cw, y + 7, c.skip ? HubView.FAINT : HubView.GOLD_BRIGHT, false, false);
		d.text(fit(d, HubView.settingLabel(s), right - cw - 8 - x), x, y + 3, c.skip ? HubView.FAINT : HubView.TEXT, false, false);
		String where = s.mod.name + (s.path.isEmpty() ? "" : ": " + s.path);
		d.text(fit(d, where, right - cw - 8 - x), x, y + 12, HubView.FAINT, false, false);
		List<String> tip = new ArrayList<>();
		tip.add(HubView.settingLabel(s));
		if (!s.description.isEmpty()) tip.add(s.description);
		tip.add(where);
		tip.add("Now " + c.before + ", would be " + c.after + ".");
		v.hit(px + 9, y, px + pw - 9, y + h, click -> c.skip = !c.skip, tip);
	}

	/** What else was in the code. */
	private List<String> rest() {
		List<String> out = new ArrayList<>();
		if (plan.same() > 0) out.add(HomePage.many(plan.same(), "other") + " you already have like that.");
		int missing = 0;
		for (int n : plan.missing().values()) missing += n;
		if (missing > 0) out.add(HomePage.many(missing, "setting") + " your version of " + String.join(", ", plan.missing().keySet()) + " doesn't have.");
		if (!plan.noMod().isEmpty()) {
			int n = 0;
			for (Map.Entry<String, Integer> e : plan.noMod().entrySet()) n += e.getValue();
			out.add(HomePage.many(n, "setting") + " for mods you don't have: " + String.join(", ", plan.noMod().keySet()) + ".");
		}
		return out;
	}

	private void apply() {
		Share.Result result = Share.apply(plan);
		v.closePopups();
		String text = "Changed " + HomePage.many(result.changed(), "setting") + ". Ctrl+Z puts them back.";
		if (!result.failed().isEmpty()) {
			text = "Changed " + result.changed() + ", but " + result.failed().size() + " wouldn't: " + HubView.settingLabel(result.failed().get(0))
					+ (result.failed().size() > 1 ? "..." : "");
		}
		v.say(text);
	}

	// ---- the scrolling part --------------------------------------------------------------------

	private void list(Draw d, int px, int pw, int top, int bottom, int content) {
		HubView.panel(d, px + 8, top, pw - 16, bottom - top);
		v.popupViewH = bottom - top;
		v.popupContentH = content;
		v.popupScroll = Math.max(0, Math.min(Math.max(0, content - v.popupViewH), v.popupScroll));
		v.clip(d, px + 9, top + 1, px + pw - 9, bottom - 1);
	}

	private void endList(Draw d, int px, int pw, int top) {
		v.endClip(d);
		if (v.popupContentH > v.popupViewH) scrollbar(d, px + pw - 12, top + 1, v.popupViewH - 2, v.popupScroll, v.popupContentH, HubView.GOLD);
	}
}
