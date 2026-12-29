package harness;

import java.util.ArrayList;
import java.util.List;
import settingshub.core.Feature;
import settingshub.core.Impl;
import settingshub.core.Library;
import settingshub.core.ModEntry;
import settingshub.core.Setting;
import settingshub.core.Topics;
import settingshub.ui.Draw;
import settingshub.ui.HubView;

/** Clicks through the menu the way a player would: finds a label on the drawn screen and clicks there. */
public final class ViewTest {
	private static int failures;
	private static HubView view;
	private static Library lib;
	private static Impl openedIn;
	private static int w = 640, h = 360;
	private static Recorder screen;
	private static String clipboard = "";

	private record Label(String text, int x, int y) {}

	/** Remembers where text was drawn, leaving out what's clipped away. Six pixels a letter, like the game's font. */
	private static final class Recorder implements Draw {
		final List<Label> labels = new ArrayList<>();
		private int x0, y0, x1 = 9999, y1 = 9999;
		boolean clipped;
		List<String> hover;

		public void fill(int a, int b, int c, int e, int argb) {}
		public void gradient(int a, int b, int c, int e, int top, int bottom) {}
		public void item(String id, int x, int y) {}
		public void item(String id, int x, int y, int size) {}
		public void logo(int x, int y, int size) {}
		public void tooltip(List<String> lines, int x, int y) {
			hover = lines;
		}

		public void text(String s, int x, int y, int argb, boolean bold, boolean shadow) {
			if (x >= x0 && y >= y0 && y + 8 <= y1 && x < x1) labels.add(new Label(s, x, y));
		}

		public void title(String s, int x, int y, int argb) {
			labels.add(new Label("# " + s, x, y));
		}

		public int width(String s, boolean bold) {
			return s.length() * 6;
		}

		public void clip(int a, int b, int c, int e) {
			check("clips don't nest", !clipped);
			clipped = true;
			x0 = a;
			y0 = b;
			x1 = c;
			y1 = e;
		}

		public void endClip() {
			clipped = false;
			x0 = y0 = 0;
			x1 = y1 = 9999;
		}
	}

	private static void check(String what, boolean ok) {
		if (ok) return;
		failures++;
		System.out.println("FAIL " + what);
	}

	private static void draw() {
		// Long enough for a new island to rise into place
		for (int i = 0; i < 20; i++) {
			screen = new Recorder();
			view.render(screen, w, h, -1, -1);
		}
	}

	/** The last one drawn, so the one on top. */
	private static Label label(String text) {
		for (int i = screen.labels.size() - 1; i >= 0; i--) if (screen.labels.get(i).text.equals(text)) return screen.labels.get(i);
		return null;
	}

	private static boolean shows(String text) {
		return label(text) != null;
	}

	private static void click(String text) {
		click(text, 0, 0, 0);
	}

	private static void click(String text, int dx, int dy, int button) {
		Label at = label(text);
		check("\"" + text + "\" is on screen", at != null);
		if (at == null) return;
		view.mouseClicked(at.x + 2 + dx, at.y + 3 + dy, button);
		view.mouseReleased(at.x + 2 + dx, at.y + 3 + dy, button);
		draw();
	}

	private static Setting toggle(ModEntry mod, String group, String name, boolean on) {
		boolean[] v = {on};
		Setting s = Setting.toggle(mod, name, name + " does something.", "Mining > " + group, () -> v[0], b -> v[0] = b);
		s.place(List.of("Mining"), group.isEmpty() ? List.of() : List.of(group));
		mod.settings.add(s);
		return s;
	}

	private static Feature feature(String title) {
		for (Feature f : lib.features) if (f.title.equals(title)) return f;
		throw new IllegalStateException("no feature " + title);
	}

	private static Library build(double[] count, String[] goal) {
		ModEntry a = new ModEntry("skyhanni", "SkyHanni"), b = new ModEntry("skyblocker", "Skyblocker");
		toggle(a, "Powder Tracker", "Enabled", false).primary = true;
		toggle(a, "Powder Tracker", "Only when Grinding", false);
		toggle(b, "Powder Tracker", "Enabled", false).primary = true;
		toggle(a, "Chest Timer", "Enabled", true).primary = true;
		toggle(a, "Chest Timer", "Highlight Chests", true);
		Setting lines = Setting.slider(a, "Line Count", "How many.", "", 0, 10, 1, true, () -> count[0], v -> count[0] = v);
		lines.place(List.of("Mining"), List.of("Chest Timer"));
		a.settings.add(lines);
		Setting text = Setting.text(a, "Goal", "How much.", "", () -> goal[0], t -> {
			goal[0] = t;
			return true;
		});
		text.place(List.of("Mining"), List.of("Chest Timer"));
		a.settings.add(text);
		Setting color = Setting.link(a, "Chest Color", "Which colour.", "", () -> "#fff");
		color.place(List.of("Mining"), List.of("Chest Timer"));
		a.settings.add(color);
		toggle(a, "", "Area Walls", false).primary = true;
		return Library.build(List.of(a, b));
	}

	/** The Mining Tracker's items, in dropdowns. */
	private static void dropdowns() {
		Library before = lib;
		settingshub.tracker.TrackerConfig c = settingshub.tracker.TrackerConfig.INSTANCE;
		var iron = settingshub.tracker.MiningTracker.Resource.IRON;
		c.hidden.clear();
		c.goals.clear(iron);
		lib = Library.build(List.of(settingshub.tracker.OwnSettings.entry("oneforall")));
		view.closeIslands();
		view.select(Topics.MINING, null);
		view.open(feature("Mining Tracker"));
		draw();
		for (String s : new String[] {"Display", "Ores", "Blocks", "Gemstones", "Powder", "Reset counts"}) check(s + " is in view without scrolling", shows(s));
		check("the items are tucked away", !shows("Iron") && !shows("Ruby") && !shows("Show time"));
		click("Ores");
		check("a dropdown opens", shows("Mithril") && shows("Iron") && shows("Goal") && !shows("Ruby"));
		check("an item isn't listed twice", screen.labels.stream().filter(l -> l.text.startsWith("Iron")).count() == 1 && !shows("Iron goal"));
		Label row = label("Iron");
		int goalX = screen.labels.stream().filter(l -> l.text.equals("Goal") && Math.abs(l.y - row.y) < 3).findFirst().map(l -> l.x).orElse(row.x);
		view.mouseClicked(goalX + 4, row.y + 3, 0);
		for (char k : "100k".toCharArray()) view.charTyped(k);
		view.keyPressed(257, false);
		draw();
		check("its goal is set on the same row", c.goals.target(iron) == 100_000 && shows("100,000"));
		Label sw = label("Iron");
		int right = sw.x - 7 + 208 - 8;
		view.mouseClicked(right - 5, sw.y + 3, 0);
		view.mouseReleased(right - 5, sw.y + 3, 0);
		draw();
		check("its switch hides it", c.hidden.equals(java.util.Set.of(iron)));
		view.mouseScrolled(sw.x, sw.y, 50);
		draw();
		check("the title counts them", shows("14 of 15"));
		click("Ores");
		check("and closes again", !shows("Iron") && shows("Powder"));
		click("Powder");
		check("the last one opens into view", shows("Glacite Powder"));
		view.closeIslands();
		view.open(feature("Mining Tracker"));
		draw();
		check("what was open stays open", shows("Mithril Powder") && !shows("Iron"));
		view.closeIslands();
		view.setSearch("jasper goal");
		draw();
		view.open(feature("Mining Tracker"));
		draw();
		check("search opens the right dropdown at the item", shows("Jasper"));
		view.setSearch("");
		c.hidden.clear();
		c.goals.clear(iron);
		view.closeIslands();
		lib = before;
		draw();
	}

	/** The Home page, the key picker, sharing, and hover boxes. */
	private static void home() {
		view.closeIslands();
		HubView fresh = view;
		fresh.select(HubView.Special.HOME);
		draw();
		check("Home says the version", shows("Version 1.4.0"));
		check("and has its buttons", shows("Share my setup") && shows("Paste a setup") && shows("Backups"));
		check("a key two things use is pointed out", shows("also Party Chat"));
		check("the page can be remembered", fresh.page().equals("#HOME"));

		click("]");
		check("it waits for a key", fresh.pickingKey() && shows("Press a key..."));
		click("Version 1.4.0");
		check("clicking elsewhere stops waiting", !fresh.pickingKey() && shows("]"));
		click("]");
		fresh.keyPicked("P opens this menu now.");
		draw();
		check("it says what the key is now", !fresh.pickingKey() && shows("P opens this menu now."));

		// Copy a code, change things, paste it back
		Feature walls = feature("Area Walls"), chest = feature("Chest Timer");
		if (!walls.isOn()) walls.toggle();
		click("Share my setup");
		check("sharing lists what to share", shows("Everything") && shows("SkyHanni"));
		click("Copy", 0, 0, 0);
		check("a code is copied", clipboard.startsWith("OFA1:"));
		view.escape();
		settingshub.core.Share.Code all = settingshub.core.Share.make(lib.mods, null);
		clipboard = all.text();
		walls.toggle();
		chest.toggle();
		click("Paste a setup");
		check("pasting shows what would change", shows("Area Walls") && shows("OFF -> ON") && shows("Change 2 settings"));
		check("and changes nothing yet", !walls.isOn());
		click("Area Walls");
		check("clicking a row leaves it out", shows("left as it is") && shows("Change 1 setting"));
		click("Change 1 setting");
		check("only the rest changes", !walls.isOn() && chest.isOn() && shows("Changed 1 setting. Ctrl+Z puts them back."));
		view.keyPressed(90, true);
		check("one Ctrl+Z puts it back", !chest.isOn());
		chest.toggle();
		clipboard = "nothing useful";
		draw();
		click("Paste a setup");
		check("no code says so", shows("Try again"));
		clipboard = all.text();
		click("Try again");
		check("trying again reads it", shows("Change 1 setting"));
		click("Cancel");

		// A page to come back to
		fresh.select(Topics.MINING, null);
		String page = fresh.page();
		fresh.select(HubView.Special.HOME);
		fresh.goTo(page);
		draw();
		check("back to the page you left", shows("# Mining"));
		fresh.goTo("Something that's gone");
		fresh.goTo("");
		draw();
		check("a page that's gone changes nothing", shows("# Mining"));
		fresh.filter(lib.mods.get(0));
		fresh.select(HubView.Special.HOME);
		draw();
		check("Home is about every mod", !shows("Only " + lib.mods.get(0).name));

		// A hover box is never wider than it should be or taller than the screen
		Setting wordy = Setting.toggle(lib.mods.get(0), "Wordy", "This goes on and on. ".repeat(60) + "\n" + "Line\n".repeat(40), "Mining", () -> true, v -> {});
		wordy.place(List.of("Mining"), List.of());
		wordy.primary = true;
		lib.mods.get(0).settings.add(wordy);
		lib = Library.build(lib.mods);
		view.libraryChanged();
		view.setSearch("wordy");
		for (int[] size : new int[][] {{640, 360}, {320, 240}}) {
			w = size[0];
			h = size[1];
			draw();
			Label at = label("Wordy");
			screen = new Recorder();
			view.render(screen, w, h, at.x + 2, at.y + 2);
			check("there's a hover box", screen.hover != null);
			if (screen.hover == null) continue;
			for (String line : screen.hover) check("hover line too wide: " + line, line.length() * 6 <= 200);
			check("the hover box fits the screen, " + screen.hover.size() + " lines", screen.hover.size() * 10 <= h - 16);
		}
	}

	public static void main(String[] args) {
		double[] count = {2};
		String[] goal = {""};
		lib = build(count, goal);
		view = new HubView(new HubView.Host() {
			public Library library() { return lib; }
			public void openInMod(Impl impl) { openedIn = impl; }
			public String version() { return "1.4.0"; }
			public String clipboard() { return clipboard; }
			public void copy(String text) { clipboard = text; }
			public String keyName() { return "]"; }
			public String keyClash() { return "Party Chat"; }
		});
		view.select(Topics.MINING, null);
		draw();
		Feature chest = feature("Chest Timer"), powder = feature("Powder Tracker"), walls = feature("Area Walls");
		check("two mods' versions are one feature", powder.merged());

		// Cards: the ones with options pop out, the others just switch
		click("Area Walls");
		check("a card without options switches", walls.isOn() && !view.isOpen(walls));
		click("Chest Timer");
		check("a card with options pops out", view.isOpen(chest) && chest.isOn());
		check("the island lists its options", shows("Highlight Chests") && shows("Line Count") && shows("Chest Color"));
		Label sidebar = label("Mining"), island = label("Highlight Chests");
		check("it floats beside the window", island.x > 400 && sidebar.x < 60);

		// Options
		Setting highlight = chest.impls.get(0).options.get(0);
		click("Highlight Chests", 170, 0, 0);
		check("an option switches", !highlight.getBoolean());
		view.keyPressed(90, true);
		check("Ctrl+Z undoes it", highlight.getBoolean());
		draw();
		Label line = label("Line Count");
		int track = line.x - 7 + 208 - 8 - 52;
		view.mouseClicked(track + 3, line.y + 4, 0);
		view.mouseDragged(track + 49, line.y + 4, 0);
		view.mouseReleased(track + 49, line.y + 4, 0);
		check("a slider drags to its end, got " + count[0], count[0] == 10);
		draw();
		click("Goal", 150, 0, 0);
		for (char c : "100k".toCharArray()) view.charTyped(c);
		view.keyPressed(257, false);
		check("typing fills a text box, got " + goal[0], goal[0].equals("100k"));
		draw();
		// A long text, looked at and left alone, or added to
		goal[0] = "a, ".repeat(200);
		draw();
		click("Goal", 150, 0, 0);
		view.keyPressed(257, false);
		check("a long text isn't cut short by clicking it, " + goal[0].length() + " left", goal[0].length() == 600);
		draw();
		click("Goal", 150, 0, 0);
		view.keyPressed(259, false);
		view.keyPressed(257, false);
		check("nor by changing it, " + goal[0].length() + " left", goal[0].length() == 599);
		goal[0] = "old";
		draw();
		click("Goal", 150, 0, 0);
		goal[0] = "changed by the mod";
		view.keyPressed(257, false);
		check("a box you didn't type in leaves the setting alone: " + goal[0], goal[0].equals("changed by the mod"));
		goal[0] = "";
		clipboard = "  250k\r\n";
		draw();
		click("Goal", 150, 0, 0);
		view.keyPressed(86, true);
		view.keyPressed(257, false);
		check("Ctrl+V pastes one line: \"" + goal[0] + "\"", goal[0].equals("250k"));
		draw();
		click("Goal", 150, 0, 0);
		view.keyPressed(67, true);
		view.keyPressed(256, false);
		check("Ctrl+C copies it", clipboard.equals("250k"));
		goal[0] = "100k";
		draw();
		click("Edit");
		check("Edit opens the mod's own menu", openedIn == chest.impls.get(0));

		// Moving, stacking, several at once
		Label title = label("Chest Timer");
		view.mouseClicked(title.x + 2, title.y + 2, 0);
		view.mouseDragged(title.x + 2 - 100, title.y + 2 + 60, 0);
		view.mouseReleased(0, 0, 0);
		draw();
		Label moved = label("Chest Timer");
		check("an island drags by its top", moved.x == title.x - 100 && moved.y == title.y + 60);
		view.mouseClicked(moved.x + 2, moved.y + 2, 0);
		view.mouseDragged(-5000, 5000, 0);
		view.mouseReleased(0, 0, 0);
		draw();
		check("it can't be lost off the screen", shows("Chest Timer") && label("Chest Timer").y < h);
		view.closeIslands();
		draw();
		view.open(chest);
		draw();
		view.open(powder);
		draw();
		check("two islands open", view.isOpen(chest) && view.isOpen(powder) && shows("Close all"));
		view.select(Topics.GENERAL, null);
		draw();
		check("they stay open in another category", view.isOpen(chest) && view.isOpen(powder));
		view.select(Topics.MINING, null);
		draw();

		// The one at the back comes forward when you click it, and nothing under an island gets its clicks
		Label back = label("Chest Timer");
		view.mouseClicked(back.x + 2, back.y + 2, 0);
		view.mouseReleased(0, 0, 0);
		draw();
		check("clicking an island brings it to the front", screen.labels.lastIndexOf(label("Chest Timer")) > screen.labels.lastIndexOf(label("Powder Tracker")));
		view.open(powder);
		draw();
		Label card = label("Area Walls"), over = label("Powder Tracker");
		view.mouseClicked(over.x + 2, over.y + 2, 0);
		view.mouseDragged(card.x - 20, card.y - 24, 0);
		view.mouseReleased(0, 0, 0);
		draw();
		boolean before = walls.isOn();
		view.mouseClicked(card.x + 2, card.y + 3, 0);
		view.mouseReleased(0, 0, 0);
		check("clicks don't go through an island", walls.isOn() == before);

		// A feature two mods have
		check("it asks which mod", shows("SkyHanni") && shows("Skyblocker"));
		click("Skyblocker");
		check("picking a mod runs that one", powder.active().size() == 1 && powder.active().get(0).mod.id.equals("skyblocker"));
		check("only the picked mod's options are left", !shows("Only when Grinding"));
		click("SkyHanni");
		check("picking the other swaps them", powder.active().size() == 1 && powder.active().get(0).mod.id.equals("skyhanni"));
		check("its options come back", shows("Only when Grinding"));
		for (Impl impl : powder.impls) impl.toggle.setBoolean(true);
		draw();
		check("both on is a conflict", powder.conflicting() && shows("Conflicts"));
		click("Conflicts");
		check("the conflicts list opens", shows("# Conflicts"));
		view.select(Topics.MINING, null);
		powder.turnOff();

		// Coming back from a mod's menu keeps the islands
		lib = build(count, goal);
		view.libraryChanged();
		draw();
		check("islands survive a rebuild", view.isOpen(feature("Chest Timer")) && view.isOpen(feature("Powder Tracker")));

		// Esc steps back one thing at a time
		view.show(HubView.Popup.CHANGES);
		draw();
		check("the changes list opens", shows("Changes this session"));
		check("Esc closes the popup first", view.escape() && view.isOpen(feature("Powder Tracker")));
		for (char c : "chest".toCharArray()) view.charTyped(c);
		draw();
		check("typing searches", shows("# Search") && shows("Chest Timer"));
		check("Esc clears the search", view.escape());
		check("then the front island", view.escape() && !view.isOpen(feature("Powder Tracker")) && view.isOpen(feature("Chest Timer")));
		check("then the other", view.escape() && !view.isOpen(feature("Chest Timer")));
		check("and then the menu", !view.escape());

		// A word that's only in an option's description
		view.setSearch("which colour");
		draw();
		check("the card shows which option matched", shows("Chest Color: Which colour.") && !shows("Powder Tracker"));
		click("Chest Timer");
		check("its island opens at that option", view.isOpen(feature("Chest Timer")) && shows("Chest Color"));
		view.setSearch("");
		view.closeIslands();

		view.open(feature("Chest Timer"));
		view.open(feature("Powder Tracker"));
		draw();
		click("Close all");
		check("Close all closes them", !view.isOpen(feature("Chest Timer")) && !view.isOpen(feature("Powder Tracker")));

		// The More menu and what's in it
		for (String item : new String[] {"Mods", "Backups"}) {
			click("More");
			click(item);
			check(item + " opens", shows("Close"));
			click("Close");
		}
		click("More");
		click("Mods");
		click("Skyblocker");
		check("one mod's features only", shows("Only Skyblocker") && !shows("Area Walls") && shows("Powder Tracker"));
		click("Only Skyblocker");
		check("and every mod's again", shows("Area Walls"));
		click("Area Walls", 0, 0, 1);
		click("Move to another category...");
		check("the move picker opens", shows("Move Area Walls"));
		view.escape();

		// Every size the game allows: nothing throws, the island is on screen and its X closes it
		for (int[] size : new int[][] {{320, 240}, {427, 240}, {480, 270}, {512, 300}, {599, 337}, {640, 360}, {960, 540}, {1920, 1080}}) {
			w = size[0];
			h = size[1];
			String at = " at " + w + "x" + h;
			Feature f = feature("Chest Timer");
			view.open(f);
			draw();
			Label top = label("Chest Timer");
			check("the island is on screen" + at, top != null && top.y > 0 && top.y < h - 60);
			if (top == null) continue;
			int left = top.x - 42;
			check("all of it" + at, left >= 0 && left + 208 <= w);
			view.open(feature("Powder Tracker"));
			draw();
			click("Close all");
			check("Close all can be reached" + at, !view.isOpen(f));
			view.open(f);
			draw();
			view.mouseClicked(left + 208 - 12, top.y + 4, 0);
			view.mouseReleased(0, 0, 0);
			draw();
			check("its X closes it" + at, !view.isOpen(f));
		}
		// Resizing the game puts the islands beside the menu again
		w = 640;
		h = 360;
		view.open(feature("Chest Timer"));
		draw();
		w = 1280;
		h = 720;
		draw();
		check("islands follow a resize", label("Highlight Chests").x > label("More").x);
		w = 640;
		h = 360;
		dropdowns();
		home();
		System.out.println(failures == 0 ? "ALL VIEW TESTS PASSED" : failures + " FAILED");
		if (failures > 0) System.exit(1);
	}
}
