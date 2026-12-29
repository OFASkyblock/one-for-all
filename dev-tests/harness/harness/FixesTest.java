package harness;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import settingshub.adapter.ResourcefulConfigAdapter;
import settingshub.core.Backups;
import settingshub.core.Feature;
import settingshub.core.History;
import settingshub.core.Library;
import settingshub.core.ModEntry;
import settingshub.core.Options;
import settingshub.core.Prefs;
import settingshub.core.Setting;
import settingshub.core.Topic;
import settingshub.core.Topics;
import settingshub.tracker.MiningTracker;
import settingshub.tracker.MiningTracker.Resource;
import settingshub.tracker.TrackerConfig;

/** Things that were wrong once and shouldn't be again. */
final class FixesTest {
	private static int failures;

	private FixesTest() {}

	private interface Work {
		void run() throws Exception;
	}

	private static void check(String what, boolean ok) {
		if (ok) return;
		failures++;
		System.out.println("FAIL " + what);
	}

	private static void doesntThrow(String what, Work work) {
		try {
			work.run();
		} catch (Exception e) {
			check(what + ", but it threw " + e, false);
		}
	}

	private static TrackerConfig config() {
		try {
			var c = TrackerConfig.class.getDeclaredConstructor();
			c.setAccessible(true);
			return c.newInstance();
		} catch (ReflectiveOperationException e) {
			throw new IllegalStateException(e);
		}
	}

	private static void files() throws IOException {
		Path dir = Files.createTempDirectory("ofa");
		Path file = dir.resolve("oneforall/tracker.properties");
		Files.createDirectories(file.getParent());
		// A crash while it was being written can leave anything behind
		Files.writeString(file, "enabled=false\nhidden=\\u12");
		doesntThrow("a broken options file doesn't stop the game from starting", () -> config().load(dir));
		Files.writeString(file, "x=NaN\nscale=Infinity\ny=40\n");
		TrackerConfig c = config();
		c.load(dir);
		check("numbers that aren't one are ignored: " + c.x + " " + c.scale + " " + c.y, c.x == 1 && c.scale == 2 && c.y == 40);
		c.goals.set(Resource.RUBY, 5_000);
		c.goals.add(Resource.RUBY, 1_234);
		c.hidden.add(Resource.COAL);
		c.save();
		TrackerConfig again = config();
		again.load(dir);
		check("goals and hidden items survive a restart", again.goals.target(Resource.RUBY) == 5_000 && again.goals.progress(Resource.RUBY) == 1_234 && again.hidden.contains(Resource.COAL));
		try (Stream<Path> left = Files.list(file.getParent())) {
			check("nothing half-written is left lying around", left.count() == 1);
		}
	}

	private static void numbers() {
		fakerc.Numbers.setup();
		ModEntry mod = new ModEntry("numbers", "Numbers");
		new ResourcefulConfigAdapter().load(null, mod, null);
		Map<String, Setting> by = new HashMap<>();
		for (Setting s : mod.settings) by.put(s.name, s);
		Setting whole = by.get("Whole"), part = by.get("Part"), big = by.get("Big"), text = by.get("Text");
		check("a tenth reads as 0.1, not " + part.getText(), part.getText().equals("0.1"));
		check("25 million reads as 25000000, not " + big.getText(), big.getText().equals("25000000"));
		check("a text that was never set is empty, not \"" + text.getText() + "\"", text.getText().isEmpty());
		check("an ordinary number goes in", whole.setText("1,250") && whole.getText().equals("1250") && part.setText(".25") && part.getText().equals("0.25"));
		check("one too big for the setting is refused, not turned into " + whole.getText(), !whole.setText("5000000000") && whole.getText().equals("1250"));
		for (String odd : new String[] {"NaN", "Infinity", "1e999", "2d", "", "abc"}) {
			check("\"" + odd + "\" is refused", !big.setText(odd) && big.getText().equals("25000000"));
		}
	}

	private static void undo() {
		double[] v = {2};
		ModEntry mod = new ModEntry("one", "One");
		Setting s = Setting.slider(mod, "Fine", "", "", 0, 4, 0.0001, false, () -> v[0], x -> v[0] = x);
		mod.settings.add(s);
		History.clear();
		s.setNumber(3);
		s.setNumber(2.001);
		check("a small change that reads the same can still be undone", History.size() == 1);
		History.undoLast(List.of(mod));
		check("and goes back exactly: " + v[0], v[0] == 2);
		s.setNumber(3);
		s.setNumber(2);
		check("back where it started is no change", History.size() == 0);
	}

	private static void saving() {
		boolean[] v = {false}, broken = {true};
		ModEntry mod = new ModEntry("one", "One");
		Setting s = Setting.toggle(mod, "Enabled", "", "", () -> v[0], x -> v[0] = x);
		mod.setSaver(() -> {
			if (broken[0]) throw new IllegalStateException("disk full");
		});
		s.toggle();
		mod.save();
		check("a mod that can't be saved says so", mod.problem != null);
		broken[0] = false;
		mod.save();
		check("and stops saying so once it's saved", mod.problem == null && !mod.isDirty());

		boolean[] ready = {false};
		Setting late = Setting.toggle(mod, "Late", "", "", () -> {
			if (!ready[0]) throw new IllegalStateException("not loaded yet");
			return true;
		}, x -> {});
		check("a setting that can't be read says so", !late.getBoolean() && late.error != null);
		ready[0] = true;
		check("and stops once it can", late.getBoolean() && late.error == null);
	}

	private static long mined(String chat) {
		MiningTracker t = new TrackerTest.MiningTrackerAccess().make();
		t.resetBaselines(1_000);
		t.onInventory(Map.of("DIAMOND", 1), false, false, 1_050);
		t.onInventory(Map.of("DIAMOND", 1), false, false, 20_000);
		t.onChat(chat, 20_000);
		t.onInventory(Map.of("DIAMOND", 6), false, false, 21_000);
		return t.total(Resource.DIAMOND);
	}

	private static void stash() {
		for (String line : new String[] {"[MVP+] Someone: how do i empty my stash", "[312] ♲ [MVP++] Someone: stash is full lol", "Someone: stash",
				"Party > [VIP] Someone: my stash", "Guild > Someone [Officer]: stash", "From [MVP+] Someone: stash?", "You have 12 materials stashed away!"}) {
			check("still counting after \"" + line + "\", got " + mined(line), mined(line) == 5);
		}
		for (String line : new String[] {"From stash: Diamond", "You picked up 5 items from your material stash!", "You picked up all items from your item stash!"}) {
			check("not counting after \"" + line + "\", got " + mined(line), mined(line) == 0);
		}
		long start = System.nanoTime();
		mined("!".repeat(20_000) + " stash");
		mined("[a] ".repeat(5_000) + " stash");
		check("a strange long line doesn't hold up the game", System.nanoTime() - start < 1_000_000_000L);
		MiningTracker t = new TrackerTest.MiningTrackerAccess().make();
		t.resetBaselines(1_000);
		t.onInventory(Map.of("DIAMOND", 1), false, false, 1_050);
		t.onInventory(Map.of("DIAMOND", 1), true, false, 20_000);
		t.onInventory(Map.of("DIAMOND", 1), true, false, 30_000);
		t.onInventory(Map.of("DIAMOND", 65), false, false, 30_500);
		check("something bought, arriving right after a menu nothing moved in, isn't mined: " + t.total(Resource.DIAMOND), t.total(Resource.DIAMOND) == 0);
	}

	private static void backups() throws IOException {
		Path unreadable = Path.of("/proc/self/mem");
		if (!Files.exists(unreadable)) return;
		Path dir = Files.createTempDirectory("ofa").resolve("config");
		Files.createDirectories(dir.resolve("skyhanni"));
		Files.writeString(dir.resolve("skyhanni/config.json"), "{\"a\":1}");
		Files.createSymbolicLink(dir.resolve("skyhanni/locked.json"), unreadable);
		Backups.init(dir);
		doesntThrow("one file that can't be read doesn't stop the backup", () -> Backups.create(List.of("skyhanni"), false));
		check("the backup is there", Backups.list().size() == 1);
		try (Stream<Path> files = Files.list(dir.resolve("oneforall/backups"))) {
			check("no unfinished one is left", files.noneMatch(p -> p.toString().endsWith(".part")));
		}
		Files.delete(dir.resolve("skyhanni/locked.json"));
		Files.writeString(dir.resolve("skyhanni/config.json"), "{\"a\":2}");
		Backups.restoreOnNextLaunch(Backups.list().get(0).name());
		Backups.applyPendingRestore(dir);
		check("and it can be put back", Files.readString(dir.resolve("skyhanni/config.json")).equals("{\"a\":1}"));
	}

	/** What the menu remembers between frames has to notice changes. */
	private static void remembered() throws IOException {
		Prefs.init(Files.createTempDirectory("ofa"));
		boolean[] v = {false};
		ModEntry mod = new ModEntry("skyhanni", "SkyHanni"), other = new ModEntry("skyblocker", "Skyblocker");
		for (ModEntry m : List.of(mod, other)) {
			boolean[] own = {false};
			Setting s = Setting.toggle(m, "Powder Tracker", "", "", () -> own[0], x -> own[0] = x).place(List.of("Mining"), List.of());
			s.primary = true;
			m.settings.add(s);
		}
		Library lib = Library.build(List.of(mod, other));
		Feature f = lib.features.get(0);
		Topic from = f.place.topic();
		check("one feature from two mods in Mining", lib.features.size() == 1 && lib.count(Topics.MINING, null, null) == 1 && lib.conflicts(null).isEmpty());
		for (var impl : f.impls) impl.toggle.setBoolean(true);
		check("a clash shows right away", lib.conflicts(null).size() == 1);
		f.use(f.impls.get(0));
		check("and is gone right away", lib.conflicts(null).isEmpty());
		Topics.Place to = Topics.find(Topics.GARDEN.name, Topics.GARDEN.allSubs().get(0).name);
		Prefs.move(f, to);
		check("a moved feature is in its new place", lib.count(from, null, null) == 0 && lib.in(Topics.GARDEN, to.sub(), null).equals(List.of(f)) && lib.count(Topics.GARDEN, null, mod) == 1);
		Prefs.move(f, null);
		check("and back", lib.count(from, null, null) == 1 && lib.count(Topics.GARDEN, null, null) == 0);
	}

	static int run() {
		try {
			files();
			numbers();
			undo();
			saving();
			stash();
			backups();
			remembered();
			Options.init(Files.createTempDirectory("ofa"));
		} catch (Exception e) {
			failures++;
			System.out.println("FAIL " + e);
			e.printStackTrace(System.out);
		}
		System.out.println("  fixes: " + (failures == 0 ? "ok" : failures + " wrong"));
		return failures;
	}
}
