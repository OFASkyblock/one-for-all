package harness;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Random;
import settingshub.core.Feature;
import settingshub.core.History;
import settingshub.core.Library;
import settingshub.core.ModEntry;
import settingshub.core.News;
import settingshub.core.Options;
import settingshub.core.Setting;
import settingshub.core.Share;
import settingshub.core.Updates;
import settingshub.tracker.MiningTracker.Resource;
import settingshub.tracker.Prices;

/** Sharing a setup, what an update added, prices, and the check for a newer version. */
final class SetupTest {
	private static int failures;

	private SetupTest() {}

	private static void check(String what, boolean ok) {
		if (ok) return;
		failures++;
		System.out.println("FAIL " + what);
	}

	/** A mod with values that can be read back. */
	private static final class Fake {
		final ModEntry mod;
		final Map<String, Object> values = new java.util.HashMap<>();

		Fake(String id) {
			mod = new ModEntry(id, id.toUpperCase(java.util.Locale.ROOT));
			mod.version = "1.0.0";
		}

		Setting toggle(String group, String name, boolean on) {
			values.put(name, on);
			return add(group, Setting.toggle(mod, name, "", group, () -> (Boolean) values.get(name), v -> values.put(name, v)));
		}

		Setting slider(String group, String name, double min, double max, double v) {
			values.put(name, v);
			return add(group, Setting.slider(mod, name, "", group, min, max, 0.5, false, () -> (Double) values.get(name), x -> values.put(name, x)));
		}

		Setting cycle(String group, String name, List<String> all, String v) {
			values.put(name, v);
			return add(group, Setting.cycle(mod, name, "", group, () -> (String) values.get(name),
					d -> values.put(name, all.get(Math.floorMod(all.indexOf(values.get(name)) + d, all.size())))));
		}

		Setting text(String group, String name, String v) {
			values.put(name, v);
			return add(group, Setting.text(mod, name, "", group, () -> (String) values.get(name), t -> {
				values.put(name, t);
				return true;
			}));
		}

		private Setting add(String group, Setting s) {
			s.place(List.of("Mining"), List.of(group));
			mod.settings.add(s);
			return s;
		}
	}

	private static Fake sample(String id) {
		Fake f = new Fake(id);
		f.toggle("Box", "Enabled", true);
		f.toggle("Box", "Shadow", false);
		f.slider("Box", "Scale", 0, 10, 2.5);
		f.slider("Box", "Position X", 0, 2000, 813);
		f.cycle("Box", "Style", List.of("Small", "Big", "Huge"), "Huge");
		f.text("Box", "Minimum price", "100k");
		f.text("Box", "Hypixel API key", "123456");
		f.text("Box", "Nickname", "SomePlayer");
		return f;
	}

	private static Share.Plan read(String code, List<ModEntry> mods) {
		try {
			return Share.read(code, mods);
		} catch (Share.Broken e) {
			return null;
		}
	}

	private static void sharing() {
		Fake mine = sample("one");
		Share.Code code = Share.make(List.of(mine.mod), null);
		check("shares switches, sliders, choices and numbers only, got " + code.count(), code.count() == 5);

		Fake theirs = sample("one");
		check("the same setup changes nothing", read(code.text(), List.of(theirs.mod)).changes().isEmpty());
		theirs.values.putAll(Map.of("Enabled", false, "Scale", 9.0, "Style", "Small", "Minimum price", "5m", "Position X", 1.0, "Hypixel API key", "999", "Nickname", "Other"));
		Share.Plan plan = read("here you go " + code.text() + " have fun", List.of(theirs.mod));
		check("finds a code between other words", plan != null);
		if (plan == null) return;
		check("lists what's different: " + plan.changes().size(), plan.changes().size() == 4 && plan.same() == 1);
		check("nothing private or about positions in it", plan.changes().stream().noneMatch(c -> c.setting.name.matches("Position X|Hypixel API key|Nickname")));
		History.clear();
		Share.Result result = Share.apply(plan);
		check("applies all of it", result.changed() == 4 && result.failed().isEmpty());
		check("with the right values: " + theirs.values, theirs.values.get("Enabled").equals(true) && theirs.values.get("Scale").equals(2.5)
				&& theirs.values.get("Style").equals("Huge") && theirs.values.get("Minimum price").equals("100k") && theirs.values.get("Nickname").equals("Other"));
		History.undoLast(List.of(theirs.mod));
		check("and one undo takes it all back: " + theirs.values, theirs.values.get("Enabled").equals(false) && theirs.values.get("Scale").equals(9.0)
				&& theirs.values.get("Style").equals("Small") && theirs.values.get("Minimum price").equals("5m"));

		// Broken over lines, as mail does
		StringBuilder folded = new StringBuilder();
		for (int i = 0; i < code.text().length(); i += 30) folded.append(code.text(), i, Math.min(code.text().length(), i + 30)).append("\r\n");
		check("a code broken over lines", read(folded.toString(), List.of(theirs.mod)) != null);

		// The other side has another version, a choice that's gone, or not the mod at all
		Fake other = new Fake("one");
		other.toggle("Box", "Enabled", false);
		other.cycle("Box", "Style", List.of("Small", "Big"), "Small");
		other.slider("Box", "Shadow", 0, 1, 0);
		plan = read(code.text(), List.of(other.mod));
		check("settings that aren't there are counted: " + plan.missing(), plan.missing().equals(Map.of("ONE", 3)));
		result = Share.apply(plan);
		check("a choice that's gone fails and stays: " + other.values, result.changed() == 1 && result.failed().size() == 1 && other.values.get("Style").equals("Small"));
		check("a mod that isn't there is named", read(code.text(), List.of(sample("two").mod)).noMod().equals(Map.of("one", 5)));
		mine.values.put("Scale", 2.3333);
		other = sample("one");
		Share.apply(read(Share.make(List.of(mine.mod), null).text(), List.of(other.mod)));
		check("a value between a slider's steps arrives as it was: " + other.values.get("Scale"), other.values.get("Scale").equals(2.3333));
		other = sample("one");
		other.mod.settings.removeIf(s -> s.name.equals("Scale"));
		other.slider("Box", "Scale", 0, 2, 1);
		Share.apply(read(code.text(), List.of(other.mod)));
		check("a slider stays in its range", other.values.get("Scale").equals(2.0));

		Setting shadow = mine.mod.settings.get(1);
		check("only what was asked for", Share.make(List.of(mine.mod), List.of(shadow)).count() == 1);

		// Codes nobody should trust
		Random r = new Random(4);
		String good = code.text();
		int accepted = 0;
		for (int i = 0; i < 3000; i++) {
			StringBuilder bad = new StringBuilder(good);
			if (i % 3 == 0) bad.setLength(6 + r.nextInt(good.length() - 6));
			else for (int k = 0; k <= i % 4; k++) bad.setCharAt(5 + r.nextInt(good.length() - 5), "ABCxyz019-_".charAt(r.nextInt(11)));
			if (bad.toString().equals(good)) continue;
			try {
				Share.read(bad.toString(), List.of(mine.mod));
				accepted++;
			} catch (Share.Broken e) {
				// What should happen
			} catch (RuntimeException e) {
				check("a damaged code throws " + e, false);
			}
		}
		// The very end of a code is the zip's own checksum, which nothing reads
		check("damaged codes are refused, " + accepted + " weren't", accepted < 60);
		check("no code, nothing, something huge", read("hello", List.of()) == null && read("", List.of()) == null && read(null, List.of()) == null
				&& read("OFA1:", List.of()) == null && read("OFA1:" + "A".repeat(400_000), List.of()) == null);
		// A small code that unpacks to a lot
		try {
			java.io.ByteArrayOutputStream bytes = new java.io.ByteArrayOutputStream();
			try (java.util.zip.DeflaterOutputStream zip = new java.util.zip.DeflaterOutputStream(bytes)) {
				zip.write(new byte[60_000_000]);
			}
			check("a zip bomb is refused", read("OFA1:" + java.util.Base64.getUrlEncoder().withoutPadding().encodeToString(bytes.toByteArray()), List.of()) == null);
		} catch (java.io.IOException e) {
			check("made the zip bomb", false);
		}
	}

	private static Fake version(String version, int settings) {
		Fake f = new Fake("news");
		f.mod.version = version;
		f.toggle("Box", "Enabled", true).primary = true;
		for (int i = 0; i < settings; i++) f.toggle("Box", "Setting " + i, false);
		return f;
	}

	private static void news() throws Exception {
		Path dir = Files.createTempDirectory("ofa-news");
		News.init(dir);
		News.compare(List.of(version("1.0+mc26.2", 40).mod));
		check("nothing's new the first time", News.updates().isEmpty());

		// The game restarts with a newer version of the mod
		News.init(dir);
		Fake next = version("1.1+mc26.2", 43);
		News.compare(List.of(next.mod));
		check("an update's settings are new: " + News.updates(), News.updates().size() == 1 && News.updates().get(0).count() == 3
				&& News.updates().get(0).from().equals("1.0") && News.updates().get(0).to().equals("1.1"));
		check("the right ones", News.isNew(next.mod.settings.get(43)) && !News.isNew(next.mod.settings.get(40)));
		Feature box = Library.build(List.of(next.mod)).features.get(0);
		check("their feature is marked", News.isNew(box));

		News.init(dir);
		next = version("1.1+mc26.2", 43);
		News.compare(List.of(next.mod));
		check("still new after a restart", News.updates().size() == 1);
		News.init(dir);
		next = version("1.2", 44);
		News.compare(List.of(next.mod));
		check("two updates add up: " + News.updates(), News.updates().get(0).count() == 4 && News.updates().get(0).from().equals("1.0"));
		News.dismiss(next.mod);
		check("got it clears them", News.updates().isEmpty() && !News.isNew(next.mod.settings.get(44)));
		News.init(dir);
		News.compare(List.of(version("1.2", 44).mod));
		check("for good", News.updates().isEmpty());

		News.init(dir);
		News.compare(List.of(version("1.2", 46).mod));
		check("settings that only show up later in the same version aren't news", News.updates().isEmpty());
		Fake broken = version("1.3", 0);
		broken.mod.problem = "couldn't be read";
		News.compare(List.of(broken.mod));
		News.init(dir);
		News.compare(List.of(version("1.3", 46).mod));
		check("a mod that failed to load once isn't all new", News.updates().isEmpty());
		News.init(dir);
		News.compare(List.of(version("1.4", 200).mod));
		check("nearly everything new is another language, not news", News.updates().isEmpty());

		Files.writeString(dir.resolve("oneforall/seen/news.txt"), "x\n\n+\nv\n");
		News.init(dir);
		News.compare(List.of(version("1.4", 5).mod));
		check("a damaged file starts over", News.updates().isEmpty());
	}

	private static void options() throws Exception {
		Path dir = Files.createTempDirectory("ofa-options");
		Options.init(dir);
		check("defaults", !Options.startWhereLeft && Options.autoBackup && Options.checkUpdates);
		Options.startWhereLeft = true;
		Options.autoBackup = false;
		Options.leftAt("Mining\tCrystal Hollows");
		Options.init(dir);
		check("options are kept", Options.startWhereLeft && !Options.autoBackup && Options.lastPage.equals("Mining\tCrystal Hollows"));
		Options.startWhereLeft = false;
		Options.autoBackup = true;

		check("versions", Updates.compare("1.10.0", "1.9") > 0 && Updates.compare("1.4", "1.4.0") == 0 && Updates.compare("1.4.0", "1.4.1") < 0);
		check("nothing known yet", Updates.newerThan("1.0.0") == null);
		Updates.read("{\"html_url\":\"x\",\"tag_name\": \"v1.5.0\",\"name\":\"y\"}");
		check("a newer one", "1.5.0".equals(Updates.newerThan("1.4.0+mc26.2")) && Updates.newerThan("1.5.0+mc26.2") == null && Updates.newerThan("1.6.0") == null);
		Updates.read("<html>nope");
		check("an odd answer is no news", Updates.newerThan("1.0.0") == null);
	}

	private static String product(String id, double sell) {
		return "\"" + id + "\":{\"product_id\":\"" + id + "\",\"sell_summary\":[{\"amount\":1,\"pricePerUnit\":99999.0,\"orders\":1}],\"quick_status\":{\"productId\":\"" + id
				+ "\",\"sellPrice\":" + sell + ",\"sellVolume\":5,\"buyPrice\":777777.0}}";
	}

	private static void prices() {
		Prices p = Prices.INSTANCE;
		check("nothing known at first", !p.known() && p.of(Resource.RUBY) == 0);
		check("an error page is no prices", !p.load("<html>") && !p.load("{\"success\":false}") && !p.known());
		boolean ok = p.load("{\"success\":true,\"products\":{" + String.join(",", product("ROUGH_RUBY_GEM", 4), product("FINE_RUBY_GEM", 64_000),
				product("ENCHANTED_DIAMOND", 1000), product("DIAMOND", 5), product("BOOSTER_COOKIE", 9_000_000), product("ROUGH_JADE_GEM", 0.1)) + "}}");
		check("loads", ok && p.known());
		check("the form that pays best: " + p.of(Resource.RUBY), p.of(Resource.RUBY) == 10);
		check("an NPC when that pays more: " + p.of(Resource.DIAMOND) + " " + p.of(Resource.JADE), p.of(Resource.DIAMOND) == 8 && p.of(Resource.JADE) == 3);
		check("powder can't be sold", p.of(Resource.MITHRIL_POWDER) == 0);
		check("everything else can", java.util.Arrays.stream(Resource.values()).filter(r -> p.of(r) == 0).allMatch(r -> r.name().contains("POWDER")));
		List<String> shown = new ArrayList<>();
		for (double n : new double[] {0, 950.4, 1000, 12_400, 99_949, 99_950, 999_949, 999_950, 4_250_000, 12_340_000, 250_000_000, 1_200_000_000}) shown.add(Prices.coins(n));
		check("coins read well: " + shown, shown.equals(List.of("0", "950", "1k", "12.4k", "99.9k", "100k", "1M", "1M", "4.25M", "12.3M", "250M", "1.2B")));
	}

	static int run() throws Exception {
		sharing();
		news();
		options();
		prices();
		return failures;
	}
}
