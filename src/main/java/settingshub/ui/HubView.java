package settingshub.ui;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import settingshub.core.Backups;
import settingshub.core.Feature;
import settingshub.core.History;
import settingshub.core.Hub;
import settingshub.core.Impl;
import settingshub.core.Library;
import settingshub.core.ModEntry;
import settingshub.core.Prefs;
import settingshub.core.Setting;
import settingshub.core.Topic;
import settingshub.core.Topics;

/**
 * The whole hub screen, drawn through {@link Draw} so it has no Minecraft in it.
 *
 * Layout: a window with the title and search box on top, one tab per mod under it, the category
 * tree on the left (each category opens into its subcategories) and the features on the right.
 * Each feature is one card with one switch. Cards with more options open a page with them; a
 * feature several mods have asks which mod should run it when it's switched on.
 *
 * Drawing is immediate: every frame lays out and draws everything and records where each
 * clickable thing ended up, and clicks are matched against what was drawn last frame.
 */
public final class HubView {

	public interface Host {
		Library library();

		/** Opens the mod's own menu at this feature. */
		void openInMod(Impl impl);

		String version();

		/** Opens a web page, after the game's usual "open this link?" prompt. */
		default void openLink(String url) {}
	}

	// ---- colours ---------------------------------------------------------------------------
	static final int GOLD = 0xFFE8B04A, GOLD_BRIGHT = 0xFFFFD98A;
	static final int TEXT = 0xFFECEFF2, DIM = 0xFF9AA3AD, FAINT = 0xFF646C76, RED = 0xFFE0503A;
	static final int PANEL_TOP = 0xF41B1F26, PANEL_BOTTOM = 0xF40A0C10;
	static final int KOFI = 0xFFFF5E5B;
	static final int SWITCH_OFF = 0xFF3A414A, TRACK = 0xFF2A3038;

	// ---- sizes -----------------------------------------------------------------------------
	private static final int HEADER_H = 22, TABS_H = 18, FOOTER_H = 15, SIDE_W = 132, GAP = 5;
	private static final int CARD_H = 30, CONTROL_W = 92;

	private final Host host;

	// ---- state -----------------------------------------------------------------------------
	private ModEntry modFilter;
	private Topic topic;
	private Topic.Sub sub;
	private final Set<Topic> expanded = new HashSet<>();
	private final Set<Topic.Sub> collapsed = new HashSet<>();
	private Feature opened;
	private Impl openedImpl;
	private Feature choosing;
	private enum Special { FAVOURITES, CONFLICTS }
	private Special special;
	private Feature menuFor;
	private int menuX, menuY;
	private Feature moving;
	private Topic moveTopic;
	private double moveScroll, moveSubScroll;
	private int moveSplitX, moveViewH;
	private boolean showChanges, showBackups, confirmUndoAll;
	private String confirmRestore;
	private double popupScroll;
	private int popupContentH, popupViewH;
	private List<Backups.Backup> backupList;
	private List<String> coveredCache = List.of();
	private String pendingCache;
	private String notice;
	private long noticeUntil;
	private final TextField search = new TextField(48);
	private boolean searchFocused;
	private Setting editing;
	private final TextField editField = new TextField(256);
	private Setting dragging;
	private int dragX0, dragW;
	private double scroll, sideScroll;
	private boolean revealTopic, sideScrolls;
	private int contentHeight, sideHeight;
	private final Map<String, Float> anim = new HashMap<>();

	// ---- per-frame layout --------------------------------------------------------------------
	private int wx, wy, ww, wh;
	private int sideX, sideY, sideH, contX, contY, contW, contH, listY, listH;
	private final List<Hit> hits = new ArrayList<>();
	private final List<Hit> lastHits = new ArrayList<>();
	private int clipX0 = Integer.MIN_VALUE, clipY0 = Integer.MIN_VALUE, clipX1 = Integer.MAX_VALUE, clipY1 = Integer.MAX_VALUE;
	private int layer;
	private List<String> tooltip;

	public HubView(Host host) {
		this.host = host;
	}

	// ==========================================================================================
	// State helpers
	// ==========================================================================================

	private Library lib() {
		return host.library();
	}

	/** Shows a topic (and optionally one of its subcategories), as clicking it in the sidebar does. */
	public void select(Topic topic, Topic.Sub sub) {
		if (this.topic != topic) {
			expanded.clear();
			revealTopic = true;
		}
		this.topic = topic;
		this.sub = sub;
		special = null;
		expanded.add(topic);
		opened = null;
		scroll = 0;
		search.clear();
	}

	public void filter(ModEntry mod) {
		modFilter = mod;
		scroll = 0;
	}

	public void open(Feature feature) {
		opened = feature;
		openedImpl = feature.main();
		scroll = 0;
	}

	public void choose(Feature feature) {
		choosing = feature;
	}

	public void setSearch(String text) {
		search.set(text);
		scroll = 0;
	}

	/**
	 * Call after the library was rebuilt (coming back from a mod's own menu): finds the same mod
	 * filter and open feature again in the new one, so the view stays where it was.
	 */
	public void libraryChanged() {
		choosing = null;
		menuFor = null;
		moving = null;
		editing = null;
		dragging = null;
		if (modFilter != null) {
			String id = modFilter.id;
			modFilter = null;
			for (ModEntry mod : lib().mods) if (mod.id.equals(id)) modFilter = mod;
		}
		if (opened != null) {
			String title = opened.title;
			String implMod = openedImpl == null ? null : openedImpl.mod.id;
			opened = null;
			openedImpl = null;
			for (Feature f : lib().features) {
				if (!f.title.equals(title)) continue;
				opened = f;
				openedImpl = f.main();
				for (Impl impl : f.impls) if (impl.mod.id.equals(implMod)) openedImpl = impl;
				break;
			}
		}
	}

	private boolean popupOpen() {
		return choosing != null || menuFor != null || moving != null || showChanges || showBackups;
	}

	private void closePopups() {
		choosing = null;
		menuFor = null;
		moving = null;
		showChanges = false;
		showBackups = false;
		confirmRestore = null;
		confirmUndoAll = false;
	}

	/** A short message in the footer for a few seconds. */
	private void say(String text) {
		notice = text;
		noticeUntil = System.currentTimeMillis() + 5000;
	}

	private void showSpecial(Special which) {
		closePopups();
		special = which;
		opened = null;
		scroll = 0;
		search.clear();
		searchFocused = false;
	}

	private boolean searching() {
		return !search.text().isBlank();
	}

	private void ensureTopic() {
		if (topic != null && lib().count(topic, null, modFilter) > 0) return;
		for (Topic t : Topics.ALL) {
			if (lib().count(t, null, modFilter) > 0) {
				topic = t;
				sub = null;
				expanded.add(t);
				return;
			}
		}
		topic = Topics.ALL.get(0);
	}

	// ==========================================================================================
	// Rendering
	// ==========================================================================================

	public void render(Draw d, int width, int height, int mx, int my) {
		hits.clear();
		tooltip = null;
		layer = 0;
		lastMx = mx;
		lastMy = my;
		ensureTopic();
		if (opened != null && !lib().features.contains(opened)) opened = null;

		ww = Math.min(width - 16, 720);
		wh = Math.min(height - 16, 440);
		wx = (width - ww) / 2;
		wy = (height - wh) / 2;

		d.fill(0, 0, width, height, 0x88000000);
		d.fill(wx - 1, wy - 1, wx + ww + 1, wy + wh + 1, 0xFF000000);
		d.gradient(wx, wy, wx + ww, wy + wh, PANEL_TOP, PANEL_BOTTOM);
		outline(d, wx, wy, ww, wh, 0x18FFFFFF);

		// Under a popup nothing behind it lights up
		int realMx = mx, realMy = my;
		boolean popup = popupOpen();
		if (popup) {
			mx = -10000;
			my = -10000;
		}

		drawHeader(d, mx, my);
		drawTabs(d, mx, my);

		int bodyY = wy + HEADER_H + TABS_H + GAP;
		int bodyB = wy + wh - FOOTER_H;
		sideX = wx + GAP;
		sideY = bodyY;
		sideH = bodyB - bodyY;
		contX = sideX + SIDE_W + GAP;
		contY = bodyY;
		contW = wx + ww - GAP - contX;
		contH = sideH;

		drawSidebar(d, mx, my);
		drawContent(d, mx, my);
		drawFooter(d);

		if (popup) {
			layer = 1;
			mx = realMx;
			my = realMy;
			if (choosing != null) drawChooser(d, mx, my);
			else if (moving != null) drawMove(d, mx, my);
			else if (showChanges) drawChanges(d, mx, my);
			else if (showBackups) drawBackups(d, mx, my);
			else if (menuFor != null) drawMenu(d, mx, my);
		}
		if (tooltip != null) d.tooltip(tooltip, realMx, realMy);

		lastHits.clear();
		lastHits.addAll(hits);
	}

	private void drawHeader(Draw d, int mx, int my) {
		int ty = wy + 7;
		d.text("One For All", wx + 10, ty, TEXT, true, true);
		int x = wx + 10 + d.width("One For All", true) + 8;
		Library lib = lib();
		int modCount = 0;
		for (ModEntry mod : lib.mods) if (!mod.settings.isEmpty()) modCount++;

		// Search box with a magnifier
		int sw = Math.min(150, ww / 4), sh = 14;
		int sx = wx + ww - GAP - sw - 2, sy = wy + 4;

		// Buttons left of the search box, right to left
		int bx = button(d, sx - 5, sy, "Backups", DIM, mx, my, () -> {
			closePopups();
			showBackups = true;
			popupScroll = 0;
			refreshBackups();
		}, List.of("Back up or restore your Skyblock mods' config files."));
		int changes = History.size();
		bx = button(d, bx - 3, sy, changes == 0 ? "Undo" : "Undo (" + changes + ")", changes == 0 ? FAINT : GOLD, mx, my, () -> {
			closePopups();
			showChanges = true;
			popupScroll = 0;
		}, List.of("What you changed this session, and undo for each.", "Ctrl+Z undoes the last change."));
		int conflicts = lib.conflicts(modFilter).size();
		if (conflicts > 0) {
			bx = button(d, bx - 3, sy, conflicts + (conflicts == 1 ? " conflict" : " conflicts"), RED, mx, my, () -> showSpecial(Special.CONFLICTS),
					List.of("Features switched on in more than one mod at once,", "so they run twice. Click to see them."));
		}
		// A quiet donate link: faint like the text next to it, pink only under the mouse
		String kofi = "Donate";
		int kw = 7 + 3 + d.width(kofi, false);
		int kx = bx - 8 - kw;
		// On a narrow window it steps aside rather than crowd the title
		if (kx >= x + 4) {
			boolean kofiHover = !popupOpen() && within(mx, my, kx - 2, sy, kx + kw + 2, sy + 14);
			heart(d, kx, ty + 1, kofiHover ? KOFI : FAINT);
			d.text(kofi, kx + 10, ty, kofiHover ? TEXT : FAINT, false, false);
			hit(kx - 2, sy, kx + kw + 2, sy + 14, c -> host.openLink(Hub.DONATE_URL),
					List.of("Support One For All on Ko-fi.", "Completely optional, it doesn't unlock anything."));
		} else {
			kx = bx;
		}
		d.text(fit(d, String.format("%,d features from %d mods", lib.features.size(), modCount), kx - 8 - x), x, ty, FAINT, false, false);
		boolean hover = within(mx, my, sx, sy, sx + sw, sy + sh);
		d.fill(sx, sy, sx + sw, sy + sh, 0x50000000);
		outline(d, sx, sy, sw, sh, searchFocused ? withAlpha(GOLD, 0xC0) : hover ? 0x50FFFFFF : 0x28FFFFFF);
		magnifier(d, sx + 4, sy + 3, searchFocused ? GOLD : DIM);
		String shown = search.text();
		int textX = sx + 16;
		if (shown.isEmpty() && !searchFocused) {
			d.text("Search every mod...", textX, sy + 3, FAINT, false, false);
		} else {
			String visible = tail(d, shown, sw - 22);
			d.text(visible, textX, sy + 3, TEXT, false, false);
			if (searchFocused && caretOn()) d.fill(textX + d.width(visible, false) + 1, sy + 2, textX + d.width(visible, false) + 2, sy + 12, TEXT);
		}
		hit(sx, sy, sx + sw, sy + sh, c -> {
			searchFocused = true;
			commitEdit();
		}, null);
	}

	private void drawTabs(Draw d, int mx, int my) {
		int ty = wy + HEADER_H;
		Library lib = lib();
		List<ModEntry> mods = new ArrayList<>();
		for (ModEntry mod : lib.mods) if (!mod.settings.isEmpty() || mod.problem != null) mods.add(mod);

		// Room for every tab: names shrink before tabs get dropped off the end
		int avail = ww - 2 * GAP;
		int pad = 14;
		int total = d.width("All mods", false) + pad;
		for (ModEntry mod : mods) total += d.width(mod.name, false) + pad + 7;
		int maxName = Integer.MAX_VALUE;
		if (total > avail && !mods.isEmpty()) {
			maxName = Math.max(24, (avail - d.width("All mods", false) - pad) / mods.size() - pad - 7);
		}

		int x = wx + GAP;
		x = tab(d, x, ty, "All mods", 0, null, modFilter == null, mx, my, maxName);
		for (ModEntry mod : mods) {
			x = tab(d, x, ty, mod.name, mod.color, mod, modFilter == mod, mx, my, maxName);
		}
		d.fill(wx + 1, ty + TABS_H, wx + ww - 1, ty + TABS_H + 1, 0x30FFFFFF);
	}

	private int tab(Draw d, int x, int y, String name, int dot, ModEntry mod, boolean active, int mx, int my, int maxName) {
		String label = fit(d, name, maxName);
		int w = d.width(label, false) + 14 + (mod != null ? 7 : 0);
		if (x + w > wx + ww - GAP) return x;
		boolean hover = within(mx, my, x, y, x + w, y + TABS_H);
		if (hover && !active) d.fill(x, y + 1, x + w, y + TABS_H, 0x14FFFFFF);
		int tx = x + 7;
		if (mod != null) {
			d.fill(tx, y + 7, tx + 4, y + 11, mod.problem != null ? RED : dot);
			tx += 7;
		}
		int color = active ? GOLD_BRIGHT : hover ? 0xFFC8CED4 : DIM;
		d.text(label, tx, y + 5, color, false, active);
		if (active) d.fill(x + 3, y + TABS_H - 2, x + w - 3, y + TABS_H, GOLD);
		List<String> tip = null;
		if (mod != null) {
			tip = new ArrayList<>();
			tip.add(mod.name + ": " + lib().count(mod) + " features");
			if (!mod.source.isEmpty()) tip.add("Read through " + mod.source);
			if (mod.problem != null) tip.add("Problem: " + mod.problem);
		}
		hit(x, y, x + w, y + TABS_H, c -> {
			filter(mod);
			opened = null;
		}, tip);
		return x + w;
	}

	// ---- sidebar ------------------------------------------------------------------------------

	private void drawSidebar(Draw d, int mx, int my) {
		panel(d, sideX, sideY, SIDE_W, sideH);
		d.text("Categories", sideX + (SIDE_W - d.width("Categories", false)) / 2, sideY + 6, GOLD, false, true);
		int top = sideY + 18;
		d.fill(sideX + 6, top - 1, sideX + SIDE_W - 6, top, 0x24FFFFFF);
		int bottom = sideY + sideH - 3;
		int viewH = bottom - top;
		int favCount = lib().favourites(modFilter).size();
		int conflictCount = lib().conflicts(modFilter).size();
		int specialH = 18 + (conflictCount > 0 ? 18 : 0) + 5;
		if (revealTopic) {
			revealTopic = false;
			int offset = specialH;
			for (Topic t : Topics.ALL) {
				if (t == topic) break;
				if (lib().count(t, null, modFilter) == 0) continue;
				offset += 18;
				if (expanded.contains(t)) {
					for (Topic.Sub s : t.allSubs()) if (lib().count(t, s, modFilter) > 0) offset += 12;
					offset += 2;
				}
			}
			if (offset < sideScroll || offset + 18 > sideScroll + viewH) sideScroll = Math.max(0, offset - 20);
		}
		sideScroll = clamp(sideScroll, 0, Math.max(0, sideHeight - viewH));

		clip(d, sideX + 1, top, sideX + SIDE_W - 1, bottom);
		int y = top + 2 - (int) sideScroll;
		boolean viewingTopic = !searching() && special == null;
		y = sideSpecial(d, "Favourites", "nether_star", GOLD, favCount, Special.FAVOURITES, y, mx, my,
				List.of("Favourites", "Features you starred. Click the star on a card, or right-click it."));
		if (conflictCount > 0) {
			y = sideSpecial(d, "Conflicts", "barrier", RED, conflictCount, Special.CONFLICTS, y, mx, my,
					List.of("Conflicts", "On in more than one mod at once."));
		}
		d.fill(sideX + 8, y + 2, sideX + SIDE_W - 8, y + 3, 0x20FFFFFF);
		y += 5;
		for (Topic t : Topics.ALL) {
			int count = lib().count(t, null, modFilter);
			if (count == 0) continue;
			boolean open = expanded.contains(t);
			boolean selected = viewingTopic && t == topic && sub == null;
			y = sideMain(d, t, count, open, selected, y, mx, my);
			if (!open) continue;
			int subStart = y;
			for (Topic.Sub s : t.allSubs()) {
				int sc = lib().count(t, s, modFilter);
				if (sc == 0) continue;
				y = sideSub(d, s, sc, viewingTopic && sub == s, y, mx, my);
			}
			// The guide line down the left of the subcategories
			if (y > subStart) d.fill(sideX + 13, subStart, sideX + 14, y - 2, withAlpha(t.color, 0x50));
			y += 2;
		}
		endClip(d);
		sideHeight = y + (int) sideScroll - top;
		sideScrolls = sideHeight > viewH;
		if (sideScrolls) scrollbar(d, sideX + SIDE_W - 4, top, viewH, sideScroll, sideHeight, GOLD);
	}

	private int sideMain(Draw d, Topic t, int count, boolean open, boolean selected, int y, int mx, int my) {
		int x = sideX + 2, w = SIDE_W - (sideScrolls ? 9 : 4), h = 18;
		boolean hover = within(mx, my, x, y, x + w, y + h) && insideClip(mx, my);
		if (selected) {
			d.fill(x, y, x + w, y + h, withAlpha(t.color, 0x30));
			d.fill(x, y, x + 2, y + h, t.color);
		} else if (hover) {
			d.fill(x, y, x + w, y + h, 0x16FFFFFF);
		}
		if (open) chevronDown(d, x + 6, y + 9, selected || hover ? TEXT : DIM);
		else chevronRight(d, x + 6, y + 9, selected || hover ? TEXT : DIM);
		d.item(t.icon, x + 11, y + 1);
		int nameX = x + 30;
		String countText = Integer.toString(count);
		int cw = d.width(countText, false);
		d.text(fit(d, t.name, w - 30 - cw - 6), nameX, y + 5, selected ? 0xFFFFFFFF : hover ? TEXT : 0xFFC9CED6, false, selected);
		d.text(countText, x + w - 3 - cw, y + 5, selected ? withAlpha(lerp(t.color, 0xFFFFFFFF, 0.4f), 0xFF) : FAINT, false, false);
		Topic topicRef = t;
		hit(x, y, x + w, y + h, c -> {
			if (c.x < x + 11) {
				if (!expanded.remove(topicRef)) expanded.add(topicRef);
			} else if (topic == topicRef && sub == null && !searching() && opened == null && special == null) {
				if (!expanded.remove(topicRef)) expanded.add(topicRef);
			} else {
				select(topicRef, null);
			}
		}, List.of(t.name, t.description));
		return y + h;
	}

	private int sideSpecial(Draw d, String name, String icon, int color, int count, Special which, int y, int mx, int my, List<String> tip) {
		int x = sideX + 2, w = SIDE_W - (sideScrolls ? 9 : 4), h = 18;
		boolean selected = special == which && !searching() && opened == null;
		boolean hover = within(mx, my, x, y, x + w, y + h) && insideClip(mx, my);
		if (selected) {
			d.fill(x, y, x + w, y + h, withAlpha(color, 0x30));
			d.fill(x, y, x + 2, y + h, color);
		} else if (hover) {
			d.fill(x, y, x + w, y + h, 0x16FFFFFF);
		}
		d.item(icon, x + 11, y + 1);
		String countText = Integer.toString(count);
		int cw = d.width(countText, false);
		int nameColor = which == Special.CONFLICTS ? lerp(color, 0xFFFFFFFF, selected || hover ? 0.4f : 0.15f) : selected ? 0xFFFFFFFF : hover ? TEXT : 0xFFC9CED6;
		d.text(fit(d, name, w - 30 - cw - 6), x + 30, y + 5, nameColor, false, selected);
		d.text(countText, x + w - 3 - cw, y + 5, selected ? lerp(color, 0xFFFFFFFF, 0.4f) : FAINT, false, false);
		hit(x, y, x + w, y + h, c -> showSpecial(which), tip);
		return y + h;
	}

	private int sideSub(Draw d, Topic.Sub s, int count, boolean selected, int y, int mx, int my) {
		int x = sideX + 2, w = SIDE_W - (sideScrolls ? 9 : 4), h = 12;
		boolean hover = within(mx, my, x + 16, y, x + w, y + h) && insideClip(mx, my);
		if (selected) d.fill(x + 16, y, x + w, y + h, withAlpha(s.topic.color, 0x28));
		else if (hover) d.fill(x + 16, y, x + w, y + h, 0x12FFFFFF);
		String countText = Integer.toString(count);
		int cw = d.width(countText, false);
		int color = selected ? lerp(s.topic.color, 0xFFFFFFFF, 0.35f) : hover ? TEXT : DIM;
		d.text(fit(d, s.name, w - 22 - cw - 6), x + 20, y + 2, color, false, false);
		d.text(countText, x + w - 3 - cw, y + 2, FAINT, false, false);
		hit(x + 16, y, x + w, y + h, c -> select(s.topic, s), null);
		return y + h;
	}

	// ---- content ------------------------------------------------------------------------------

	private void drawContent(Draw d, int mx, int my) {
		panel(d, contX, contY, contW, contH);
		int headerH = drawContentHeader(d, mx, my);
		listY = contY + headerH;
		listH = contY + contH - 3 - listY;
		scroll = clamp(scroll, 0, Math.max(0, contentHeight - listH));

		int x = contX + 6, w = contW - 14;
		clip(d, contX + 1, listY, contX + contW - 1, listY + listH);
		int y = listY + 3 - (int) scroll;
		if (opened != null) y = drawDetail(d, x, y, w, mx, my);
		else if (searching()) y = drawSearch(d, x, y, w, mx, my);
		else if (special != null) y = drawSpecial(d, x, y, w, mx, my);
		else y = drawTopic(d, x, y, w, mx, my);
		endClip(d);
		contentHeight = y + (int) scroll - listY + 3;
		if (contentHeight > listH) scrollbar(d, contX + contW - 5, listY, listH, scroll, contentHeight, GOLD);
	}

	private int drawContentHeader(Draw d, int mx, int my) {
		int x = contX + 8, y = contY + 6;
		if (opened != null) {
			int bw = d.width("Back", false) + 16;
			boolean hover = within(mx, my, x, y, x + bw, y + 14);
			d.fill(x, y, x + bw, y + 14, hover ? 0x30FFFFFF : 0x18FFFFFF);
			outline(d, x, y, bw, 14, hover ? 0x60FFFFFF : 0x30FFFFFF);
			chevronLeft(d, x + 5, y + 7, hover ? TEXT : DIM);
			d.text("Back", x + 10, y + 3, hover ? TEXT : DIM, false, false);
			hit(x, y, x + bw, y + 14, c -> back(), null);
			Topics.Place place = opened.place;
			String crumb = place.topic().name + " > " + place.sub().name + " > ";
			int cx = x + bw + 8;
			d.text(fit(d, crumb, contW - bw - 40), cx, y + 3, FAINT, false, false);
			int tx = cx + d.width(crumb, false);
			d.text(fit(d, opened.title, contX + contW - 10 - tx), tx, y + 3, TEXT, false, true);
			d.fill(contX + 6, contY + 25, contX + contW - 6, contY + 26, 0x24FFFFFF);
			return 27;
		}
		if (searching()) {
			List<Feature> found = lib().search(search.text(), modFilter);
			magnifier(d, x, y + 3, GOLD);
			d.text("Results for \"" + fit(d, search.text(), contW / 2) + "\"", x + 14, y + 2, TEXT, true, true);
			String count = found.size() + (found.size() == 1 ? " feature" : " features");
			d.text(count, contX + contW - 10 - d.width(count, false), y + 2, FAINT, false, false);
			d.text("Esc clears the search", x + 14, y + 13, FAINT, false, false);
			d.fill(contX + 6, contY + 29, contX + contW - 6, contY + 30, 0x24FFFFFF);
			return 31;
		}
		if (special != null) {
			boolean fav = special == Special.FAVOURITES;
			int color = fav ? GOLD : RED;
			int n = (fav ? lib().favourites(modFilter) : lib().conflicts(modFilter)).size();
			d.item(fav ? "nether_star" : "barrier", x, y + 1);
			d.text(fav ? "Favourites" : "Conflicts", x + 21, y + 1, TEXT, true, true);
			String desc = fav ? "The features you starred, from every category."
					: "Switched on in more than one mod at once, so they run twice. Click a switch to keep one.";
			d.text(fit(d, desc, contW - 40), x + 21, y + 12, DIM, false, false);
			String count = n + (n == 1 ? " feature" : " features");
			d.text(count, contX + contW - 10 - d.width(count, false), y + 1, FAINT, false, false);
			d.fill(contX + 6, contY + 28, contX + contW - 6, contY + 29, withAlpha(color, 0x50));
			return 30;
		}
		d.item(topic.icon, x, y + 1);
		String title = sub == null ? topic.name : topic.name + " > " + sub.name;
		d.text(fit(d, title, contW - 90), x + 21, y + 1, TEXT, true, true);
		d.text(fit(d, topic.description, contW - 40), x + 21, y + 12, DIM, false, false);
		int n = lib().count(topic, sub, modFilter);
		String count = n + (n == 1 ? " feature" : " features");
		d.text(count, contX + contW - 10 - d.width(count, false), y + 1, FAINT, false, false);
		d.fill(contX + 6, contY + 28, contX + contW - 6, contY + 29, withAlpha(topic.color, 0x50));
		return 30;
	}

	private int drawTopic(Draw d, int x, int y, int w, int mx, int my) {
		if (sub != null) {
			for (Feature feature : lib().in(topic, sub, modFilter)) y = card(d, feature, x, y, w, mx, my, true) + 3;
			return y;
		}
		for (Topic.Sub s : topic.allSubs()) {
			List<Feature> features = lib().in(topic, s, modFilter);
			if (features.isEmpty()) continue;
			boolean shut = collapsed.contains(s);
			y = section(d, s.name, features.size(), topic.color, x, y, w, mx, my, shut, () -> {
				if (!collapsed.remove(s)) collapsed.add(s);
			});
			if (shut) continue;
			for (Feature feature : features) y = card(d, feature, x, y, w, mx, my, true) + 3;
			y += 2;
		}
		return y;
	}

	private int drawSearch(Draw d, int x, int y, int w, int mx, int my) {
		List<Feature> found = lib().search(search.text(), modFilter);
		if (found.isEmpty()) {
			d.text("Nothing matches. Try fewer words, or a mod's own name for it.", x + 4, y + 4, DIM, false, false);
			return y + 16;
		}
		return grouped(d, found, x, y, w, mx, my);
	}

	private int drawSpecial(Draw d, int x, int y, int w, int mx, int my) {
		boolean fav = special == Special.FAVOURITES;
		List<Feature> list = fav ? lib().favourites(modFilter) : lib().conflicts(modFilter);
		if (list.isEmpty()) {
			String text = fav ? "No favourites yet. Click the star on any feature, or right-click it and pick Add to favourites."
					: "No conflicts. Nothing is switched on in two mods at once.";
			for (String line : wrap(d, text, w - 10)) {
				d.text(line, x + 4, y + 4, DIM, false, false);
				y += 10;
			}
			return y + 8;
		}
		return grouped(d, list, x, y, w, mx, my);
	}

	/** Features under a heading per topic, in sidebar order. */
	private int grouped(Draw d, List<Feature> found, int x, int y, int w, int mx, int my) {
		int shown = 0;
		for (Topic t : Topics.ALL) {
			List<Feature> inTopic = new ArrayList<>();
			for (Feature feature : found) if (feature.place.topic() == t) inTopic.add(feature);
			if (inTopic.isEmpty()) continue;
			y = section(d, t.name, inTopic.size(), t.color, x, y, w, mx, my, false, null);
			for (Feature feature : inTopic) {
				if (shown++ > 150) break;
				y = card(d, feature, x, y, w, mx, my, true) + 3;
			}
			y += 2;
		}
		return y;
	}

	/** A heading: arrow, name in the topic's colour, count, and a rule to the edge. */
	private int section(Draw d, String name, int count, int color, int x, int y, int w, int mx, int my, boolean shut, Runnable toggle) {
		int h = 16;
		boolean hover = toggle != null && within(mx, my, x, y, x + w, y + h) && insideClip(mx, my);
		int col = hover ? 0xFFFFFFFF : lerp(color, 0xFFFFFFFF, 0.3f);
		int tx = x + 2;
		if (toggle != null) {
			if (shut) chevronRight(d, x + 3, y + 8, col);
			else chevronDown(d, x + 3, y + 8, col);
			tx = x + 11;
		}
		d.text(name, tx, y + 4, col, false, true);
		int after = tx + d.width(name, false) + 5;
		String c = Integer.toString(count);
		d.text(c, after, y + 4, FAINT, false, false);
		int rx = after + d.width(c, false) + 6;
		if (rx < x + w) d.fill(rx, y + 8, x + w, y + 9, withAlpha(color, 0x40));
		if (toggle != null) hit(x, y, x + w, y + h, cl -> toggle.run(), null);
		return y + h + 1;
	}

	/**
	 * One feature as a card: colour bar, icon, name, a line under it, and on the right which mod it
	 * comes from, its switch (or its one control) and an arrow when it has more inside.
	 */
	private int card(Draw d, Feature feature, int x, int y, int w, int mx, int my, boolean opens) {
		int h = CARD_H;
		if (y > clipY1 || y + h < clipY0) {
			return y + h;
		}
		boolean hover = within(mx, my, x, y, x + w, y + h) && insideClip(mx, my) && layer == 0 && !popupOpen();
		boolean clash = feature.conflicting();
		boolean fav = Prefs.isFavourite(feature);
		boolean on = feature.isOn();
		boolean hasToggle = feature.hasToggle();
		boolean off = hasToggle && !on;
		Impl main = feature.main();
		int accent = main.mod.color;

		d.fill(x, y, x + w, y + h, hover && opens ? 0x22FFFFFF : 0x12FFFFFF);
		outline(d, x, y, w, h, clash ? withAlpha(RED, hover ? 0xFF : 0xB0) : hover && opens ? 0x40FFFFFF : 0x1CFFFFFF);
		// The bar: the running mod's colour, or a stripe per mod when several have it and none runs it
		if (feature.merged() && !on) {
			int n = feature.impls.size();
			for (int i = 0; i < n; i++) {
				int y0 = y + h * i / n, y1 = y + h * (i + 1) / n;
				d.fill(x, y0, x + 3, y1, withAlpha(feature.impls.get(i).mod.color, 0x90));
			}
		} else {
			d.fill(x, y, x + 3, y + h, off ? withAlpha(accent, 0x70) : accent);
		}
		// The card itself is clickable; its switch and controls are added after, so they win
		List<String> tip = null;
		if (opens) {
			tip = new ArrayList<>();
			String desc = feature.description();
			if (!desc.isEmpty()) tip.add(desc);
			for (Impl impl : feature.impls) tip.add(impl.mod.name + ": " + (impl.where().isEmpty() ? impl.title : impl.where()));
			if (clash) tip.add("On in " + names(feature.active()) + " at once!");
			if (Prefs.isMoved(feature)) tip.add("You moved this here.");
			tip.add(feature.hasOptions() ? "Click for its options. Right-click to star, move or open it in its mod."
					: "Right-click to star it, move it or open it in its mod.");
		}
		hit(x, y, x + w, y + h, c -> {
			if (c.button == 1) openMenu(feature, c);
			else if (!opens) return;
			else if (feature.hasOptions()) open(feature);
			else if (hasToggle && !feature.merged()) feature.toggle();
			else if (hasToggle) choosing = feature;
		}, tip);
		d.fill(x + 7, y + 6, x + 27, y + 24, withAlpha(accent, 0x30));
		d.item(feature.icon(), x + 9, y + 7);
		if (off) d.fill(x + 7, y + 6, x + 27, y + 24, 0x90101216);

		// Right side, from the edge inwards: arrow, control, mod names
		int right = x + w - 6;
		boolean arrow = opens && feature.hasOptions();
		if (arrow) {
			chevronRight(d, x + w - 10, y + h / 2, hover ? accent : DIM);
			right = x + w - 18;
		}
		int controlLeft = right;
		if (hasToggle) {
			int px = right - 22, py = y + 10;
			boolean overPill = within(mx, my, px - 4, y, right + 2, y + h);
			float t = approach("card:" + System.identityHashCode(feature), on ? 1f : 0f);
			pill(d, px, py, t, accent, overPill && hover);
			controlLeft = px - 4;
			hit(px - 4, y + 2, right + 2, y + h - 2, c -> {
				if (feature.merged()) {
					if (on && !feature.conflicting()) feature.turnOff();
					else choosing = feature;
				} else {
					feature.toggle();
				}
			}, !feature.merged() ? null : clash ? List.of("Pick which mod runs it; the rest get switched off")
					: List.of(on ? "Switch it off in every mod" : "Switch on: pick which mod runs it"));
		} else if (feature.single() != null) {
			controlLeft = right - CONTROL_W;
			control(d, feature.single(), controlLeft, y + h / 2, CONTROL_W, mx, my, accent);
			controlLeft -= 4;
		}

		// Mod names, right-aligned before the control
		int tagRight = controlLeft - 4;
		int tagLeft = tagRight;
		for (int i = feature.impls.size() - 1; i >= 0; i--) {
			Impl impl = feature.impls.get(i);
			boolean live = !feature.merged() || impl.isOn();
			String name = impl.mod.name;
			int nw = d.width(name, false);
			tagLeft -= nw;
			d.text(name, tagLeft, y + 6, live ? withAlpha(lerp(impl.mod.color, 0xFFFFFFFF, 0.2f), 0xFF) : FAINT, false, false);
			if (i > 0) {
				tagLeft -= d.width(" + ", false);
				d.text(" + ", tagLeft, y + 6, FAINT, false, false);
			}
		}

		// The favourite star, just left of the mod names: always there when starred, faint on hover
		int starX = tagLeft - 13, starY = y + 5;
		boolean overStar = hover && within(mx, my, starX - 2, starY - 2, starX + 9, starY + 9);
		if (fav) star(d, starX, starY, overStar ? GOLD_BRIGHT : GOLD);
		else if (hover) star(d, starX, starY, overStar ? withAlpha(GOLD, 0xC0) : 0x40FFFFFF);
		hit(starX - 2, starY - 2, starX + 9, starY + 9, c -> {
			Prefs.setFavourite(feature, !fav);
			say(fav ? "Took " + feature.title + " out of favourites." : "Added " + feature.title + " to favourites.");
		}, List.of(fav ? "Remove from favourites" : "Add to favourites"));

		int tx = x + 33;
		int titleMax = starX - 4 - tx;
		d.text(fit(d, feature.title, titleMax), tx, y + 6, off ? DIM : hover && opens ? 0xFFFFFFFF : TEXT, false, true);
		String line = subtitle(feature);
		int lineMax = (hasToggle || feature.single() != null ? controlLeft - 6 : right - 4) - tx;
		d.text(fit(d, line, lineMax), tx, y + 17, clash ? lerp(RED, 0xFFFFFFFF, 0.2f) : off ? FAINT : lerp(accent, DIM, 0.55f), false, false);

		return y + h;
	}

	private String subtitle(Feature feature) {
		if (feature.merged()) {
			List<Impl> active = feature.active();
			if (active.size() == 1) return "Running in " + active.get(0).mod.name + ". Also in " + others(feature, active.get(0)) + ".";
			if (active.size() > 1) return "Conflict: on in " + names(active) + " at once. Click the switch to keep one.";
			return "In " + names(feature.impls) + ". Switch on to pick one.";
		}
		String desc = feature.description();
		if (!desc.isEmpty()) return firstSentence(desc);
		Impl impl = feature.impls.get(0);
		return impl.where();
	}

	// ---- detail page --------------------------------------------------------------------------

	private int drawDetail(Draw d, int x, int y, int w, int mx, int my) {
		Feature feature = opened;
		y = card(d, feature, x, y, w, mx, my, false) + 4;
		String desc = openedImpl.description.isEmpty() ? feature.description() : openedImpl.description;
		if (!desc.isEmpty()) {
			for (String line : wrap(d, desc, w - 10)) {
				d.text(line, x + 4, y, DIM, false, false);
				y += 10;
			}
			y += 3;
		}

		if (feature.merged()) {
			y = modTabs(d, feature, x, y, w, mx, my) + 4;
		}

		Impl impl = openedImpl;
		if (impl.options.isEmpty()) {
			d.text(impl.mod.name + " has no other options for this.", x + 4, y + 2, FAINT, false, false);
			y += 14;
		}
		String section = null;
		for (Setting option : impl.options) {
			String s = impl.sections.get(option);
			if (s != null && !s.equals(section)) {
				y = section(d, s, countSection(impl, s), impl.mod.color, x, y, w, mx, my, false, null);
			}
			section = s;
			y = optionRow(d, option, x, y, w, mx, my, impl.mod.color) + 2;
		}

		// Open in the mod's own menu
		y += 4;
		String label = "Open in " + impl.mod.name + "'s own menu";
		int bw = d.width(label, false) + 22;
		boolean hover = within(mx, my, x, y, x + bw, y + 16) && insideClip(mx, my);
		d.fill(x, y, x + bw, y + 16, hover ? withAlpha(impl.mod.color, 0x40) : withAlpha(impl.mod.color, 0x20));
		outline(d, x, y, bw, 16, withAlpha(impl.mod.color, hover ? 0xC0 : 0x70));
		d.text(label, x + 7, y + 4, hover ? 0xFFFFFFFF : TEXT, false, false);
		chevronRight(d, x + bw - 9, y + 8, hover ? 0xFFFFFFFF : DIM);
		hit(x, y, x + bw, y + 16, c -> host.openInMod(impl), List.of("Colours, keybinds, lists and HUD positions are edited there."));
		return y + 20;
	}

	private static int countSection(Impl impl, String section) {
		int n = 0;
		for (Setting option : impl.options) if (section.equals(impl.sections.get(option))) n++;
		return n;
	}

	/** One tab per mod that has the feature, to look at each version's options. */
	private int modTabs(Draw d, Feature feature, int x, int y, int w, int mx, int my) {
		d.text("Which mod runs it", x + 2, y + 2, FAINT, false, false);
		y += 13;
		int tx = x;
		for (Impl impl : feature.impls) {
			boolean selected = impl == openedImpl;
			String label = impl.mod.name + (impl.isOn() ? "  ON" : "");
			int tw = d.width(label, false) + 20;
			boolean hover = within(mx, my, tx, y, tx + tw, y + 18) && insideClip(mx, my);
			d.fill(tx, y, tx + tw, y + 18, selected ? withAlpha(impl.mod.color, 0x38) : hover ? 0x20FFFFFF : 0x10FFFFFF);
			outline(d, tx, y, tw, 18, selected ? withAlpha(impl.mod.color, 0xC0) : 0x28FFFFFF);
			d.fill(tx + 6, y + 7, tx + 10, y + 11, impl.mod.color);
			d.text(impl.mod.name, tx + 13, y + 5, selected ? 0xFFFFFFFF : DIM, false, selected);
			if (impl.isOn()) d.text("  ON", tx + 13 + d.width(impl.mod.name, false), y + 5, 0xFF7CDB6A, false, false);
			hit(tx, y, tx + tw, y + 18, c -> openedImpl = impl, List.of(impl.mod.name + ": " + impl.where()));
			tx += tw + 4;
		}
		// Use this one
		if (!openedImpl.isOn() && openedImpl.toggle != null) {
			String label = "Use " + openedImpl.mod.name + "'s";
			int bw = d.width(label, false) + 14;
			int bx = x + w - bw;
			if (bx > tx + 4) {
				boolean hover = within(mx, my, bx, y, bx + bw, y + 18) && insideClip(mx, my);
				d.fill(bx, y, bx + bw, y + 18, withAlpha(GOLD, hover ? 0x60 : 0x30));
				outline(d, bx, y, bw, 18, withAlpha(GOLD, 0xC0));
				d.text(label, bx + 7, y + 5, hover ? 0xFFFFFFFF : GOLD_BRIGHT, false, false);
				Impl chosen = openedImpl;
				hit(bx, y, bx + bw, y + 18, c -> feature.use(chosen), List.of("Switches it on in " + chosen.mod.name + " and off everywhere else."));
			}
		}
		return y + 18;
	}

	/** An option inside a feature: name, its control on the right, its description under the name. */
	private int optionRow(Draw d, Setting option, int x, int y, int w, int mx, int my, int accent) {
		boolean hasDesc = !option.description.isEmpty();
		int h = hasDesc ? 24 : 16;
		if (y > clipY1 || y + h < clipY0) return y + h;
		boolean hover = within(mx, my, x, y, x + w, y + h) && insideClip(mx, my);
		d.fill(x + 8, y, x + w, y + h, hover ? 0x16FFFFFF : 0x0AFFFFFF);
		d.fill(x + 8, y, x + 9, y + h, withAlpha(accent, 0x60));
		int cw = option.kind == Setting.Kind.TOGGLE ? 22 : CONTROL_W;
		int cx = x + w - 6 - cw;
		control(d, option, cx, y + h / 2, cw, mx, my, accent);
		int nameMax = cx - 8 - (x + 14);
		d.text(fit(d, option.name, nameMax), x + 14, y + (hasDesc ? 3 : 4), option.readOnly ? DIM : TEXT, false, false);
		if (hasDesc) d.text(fit(d, firstSentence(option.description), nameMax), x + 14, y + 13, FAINT, false, false);
		List<String> tip = new ArrayList<>();
		tip.add(option.name);
		if (hasDesc) tip.add(option.description);
		if (option.readOnly) tip.add("Locked by the mod right now.");
		if (option.error != null) tip.add(option.error);
		if (hover && !within(mx, my, cx, y, cx + cw, y + h)) tooltip = tip;
		return y + h;
	}

	// ---- controls -----------------------------------------------------------------------------

	/** Draws a setting's control with its left edge at {@code cx}, centred on {@code cy}, and makes it clickable. */
	private void control(Draw d, Setting s, int cx, int cy, int cw, int mx, int my, int accent) {
		int alpha = s.readOnly ? 0x80 : 0xFF;
		switch (s.kind) {
			case TOGGLE -> {
				int px = cx + cw - 20, py = cy - 5;
				boolean hover = within(mx, my, px - 3, py - 3, px + 23, py + 13);
				pill(d, px, py, approach("opt:" + System.identityHashCode(s), s.getBoolean() ? 1f : 0f), accent, hover);
				if (!s.readOnly) hit(px - 3, py - 4, px + 23, py + 14, c -> s.toggle(), null);
			}
			case CYCLE -> {
				int y0 = cy - 7;
				boolean hover = within(mx, my, cx, y0, cx + cw, y0 + 14);
				d.fill(cx, y0, cx + cw, y0 + 14, 0x40000000);
				outline(d, cx, y0, cw, 14, hover ? 0x60FFFFFF : 0x30FFFFFF);
				boolean left = mx < cx + cw / 2;
				chevronLeft(d, cx + 4, cy, hover && left ? TEXT : FAINT);
				chevronRight(d, cx + cw - 6, cy, hover && !left ? TEXT : FAINT);
				String value = fit(d, s.display(), cw - 20);
				d.text(value, cx + (cw - d.width(value, false)) / 2, y0 + 3, withAlpha(TEXT, alpha), false, false);
				if (!s.readOnly) {
					hit(cx, y0, cx + cw / 2, y0 + 14, c -> s.cycle(c.button == 1 ? 1 : -1), List.of("Click: previous. Right-click: next."));
					hit(cx + cw / 2, y0, cx + cw, y0 + 14, c -> s.cycle(c.button == 1 ? -1 : 1), List.of("Click: next. Right-click: previous."));
				}
			}
			case SLIDER -> {
				String value = s.display();
				int vw = 26;
				int tx0 = cx, tx1 = cx + cw - vw - 4;
				double v = s.getNumber();
				double frac = s.max > s.min && !Double.isNaN(v) ? (v - s.min) / (s.max - s.min) : 0;
				frac = Math.max(0, Math.min(1, frac));
				int knob = tx0 + (int) Math.round(frac * (tx1 - tx0));
				boolean hover = within(mx, my, tx0 - 2, cy - 6, tx1 + 2, cy + 6) || dragging == s;
				d.fill(tx0, cy - 1, tx1, cy + 1, TRACK);
				d.fill(tx0, cy - 1, knob, cy + 1, withAlpha(accent, alpha));
				d.fill(knob - 1, cy - 5, knob + 2, cy + 5, hover ? 0xFFFFFFFF : 0xFFD8DDE3);
				d.text(fit(d, value, vw), cx + cw - d.width(fit(d, value, vw), false), cy - 4, withAlpha(TEXT, alpha), false, false);
				if (!s.readOnly) {
					hit(tx0 - 3, cy - 7, tx1 + 3, cy + 7, c -> {
						dragging = s;
						dragX0 = tx0;
						dragW = tx1 - tx0;
						slide(c.x);
					}, List.of(s.formatNumber(s.min) + " to " + s.formatNumber(s.max)));
				}
			}
			case TEXT -> {
				int y0 = cy - 7;
				boolean edit = editing == s;
				boolean hover = within(mx, my, cx, y0, cx + cw, y0 + 14);
				d.fill(cx, y0, cx + cw, y0 + 14, 0x50000000);
				outline(d, cx, y0, cw, 14, edit ? withAlpha(GOLD, 0xD0) : hover ? 0x60FFFFFF : 0x30FFFFFF);
				String value = edit ? tail(d, editField.text(), cw - 8) : fit(d, s.display(), cw - 8);
				d.text(value, cx + 4, y0 + 3, withAlpha(edit ? 0xFFFFFFFF : TEXT, alpha), false, false);
				if (edit && caretOn()) {
					int caret = cx + 4 + d.width(value, false) + 1;
					d.fill(caret, y0 + 2, caret + 1, y0 + 12, 0xFFFFFFFF);
				}
				if (!s.readOnly) hit(cx, y0, cx + cw, y0 + 14, c -> startEdit(s), List.of("Click to type. Enter keeps it, Esc cancels."));
			}
			case ACTION -> {
				String label = fit(d, s.display(), cw - 10);
				int bw = Math.min(cw, d.width(label, false) + 12);
				int bx = cx + cw - bw, y0 = cy - 7;
				boolean hover = within(mx, my, bx, y0, bx + bw, y0 + 14);
				d.fill(bx, y0, bx + bw, y0 + 14, withAlpha(accent, hover ? 0x60 : 0x30));
				outline(d, bx, y0, bw, 14, withAlpha(accent, 0xB0));
				d.text(label, bx + 6, y0 + 3, hover ? 0xFFFFFFFF : TEXT, false, false);
				if (!s.readOnly) hit(bx, y0, bx + bw, y0 + 14, c -> s.runAction(), null);
			}
			case LINK -> {
				String label = "Edit in mod";
				int lw = d.width(label, false) + 10;
				int bx = cx + cw - lw, y0 = cy - 7;
				boolean hover = within(mx, my, bx, y0, bx + lw, y0 + 14);
				String value = s.display();
				if (!value.isEmpty()) {
					String shown = fit(d, value, bx - cx - 4);
					d.text(shown, bx - 4 - d.width(shown, false), y0 + 3, FAINT, false, false);
				}
				d.text(label, bx, y0 + 3, hover ? TEXT : DIM, false, false);
				chevronRight(d, bx + lw - 5, cy, hover ? TEXT : DIM);
				hit(bx, y0, bx + lw, y0 + 14, c -> host.openInMod(implOf(s)), List.of("Colours, keybinds, lists and positions are edited in the mod's own menu."));
			}
		}
	}

	private Impl implOf(Setting s) {
		for (Feature feature : lib().features) {
			for (Impl impl : feature.impls) {
				if (impl.toggle == s || impl.single == s || impl.options.contains(s)) return impl;
			}
		}
		return null;
	}

	// ---- mod chooser --------------------------------------------------------------------------

	private void drawChooser(Draw d, int mx, int my) {
		Feature feature = choosing;
		d.fill(wx, wy, wx + ww, wy + wh, 0xB0000000);
		int pw = Math.min(300, ww - 40);
		String who = names(feature.impls) + (feature.impls.size() == 2 ? " both have this." : " all have this.");
		List<String> intro = wrap(d, who + " Pick the one that runs it; the other" + (feature.impls.size() == 2 ? " gets" : "s get") + " switched off.", pw - 20);
		int optH = 34;
		int ph = 24 + intro.size() * 10 + 6 + feature.impls.size() * (optH + 4) + 22;
		int px = wx + (ww - pw) / 2, py = wy + (wh - ph) / 2;
		d.fill(px - 1, py - 1, px + pw + 1, py + ph + 1, 0xFF000000);
		d.gradient(px, py, px + pw, py + ph, 0xFF20252D, 0xFF12151A);
		outline(d, px, py, pw, ph, withAlpha(GOLD, 0x70));
		d.fill(px, py, px + pw, py + 2, GOLD);
		hit(wx, wy, wx + ww, wy + wh, c -> choosing = null, null);
		hit(px, py, px + pw, py + ph, c -> {}, null);

		d.text(fit(d, "Who should run " + feature.title + "?", pw - 20), px + 10, py + 9, TEXT, true, true);
		int y = py + 22;
		for (String line : intro) {
			d.text(line, px + 10, y, DIM, false, false);
			y += 10;
		}
		y += 6;
		for (Impl impl : feature.impls) {
			int ox = px + 10, ow = pw - 20;
			boolean hover = within(mx, my, ox, y, ox + ow, y + optH);
			d.fill(ox, y, ox + ow, y + optH, hover ? withAlpha(impl.mod.color, 0x30) : 0x14FFFFFF);
			outline(d, ox, y, ow, optH, hover ? withAlpha(impl.mod.color, 0xD0) : 0x28FFFFFF);
			d.fill(ox, y, ox + 3, y + optH, impl.mod.color);
			d.text(impl.mod.name, ox + 9, y + 5, lerp(impl.mod.color, 0xFFFFFFFF, 0.25f), true, true);
			int nx = ox + 9 + d.width(impl.mod.name, true) + 6;
			if (impl.isOn()) d.text("on now", nx, y + 5, 0xFF7CDB6A, false, false);
			String what = impl.description.isEmpty() ? impl.where() : firstSentence(impl.description);
			d.text(fit(d, what, ow - 30), ox + 9, y + 15, hover ? TEXT : DIM, false, false);
			d.text(fit(d, impl.where(), ow - 30), ox + 9, y + 24, FAINT, false, false);
			chevronRight(d, ox + ow - 9, y + optH / 2, hover ? 0xFFFFFFFF : DIM);
			hit(ox, y, ox + ow, y + optH, c -> {
				feature.use(impl);
				choosing = null;
			}, null);
			y += optH + 4;
		}
		String cancel = "Cancel";
		int cw = d.width(cancel, false) + 16;
		int cx = px + pw - 10 - cw, cy = py + ph - 19;
		boolean hover = within(mx, my, cx, cy, cx + cw, cy + 14);
		d.fill(cx, cy, cx + cw, cy + 14, hover ? 0x30FFFFFF : 0x18FFFFFF);
		outline(d, cx, cy, cw, 14, 0x40FFFFFF);
		d.text(cancel, cx + 8, cy + 3, hover ? TEXT : DIM, false, false);
		hit(cx, cy, cx + cw, cy + 14, c -> choosing = null, null);
	}

	// ---- popups: right-click menu, move picker, changes, backups -----------------------------

	private void openMenu(Feature feature, Click c) {
		closePopups();
		menuFor = feature;
		menuX = (int) c.x;
		menuY = (int) c.y;
	}

	private void drawMenu(Draw d, int mx, int my) {
		Feature f = menuFor;
		List<String> labels = new ArrayList<>();
		List<Runnable> actions = new ArrayList<>();
		boolean fav = Prefs.isFavourite(f);
		labels.add(fav ? "Remove from favourites" : "Add to favourites");
		actions.add(() -> {
			Prefs.setFavourite(f, !fav);
			say(fav ? "Took " + f.title + " out of favourites." : "Added " + f.title + " to favourites.");
		});
		if (f.merged() && f.hasToggle()) {
			labels.add("Pick which mod runs it...");
			actions.add(() -> choosing = f);
		}
		labels.add("Move to another category...");
		actions.add(() -> {
			moving = f;
			moveTopic = f.place.topic();
			moveScroll = 0;
			moveSubScroll = 0;
		});
		if (Prefs.isMoved(f)) {
			String home = f.autoPlace.topic().name + " > " + f.autoPlace.sub().name;
			labels.add("Put back in " + home);
			actions.add(() -> {
				Prefs.move(f, null);
				say("Put " + f.title + " back in " + home + ".");
			});
		}
		for (Impl impl : f.impls) {
			labels.add("Open in " + impl.mod.name + "'s menu");
			actions.add(() -> host.openInMod(impl));
		}

		int rowH = 13;
		int w = d.width(f.title, true) + 16;
		for (String label : labels) w = Math.max(w, d.width(label, false) + 16);
		w = Math.min(w, ww - 20);
		int h = 15 + labels.size() * rowH + 3;
		int x = Math.max(wx + 4, Math.min(menuX, wx + ww - 4 - w));
		int y = Math.max(wy + 4, Math.min(menuY, wy + wh - 4 - h));
		hit(wx - 4000, wy - 4000, wx + ww + 4000, wy + wh + 4000, c -> menuFor = null, null);
		d.fill(x - 1, y - 1, x + w + 1, y + h + 1, 0xFF000000);
		d.gradient(x, y, x + w, y + h, 0xFF232830, 0xFF15181D);
		outline(d, x, y, w, h, withAlpha(f.main().mod.color, 0x90));
		hit(x, y, x + w, y + h, c -> {}, null);
		d.text(fit(d, f.title, w - 12), x + 6, y + 4, TEXT, true, false);
		d.fill(x + 4, y + 14, x + w - 4, y + 15, 0x30FFFFFF);
		int ry = y + 16;
		for (int i = 0; i < labels.size(); i++) {
			boolean hover = within(mx, my, x + 1, ry, x + w - 1, ry + rowH);
			if (hover) d.fill(x + 1, ry, x + w - 1, ry + rowH, withAlpha(GOLD, 0x30));
			d.text(fit(d, labels.get(i), w - 12), x + 6, ry + 3, hover ? 0xFFFFFFFF : 0xFFC9CED6, false, false);
			Runnable action = actions.get(i);
			hit(x + 1, ry, x + w - 1, ry + rowH, c -> {
				menuFor = null;
				action.run();
			}, null);
			ry += rowH;
		}
	}

	/** The dark backdrop and frame every centred popup shares. Clicking outside it closes it. */
	private void popupFrame(Draw d, int px, int py, int pw, int ph, int accent) {
		d.fill(wx, wy, wx + ww, wy + wh, 0xB0000000);
		d.fill(px - 1, py - 1, px + pw + 1, py + ph + 1, 0xFF000000);
		d.gradient(px, py, px + pw, py + ph, 0xFF20252D, 0xFF12151A);
		outline(d, px, py, pw, ph, withAlpha(accent, 0x70));
		d.fill(px, py, px + pw, py + 2, accent);
		hit(wx - 4000, wy - 4000, wx + ww + 4000, wy + wh + 4000, c -> closePopups(), null);
		hit(px, py, px + pw, py + ph, c -> {}, null);
	}

	/** A small button with its right edge at {@code right}. Returns its left edge. */
	private int button(Draw d, int right, int y, String label, int color, int mx, int my, Runnable action, List<String> tip) {
		int bw = d.width(label, false) + 14;
		int x = right - bw;
		boolean hover = within(mx, my, x, y, right, y + 14);
		d.fill(x, y, right, y + 14, hover ? withAlpha(color, 0x48) : withAlpha(color, 0x20));
		outline(d, x, y, bw, 14, withAlpha(color, hover ? 0xD0 : 0x70));
		d.text(label, x + 7, y + 3, hover ? 0xFFFFFFFF : lerp(color, 0xFFFFFFFF, 0.3f), false, false);
		hit(x, y, right, y + 14, c -> action.run(), tip);
		return x;
	}

	private void drawMove(Draw d, int mx, int my) {
		Feature f = moving;
		int rowH = 13;
		int pw = Math.min(380, ww - 40);
		int ph = Math.min(wh - 30, 62 + Topics.ALL.size() * rowH);
		int px = wx + (ww - pw) / 2, py = wy + (wh - ph) / 2;
		popupFrame(d, px, py, pw, ph, GOLD);
		d.text(fit(d, "Move " + f.title, pw - 20), px + 10, py + 8, TEXT, true, true);
		String now = "Now in " + f.place.topic().name + " > " + f.place.sub().name + ". Pick where it belongs.";
		d.text(fit(d, now, pw - 20), px + 10, py + 19, DIM, false, false);

		int top = py + 32, bottom = py + ph - 24;
		int leftX = px + 8, leftW = Math.min(140, pw / 2 - 12);
		int rightX = leftX + leftW + 8, rightW = px + pw - 8 - rightX;
		moveSplitX = rightX - 4;
		moveViewH = bottom - top;
		panel(d, leftX, top, leftW, bottom - top);
		panel(d, rightX, top, rightW, bottom - top);

		// Topics on the left
		moveScroll = clamp(moveScroll, 0, Math.max(0, Topics.ALL.size() * rowH + 4 - moveViewH));
		clip(d, leftX + 1, top + 1, leftX + leftW - 1, bottom - 1);
		int y = top + 2 - (int) moveScroll;
		for (Topic t : Topics.ALL) {
			boolean selected = t == moveTopic;
			boolean hover = within(mx, my, leftX + 1, y, leftX + leftW - 1, y + rowH) && insideClip(mx, my);
			if (selected) d.fill(leftX + 1, y, leftX + leftW - 1, y + rowH, withAlpha(t.color, 0x38));
			else if (hover) d.fill(leftX + 1, y, leftX + leftW - 1, y + rowH, 0x16FFFFFF);
			d.fill(leftX + 5, y + 4, leftX + 9, y + 8, t.color);
			int col = selected ? 0xFFFFFFFF : hover ? TEXT : 0xFFC9CED6;
			d.text(fit(d, t.name, leftW - 18), leftX + 13, y + 3, col, false, selected);
			hit(leftX + 1, y, leftX + leftW - 1, y + rowH, c -> {
				moveTopic = t;
				moveSubScroll = 0;
			}, null);
			y += rowH;
		}
		endClip(d);
		int leftH = Topics.ALL.size() * rowH + 4;
		if (leftH > moveViewH) scrollbar(d, leftX + leftW - 4, top + 1, moveViewH - 2, moveScroll, leftH, GOLD);

		// Its subcategories on the right
		List<Topic.Sub> subs = moveTopic.allSubs();
		moveSubScroll = clamp(moveSubScroll, 0, Math.max(0, subs.size() * rowH + 4 - moveViewH));
		clip(d, rightX + 1, top + 1, rightX + rightW - 1, bottom - 1);
		y = top + 2 - (int) moveSubScroll;
		for (Topic.Sub s : subs) {
			boolean current = f.place.topic() == moveTopic && f.place.sub() == s;
			boolean home = f.autoPlace.topic() == moveTopic && f.autoPlace.sub() == s;
			boolean hover = within(mx, my, rightX + 1, y, rightX + rightW - 1, y + rowH) && insideClip(mx, my);
			if (hover) d.fill(rightX + 1, y, rightX + rightW - 1, y + rowH, withAlpha(moveTopic.color, 0x30));
			String tag = current ? "here now" : home ? "where it started" : "";
			int tw = tag.isEmpty() ? 0 : d.width(tag, false) + 6;
			d.text(fit(d, s.name, rightW - 12 - tw), rightX + 6, y + 3, current ? GOLD_BRIGHT : hover ? 0xFFFFFFFF : TEXT, false, current);
			if (!tag.isEmpty()) d.text(tag, rightX + rightW - 4 - tw + 2, y + 3, current ? GOLD : FAINT, false, false);
			Topics.Place place = new Topics.Place(moveTopic, s);
			hit(rightX + 1, y, rightX + rightW - 1, y + rowH, c -> {
				moving = null;
				if (current) return;
				Prefs.move(f, home ? null : place);
				say("Moved " + f.title + " to " + place.topic().name + " > " + place.sub().name + ".");
			}, null);
			y += rowH;
		}
		endClip(d);
		int rightH = subs.size() * rowH + 4;
		if (rightH > moveViewH) scrollbar(d, rightX + rightW - 4, top + 1, moveViewH - 2, moveSubScroll, rightH, GOLD);

		int by = py + ph - 19;
		int left = button(d, px + pw - 10, by, "Cancel", DIM, mx, my, () -> moving = null, null);
		if (Prefs.isMoved(f)) {
			button(d, left - 4, by, "Put it back", GOLD, mx, my, () -> {
				moving = null;
				Prefs.move(f, null);
				say("Put " + f.title + " back where it started.");
			}, List.of("Back to " + f.autoPlace.topic().name + " > " + f.autoPlace.sub().name));
		}
		d.text("Your moves are kept in config/oneforall", px + 10, by + 3, FAINT, false, false);
	}

	private void drawChanges(Draw d, int mx, int my) {
		int pw = Math.min(400, ww - 40);
		int ph = Math.min(wh - 30, 270);
		int px = wx + (ww - pw) / 2, py = wy + (wh - ph) / 2;
		popupFrame(d, px, py, pw, ph, GOLD);
		List<History.Change> changes = new ArrayList<>(History.all());
		java.util.Collections.reverse(changes);
		d.text("Changes this session", px + 10, py + 8, TEXT, true, true);
		String count = changes.size() + (changes.size() == 1 ? " change" : " changes");
		d.text(count, px + pw - 10 - d.width(count, false), py + 8, FAINT, false, false);
		d.text(fit(d, "Undo puts a setting back how it was. Ctrl+Z undoes the last one.", pw - 20), px + 10, py + 19, DIM, false, false);

		int top = py + 32, bottom = py + ph - 24, rowH = 22;
		panel(d, px + 8, top, pw - 16, bottom - top);
		popupViewH = bottom - top;
		popupContentH = changes.size() * rowH + 4;
		popupScroll = clamp(popupScroll, 0, Math.max(0, popupContentH - popupViewH));
		if (changes.isEmpty()) {
			d.text("Nothing changed yet.", px + 16, top + 8, FAINT, false, false);
		}
		clip(d, px + 9, top + 1, px + pw - 9, bottom - 1);
		int y = top + 2 - (int) popupScroll;
		for (History.Change change : changes) {
			if (y + rowH >= top && y <= bottom) {
				Setting s = change.setting;
				int x = px + 12;
				boolean hover = within(mx, my, px + 9, y, px + pw - 9, y + rowH) && insideClip(mx, my);
				if (hover) d.fill(px + 9, y, px + pw - 9, y + rowH, 0x12FFFFFF);
				d.fill(x, y + 3, x + 2, y + rowH - 3, s.mod.color);
				int right = px + pw - 14;
				int bl = button(d, right, y + 4, "Undo", GOLD, mx, my, () -> {
					boolean ok = History.undo(change, lib().mods);
					say(ok ? "Put " + settingLabel(s) + " back to " + change.beforeText + "." : "Couldn't undo " + settingLabel(s) + ".");
				}, null);
				String name = settingLabel(s);
				String mod = "  " + s.mod.name;
				int nameMax = bl - 8 - (x + 6) - d.width(mod, false);
				String shown = fit(d, name, nameMax);
				d.text(shown, x + 6, y + 3, TEXT, false, false);
				d.text(mod, x + 6 + d.width(shown, false), y + 3, lerp(s.mod.color, DIM, 0.4f), false, false);
				String what = change.beforeText + "  ->  " + change.afterText;
				d.text(fit(d, what, bl - 8 - (x + 6)), x + 6, y + 12, FAINT, false, false);
			}
			y += rowH;
		}
		endClip(d);
		if (popupContentH > popupViewH) scrollbar(d, px + pw - 12, top + 1, popupViewH - 2, popupScroll, popupContentH, GOLD);

		int by = py + ph - 19;
		int left = button(d, px + pw - 10, by, "Close", DIM, mx, my, () -> showChanges = false, null);
		if (!changes.isEmpty()) {
			left = button(d, left - 4, by, confirmUndoAll ? "Sure? Undo all" : "Undo all", RED, mx, my, () -> {
				if (!confirmUndoAll) {
					confirmUndoAll = true;
					return;
				}
				confirmUndoAll = false;
				int n = History.size();
				History.undoAll(lib().mods);
				say("Undid " + n + (n == 1 ? " change." : " changes."));
			}, List.of("Puts every setting above back how it was."));
			button(d, left - 4, by, "Undo last", GOLD, mx, my, this::undoLast, List.of("Ctrl+Z does this too."));
		}
	}

	private void drawBackups(Draw d, int mx, int my) {
		if (backupList == null) refreshBackups();
		int pw = Math.min(400, ww - 40);
		int ph = Math.min(wh - 30, 280);
		int px = wx + (ww - pw) / 2, py = wy + (wh - ph) / 2;
		popupFrame(d, px, py, pw, ph, GOLD);
		d.text("Config backups", px + 10, py + 8, TEXT, true, true);
		int y = py + 21;
		if (!Backups.available()) {
			d.text("Backups aren't available here.", px + 10, y, DIM, false, false);
			button(d, px + pw - 10, py + ph - 19, "Close", DIM, mx, my, () -> showBackups = false, null);
			return;
		}
		String intro = "Zips of your Skyblock mods' config files, in " + Backups.folderText()
				+ ". One is made by itself each game when you first open this. "
				+ "A restore happens on the next start, before the mods load, and backs up your current files first.";
		for (String line : wrap(d, intro, pw - 20)) {
			d.text(line, px + 10, y, DIM, false, false);
			y += 10;
		}
		String covers = coveredCache.isEmpty() ? "No config files found for these mods." : "Covers: " + String.join(", ", coveredCache);
		d.text(fit(d, covers, pw - 20), px + 10, y + 1, FAINT, false, false);
		List<String> coversTip = new ArrayList<>();
		coversTip.add("Files and folders in config/:");
		coversTip.addAll(coveredCache);
		hit(px + 10, y, px + pw - 10, y + 10, c -> {}, coversTip);
		y += 13;
		if (pendingCache != null) {
			d.fill(px + 8, y, px + pw - 8, y + 16, withAlpha(GOLD, 0x28));
			String text = "Restoring " + pretty(pendingCache) + " next time Minecraft starts.";
			int cl = button(d, px + pw - 10, y + 1, "Cancel", DIM, mx, my, () -> {
				try {
					Backups.cancelRestore();
					say("Restore cancelled.");
				} catch (Exception e) {
					say("Couldn't cancel: " + e.getMessage());
				}
				refreshBackups();
			}, null);
			d.text(fit(d, text, cl - 6 - (px + 12)), px + 12, y + 4, GOLD_BRIGHT, false, false);
			y += 19;
		}

		int top = y + 1, bottom = py + ph - 24, rowH = 18;
		panel(d, px + 8, top, pw - 16, bottom - top);
		popupViewH = bottom - top;
		popupContentH = backupList.size() * rowH + 4;
		popupScroll = clamp(popupScroll, 0, Math.max(0, popupContentH - popupViewH));
		if (backupList.isEmpty()) d.text("No backups yet.", px + 16, top + 6, FAINT, false, false);
		clip(d, px + 9, top + 1, px + pw - 9, bottom - 1);
		int ry = top + 2 - (int) popupScroll;
		for (Backups.Backup b : backupList) {
			if (ry + rowH >= top && ry <= bottom) {
				boolean hover = within(mx, my, px + 9, ry, px + pw - 9, ry + rowH) && insideClip(mx, my);
				if (hover) d.fill(px + 9, ry, px + pw - 9, ry + rowH, 0x12FFFFFF);
				boolean confirming = b.name().equals(confirmRestore);
				int bl = button(d, px + pw - 14, ry + 2, confirming ? "Sure? Click again" : "Restore", confirming ? RED : GOLD, mx, my, () -> {
					if (!b.name().equals(confirmRestore)) {
						confirmRestore = b.name();
						return;
					}
					confirmRestore = null;
					try {
						Backups.restoreOnNextLaunch(b.name());
						say("Restart Minecraft to restore " + pretty(b.name()) + ".");
					} catch (Exception e) {
						say("Couldn't set up the restore: " + e.getMessage());
					}
					refreshBackups();
				}, List.of("Puts these config files back the next time Minecraft starts.", "Settings changed after this backup are lost."));
				String when = pretty(b.name());
				d.text(when, px + 14, ry + 5, TEXT, false, false);
				String info = (b.size() < 1024 ? b.size() + " B" : (b.size() + 1023) / 1024 + " KB") + (b.auto() ? "  automatic" : "");
				int ix = px + 14 + d.width(when, false) + 8;
				d.text(fit(d, info, bl - 6 - ix), ix, ry + 5, FAINT, false, false);
			}
			ry += rowH;
		}
		endClip(d);
		if (popupContentH > popupViewH) scrollbar(d, px + pw - 12, top + 1, popupViewH - 2, popupScroll, popupContentH, GOLD);

		int by = py + ph - 19;
		int left = button(d, px + pw - 10, by, "Close", DIM, mx, my, () -> showBackups = false, null);
		button(d, left - 4, by, "Back up now", GOLD, mx, my, () -> {
			try {
				String name = Backups.create(modIds(), false);
				say("Backed up to " + Backups.folderText() + "/" + name);
			} catch (Exception e) {
				say("Backup failed: " + e.getMessage());
			}
			refreshBackups();
		}, null);
	}

	private void refreshBackups() {
		backupList = Backups.list();
		pendingCache = Backups.pendingRestore();
		coveredCache = Backups.covered(modIds());
	}

	/** "2026-12-17_14-03-22-auto.zip" as "2026-12-17 14:03:22". */
	private static String pretty(String backupName) {
		String s = backupName.replace(".zip", "").replace("-before-restore", "").replace("-auto", "");
		int us = s.indexOf('_');
		if (us < 0) return s;
		String time = s.substring(us + 1);
		String[] t = time.split("-");
		if (t.length >= 3) time = t[0] + ":" + t[1] + ":" + t[2] + (t.length > 3 ? " (" + t[3] + ")" : "");
		String tag = backupName.contains("-before-restore") ? " (before a restore)" : "";
		return s.substring(0, us) + " " + time + tag;
	}

	private List<String> modIds() {
		List<String> ids = new ArrayList<>();
		for (ModEntry mod : lib().mods) ids.add(mod.id);
		return ids;
	}

	/** What a changed setting is called in the list: its group's name when the setting is just "Enabled". */
	static String settingLabel(Setting s) {
		String n = s.name;
		boolean generic = n.equalsIgnoreCase("enabled") || n.equalsIgnoreCase("enable") || n.equalsIgnoreCase("toggle") || n.equalsIgnoreCase("on");
		if (generic && !s.group.isEmpty()) return s.group.get(s.group.size() - 1);
		if (generic && !s.category.isEmpty()) return s.category.get(s.category.size() - 1);
		return n;
	}

	private void undoLast() {
		List<History.Change> all = History.all();
		if (all.isEmpty()) {
			say("Nothing to undo.");
			return;
		}
		History.Change last = all.get(all.size() - 1);
		int before = all.size();
		boolean ok = History.undoLast(lib().mods);
		int undone = before - History.size();
		String what = settingLabel(last.setting) + (undone > 1 ? " and " + (undone - 1) + " more" : "");
		say(ok ? "Undid " + what + "." : "Couldn't undo " + what + ".");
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

	/** A 7 x 6 pixel heart. */
	private static void heart(Draw d, int x, int y, int color) {
		d.fill(x + 1, y, x + 3, y + 1, color);
		d.fill(x + 4, y, x + 6, y + 1, color);
		d.fill(x, y + 1, x + 7, y + 3, color);
		d.fill(x + 1, y + 3, x + 6, y + 4, color);
		d.fill(x + 2, y + 4, x + 5, y + 5, color);
		d.fill(x + 3, y + 5, x + 4, y + 6, color);
	}

	private void drawFooter(Draw d) {
		int y = wy + wh - FOOTER_H + 4;
		boolean fresh = notice != null && System.currentTimeMillis() < noticeUntil;
		String hint = editing != null ? "Enter keeps the text, Esc cancels."
				: fresh ? notice
				: "Right-click a feature to star it, move it or open it in its mod. Ctrl+Z undoes. Changes save when you close.";
		String version = "v" + host.version();
		int vw = d.width(version, false);
		d.text(fit(d, hint, ww - 30 - vw), wx + GAP + 2, y, fresh && editing == null ? GOLD_BRIGHT : FAINT, false, false);
		d.text(version, wx + ww - GAP - 2 - vw, y, FAINT, false, false);
	}

	// ==========================================================================================
	// Input
	// ==========================================================================================

	public boolean mouseClicked(double x, double y, int button) {
		int activeLayer = popupOpen() ? 1 : 0;
		if (searchFocused) searchFocused = false;
		Setting wasEditing = editing;
		for (int i = lastHits.size() - 1; i >= 0; i--) {
			Hit hit = lastHits.get(i);
			if (hit.layer != activeLayer || !hit.contains(x, y)) continue;
			if (editing != null && editing == wasEditing) commitEdit();
			hit.action.accept(new Click(x, y, button));
			return true;
		}
		commitEdit();
		return popupOpen();
	}

	public boolean mouseDragged(double x, double y, int button) {
		if (dragging == null) return false;
		slide(x);
		return true;
	}

	public boolean mouseReleased(double x, double y, int button) {
		boolean was = dragging != null;
		dragging = null;
		return was;
	}

	public boolean mouseScrolled(double x, double y, double amount) {
		if (moving != null) {
			if (x < moveSplitX) moveScroll -= amount * 20;
			else moveSubScroll -= amount * 20;
			return true;
		}
		if (showChanges || showBackups) {
			popupScroll -= amount * 20;
			return true;
		}
		if (popupOpen()) return true;
		if (x >= sideX && x < sideX + SIDE_W) sideScroll -= amount * 20;
		else scroll -= amount * 24;
		return true;
	}

	/** GLFW key codes. Returns true if the view used the key. */
	public boolean keyPressed(int key, boolean ctrl) {
		TextField field = editing != null ? editField : searchFocused ? search : null;
		if (field != null) {
			switch (key) {
				case 259 -> { // backspace
					if (ctrl) field.deleteWord();
					else field.backspace();
					if (field == search) scroll = 0;
					return true;
				}
				case 257, 335 -> { // enter
					if (field == editField) commitEdit();
					else searchFocused = false;
					return true;
				}
				case 256 -> { // escape
					return escape();
				}
				default -> {
					return key != 256;
				}
			}
		}
		if (ctrl && key == 90) { // Ctrl+Z
			undoLast();
			return true;
		}
		if (ctrl && key == 70) { // Ctrl+F
			searchFocused = true;
			return true;
		}
		if (key == 266) { // page up
			scroll -= listH - 20;
			return true;
		}
		if (key == 267) {
			scroll += listH - 20;
			return true;
		}
		return false;
	}

	/** Typing anywhere goes into the search box unless a text setting is being edited. */
	public boolean charTyped(int codePoint) {
		if (codePoint < 32 || codePoint == 127) return false;
		if (editing != null) {
			editField.insert(codePoint);
			return true;
		}
		if (popupOpen()) return false;
		if (!searchFocused) {
			searchFocused = true;
			opened = null;
		}
		search.insert(codePoint);
		scroll = 0;
		return true;
	}

	/** Esc: steps back one level. False when there is nothing left to back out of (close the screen). */
	public boolean escape() {
		if (editing != null) {
			editing = null;
			return true;
		}
		if (popupOpen()) {
			closePopups();
			return true;
		}
		if (searching()) {
			search.clear();
			searchFocused = false;
			scroll = 0;
			return true;
		}
		if (searchFocused) {
			searchFocused = false;
			return true;
		}
		if (opened != null) {
			back();
			return true;
		}
		if (special != null) {
			special = null;
			scroll = 0;
			return true;
		}
		return false;
	}

	private void back() {
		opened = null;
		scroll = 0;
	}

	private void slide(double x) {
		if (dragging == null || dragW <= 0) return;
		double frac = Math.max(0, Math.min(1, (x - dragX0) / dragW));
		dragging.setNumber(dragging.min + frac * (dragging.max - dragging.min));
	}

	private void startEdit(Setting s) {
		commitEdit();
		editing = s;
		editField.set(s.getText());
		searchFocused = false;
	}

	private void commitEdit() {
		if (editing == null) return;
		Setting s = editing;
		editing = null;
		if (!editField.text().equals(s.getText())) s.setText(editField.text());
	}

	// ==========================================================================================
	// Drawing helpers
	// ==========================================================================================

	private void hit(int x0, int y0, int x1, int y1, Consumer<Click> action, List<String> tip) {
		int cx0 = Math.max(x0, clipX0), cy0 = Math.max(y0, clipY0), cx1 = Math.min(x1, clipX1), cy1 = Math.min(y1, clipY1);
		if (cx0 >= cx1 || cy0 >= cy1) return;
		Hit hit = new Hit(cx0, cy0, cx1, cy1, layer, action, tip);
		hits.add(hit);
		if (tip != null && lastMouseInside(hit) && (!popupOpen() || layer == 1)) tooltip = tip;
	}

	private int lastMx = -1, lastMy = -1;

	/** Remembers the mouse for tooltips; called with the coordinates render() got. */
	private boolean lastMouseInside(Hit hit) {
		return hit.contains(lastMx, lastMy);
	}

	private void clip(Draw d, int x0, int y0, int x1, int y1) {
		clipX0 = x0;
		clipY0 = y0;
		clipX1 = x1;
		clipY1 = y1;
		d.clip(x0, y0, x1, y1);
	}

	private void endClip(Draw d) {
		clipX0 = Integer.MIN_VALUE;
		clipY0 = Integer.MIN_VALUE;
		clipX1 = Integer.MAX_VALUE;
		clipY1 = Integer.MAX_VALUE;
		d.endClip();
	}

	private boolean insideClip(int mx, int my) {
		return mx >= clipX0 && mx < clipX1 && my >= clipY0 && my < clipY1;
	}

	private float approach(String key, float target) {
		float now = anim.getOrDefault(key, target);
		now += (target - now) * 0.35f;
		if (Math.abs(target - now) < 0.01f) now = target;
		anim.put(key, now);
		return now;
	}

	private static boolean caretOn() {
		return (System.currentTimeMillis() / 500) % 2 == 0;
	}

	static void panel(Draw d, int x, int y, int w, int h) {
		d.fill(x, y, x + w, y + h, 0x38000000);
		outline(d, x, y, w, h, 0x1CFFFFFF);
	}

	static void outline(Draw d, int x, int y, int w, int h, int color) {
		d.fill(x, y, x + w, y + 1, color);
		d.fill(x, y + h - 1, x + w, y + h, color);
		d.fill(x, y + 1, x + 1, y + h - 1, color);
		d.fill(x + w - 1, y + 1, x + w, y + h - 1, color);
	}

	/** A rounded switch, 20 x 10, {@code t} from 0 (off) to 1 (on). */
	static void pill(Draw d, int x, int y, float t, int accent, boolean hover) {
		int track = lerp(SWITCH_OFF, accent, t);
		if (hover) track = lerp(track, 0xFFFFFFFF, 0.15f);
		d.fill(x + 1, y, x + 19, y + 10, track);
		d.fill(x, y + 1, x + 20, y + 9, track);
		int kx = x + 1 + Math.round(t * 10);
		int knob = lerp(0xFFAEB5BE, 0xFFF6F7F9, t);
		d.fill(kx + 1, y + 1, kx + 8, y + 9, knob);
		d.fill(kx, y + 2, kx + 9, y + 8, knob);
	}

	static void chevronRight(Draw d, int x, int cy, int color) {
		for (int i = 0; i < 3; i++) d.fill(x + i, cy - 3 + i, x + i + 1, cy + 4 - i, color);
	}

	static void chevronLeft(Draw d, int x, int cy, int color) {
		for (int i = 0; i < 3; i++) d.fill(x + 2 - i, cy - 3 + i, x + 3 - i, cy + 4 - i, color);
	}

	static void chevronDown(Draw d, int cx, int cy, int color) {
		for (int i = 0; i < 3; i++) d.fill(cx - 3 + i, cy - 1 + i, cx + 4 - i, cy + i, color);
	}

	static void magnifier(Draw d, int x, int y, int color) {
		d.fill(x + 1, y, x + 5, y + 1, color);
		d.fill(x + 1, y + 5, x + 5, y + 6, color);
		d.fill(x, y + 1, x + 1, y + 5, color);
		d.fill(x + 5, y + 1, x + 6, y + 5, color);
		d.fill(x + 5, y + 5, x + 7, y + 7, color);
		d.fill(x + 7, y + 7, x + 9, y + 9, color);
	}

	private static void scrollbar(Draw d, int x, int y, int h, double scroll, int total, int color) {
		d.fill(x, y, x + 3, y + h, 0x1CFFFFFF);
		int thumbH = Math.max(14, (int) ((long) h * h / total));
		int thumbY = y + (int) ((h - thumbH) * (scroll / Math.max(1, total - h)));
		d.fill(x, thumbY, x + 3, thumbY + thumbH, withAlpha(color, 0xC0));
	}

	static int withAlpha(int color, int alpha) {
		return (alpha << 24) | (color & 0xFFFFFF);
	}

	static int lerp(int a, int b, float t) {
		int aa = a >>> 24, ar = (a >> 16) & 0xFF, ag = (a >> 8) & 0xFF, ab = a & 0xFF;
		int ba = b >>> 24, br = (b >> 16) & 0xFF, bg = (b >> 8) & 0xFF, bb = b & 0xFF;
		return (Math.round(aa + (ba - aa) * t) << 24) | (Math.round(ar + (br - ar) * t) << 16)
				| (Math.round(ag + (bg - ag) * t) << 8) | Math.round(ab + (bb - ab) * t);
	}

	private static double clamp(double v, double lo, double hi) {
		return Math.max(lo, Math.min(hi, v));
	}

	static boolean within(double x, double y, int x0, int y0, int x1, int y1) {
		return x >= x0 && x < x1 && y >= y0 && y < y1;
	}

	/** Cuts text to fit, adding "..." when it had to. */
	static String fit(Draw d, String text, int max) {
		if (text == null) return "";
		if (max <= 0) return "";
		if (d.width(text, false) <= max) return text;
		int lo = 0, hi = text.length();
		while (lo < hi) {
			int mid = (lo + hi + 1) / 2;
			if (d.width(text.substring(0, mid) + "...", false) <= max) lo = mid;
			else hi = mid - 1;
		}
		return text.substring(0, lo).stripTrailing() + "...";
	}

	/** The end of the text that fits, for text boxes that scroll as you type. */
	private static String tail(Draw d, String text, int max) {
		int start = 0;
		while (start < text.length() && d.width(text.substring(start), false) > max) start++;
		return text.substring(start);
	}

	static List<String> wrap(Draw d, String text, int max) {
		List<String> lines = new ArrayList<>();
		for (String paragraph : text.split("\n")) {
			StringBuilder line = new StringBuilder();
			for (String word : paragraph.split(" ")) {
				if (word.isEmpty()) continue;
				String next = line.length() == 0 ? word : line + " " + word;
				if (d.width(next, false) > max && line.length() > 0) {
					lines.add(line.toString());
					line = new StringBuilder(word);
				} else {
					line = new StringBuilder(next);
				}
			}
			if (line.length() > 0) lines.add(line.toString());
		}
		return lines;
	}

	private static String firstSentence(String text) {
		String flat = text.replace('\n', ' ').trim();
		int end = flat.indexOf(". ");
		return end > 20 ? flat.substring(0, end + 1) : flat;
	}

	private static String names(List<Impl> impls) {
		List<String> names = new ArrayList<>();
		for (Impl impl : impls) names.add(impl.mod.name);
		if (names.size() <= 1) return String.join("", names);
		return String.join(", ", names.subList(0, names.size() - 1)) + " and " + names.get(names.size() - 1);
	}

	private static String others(Feature feature, Impl except) {
		List<Impl> rest = new ArrayList<>(feature.impls);
		rest.remove(except);
		return names(rest);
	}

	// ==========================================================================================

	private record Click(double x, double y, int button) {}

	private record Hit(int x0, int y0, int x1, int y1, int layer, Consumer<Click> action, List<String> tip) {
		boolean contains(double x, double y) {
			return x >= x0 && x < x1 && y >= y0 && y < y1;
		}
	}

	/** A one-line text box's contents. The caret is always at the end. */
	static final class TextField {
		private final StringBuilder text = new StringBuilder();
		private final int max;

		TextField(int max) {
			this.max = max;
		}

		String text() {
			return text.toString();
		}

		void set(String value) {
			text.setLength(0);
			if (value != null) text.append(value, 0, Math.min(value.length(), max));
		}

		void clear() {
			text.setLength(0);
		}

		void insert(int codePoint) {
			if (text.length() < max) text.appendCodePoint(codePoint);
		}

		void backspace() {
			if (text.length() > 0) text.setLength(text.offsetByCodePoints(text.length(), -1));
		}

		void deleteWord() {
			int end = text.length();
			while (end > 0 && text.charAt(end - 1) == ' ') end--;
			while (end > 0 && text.charAt(end - 1) != ' ') end--;
			text.setLength(end);
		}
	}
}
