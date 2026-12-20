package harness;

import java.util.List;
import java.util.Map;
import settingshub.core.Feature;
import settingshub.core.Library;
import settingshub.core.ModEntry;
import settingshub.core.Topics;
import settingshub.tracker.MiningTracker;
import settingshub.tracker.MiningTracker.PowderSource;
import settingshub.tracker.MiningTracker.Resource;
import settingshub.tracker.OwnSettings;
import settingshub.tracker.TrackerConfig;

/** The mining tracker's counting, without Minecraft. */
public final class TrackerTest {
	static int failures = 0;

	static void check(boolean ok, String what) {
		System.out.println((ok ? "  ok   " : "  FAIL ") + what);
		if (!ok) failures++;
	}

	public static void main(String[] args) {
		long t0 = 1_000_000;

		System.out.println("Sacks:");
		MiningTracker t = new MiningTrackerAccess().make();
		t.onSackAdded("Added items:\n  +120 Mithril (Mining Sack)\n  +7 Titanium (Mining Sack)\n  +2 Enchanted Diamond (Mining Sack)\n"
				+ "  +3 Rough Ruby Gemstone (Gemstone Sack)\n  +1,024 Gold Ingot (Mining Sack, Large Mining Sack)\n\nThis message can be disabled.", t0);
		check(t.total(Resource.MITHRIL) == 120 && t.total(Resource.TITANIUM) == 7, "mithril and titanium from the sack message");
		check(t.total(Resource.DIAMOND) == 320, "an Enchanted Diamond counts as 160 Diamonds: " + t.total(Resource.DIAMOND));
		check(t.total(Resource.GOLD) == 1024, "numbers with commas and items in two sacks");
		check(t.mined().equals(List.of(Resource.MITHRIL, Resource.TITANIUM, Resource.DIAMOND, Resource.GOLD)), "gemstones ignored, display order kept");
		t.onSackAdded("Added items:\n  -50 Mithril (Mining Sack)", t0);
		check(t.total(Resource.MITHRIL) == 120, "removals don't count");

		System.out.println("Inventory:");
		t = new MiningTrackerAccess().make();
		t.onInventory(Map.of("IRON_INGOT", 10), false, false, t0);
		check(t.total(Resource.IRON) == 0, "first look is only a starting point");
		t.onInventory(Map.of("IRON_INGOT", 40), false, false, t0 + 50);
		check(t.total(Resource.IRON) == 30, "picking up 30 iron");
		t.onInventory(Map.of("IRON_INGOT", 30, "ENCHANTED_IRON", 1), false, false, t0 + 100);
		check(t.total(Resource.IRON) == 180, "a compactor turning 160 iron into 1 Enchanted Iron while picking up 150 more adds 150, not 160 twice: " + t.total(Resource.IRON));
		t.onInventory(Map.of("IRON_INGOT", 0, "ENCHANTED_IRON", 1), false, false, t0 + 150);
		check(t.total(Resource.IRON) == 180, "dropping or selling items doesn't subtract");
		t.onInventory(Map.of("IRON_INGOT", 500, "ENCHANTED_IRON", 1), true, false, t0 + 200);
		check(t.total(Resource.IRON) == 180, "items from a chest or trade (menu open) don't count");
		t.onInventory(Map.of("IRON_INGOT", 500, "ENCHANTED_IRON", 1), false, false, t0 + 250);
		check(t.total(Resource.IRON) == 180, "and closing the menu doesn't count them either");

		System.out.println("Sack withdrawals and deposits:");
		t = new MiningTrackerAccess().make();
		t.onInventory(Map.of(), false, false, t0);
		t.onChat("Moved 64 Mithril from your Sacks to your inventory.", t0);
		t.onInventory(Map.of("MITHRIL_ORE", 64), false, false, t0 + 100);
		check(t.total(Resource.MITHRIL) == 0, "taking 64 Mithril out of your sacks isn't mining");
		t.onInventory(Map.of("MITHRIL_ORE", 74), false, false, t0 + 200);
		check(t.total(Resource.MITHRIL) == 10, "but mining 10 more right after is");
		t.onInventory(Map.of("MITHRIL_ORE", 74), false, false, t0 + 10_000);
		t.onInventory(Map.of("MITHRIL_ORE", 0), true, true, t0 + 11_000);
		t.onSackAdded("Added items:\n  +74 Mithril (Mining Sack)\n  +5 Mithril (Mining Sack)", t0 + 20_000);
		check(t.total(Resource.MITHRIL) == 15, "putting mined Mithril into a sack by hand isn't counted twice: " + t.total(Resource.MITHRIL));
		t.onSackAdded("Added items:\n  +20 Mithril (Mining Sack)", t0 + 200_000);
		check(t.total(Resource.MITHRIL) == 35, "the hand-deposit allowance runs out");

		System.out.println("Powder:");
		t = new MiningTrackerAccess().make();
		t.onPowder("Mithril", 35_000, PowderSource.SCOREBOARD, t0);
		check(t.total(Resource.MITHRIL_POWDER) == 0, "first powder reading is a starting point");
		t.onPowder("Mithril", 35_120, PowderSource.SCOREBOARD, t0 + 500);
		check(t.total(Resource.MITHRIL_POWDER) == 120, "powder gained");
		t.onPowder("Mithril", 35_000, PowderSource.TAB, t0 + 600);
		t.onPowder("Mithril", 35_120, PowderSource.TAB, t0 + 700);
		check(t.total(Resource.MITHRIL_POWDER) == 120, "the tab list is ignored while the scoreboard shows powder (no double count)");
		t.onPowder("Mithril", 5_000, PowderSource.SCOREBOARD, t0 + 1000);
		t.onPowder("Mithril", 5_050, PowderSource.SCOREBOARD, t0 + 1500);
		check(t.total(Resource.MITHRIL_POWDER) == 170, "spending powder on HotM resets the starting point");
		t.onPowder("Glacite", 1_000, PowderSource.TAB, t0 + 20_000);
		t.onPowder("Glacite", 1_300, PowderSource.TAB, t0 + 20_500);
		check(t.total(Resource.GLACITE_POWDER) == 300, "tab list is used when the scoreboard has no powder");
		t.onPowder("Gemstone", 10, PowderSource.SCOREBOARD, t0 + 30_000);
		t.onPowder("Gemstone", 9_000_000, PowderSource.SCOREBOARD, t0 + 30_500);
		check(t.total(Resource.GEMSTONE_POWDER) == 0, "a huge jump (profile switch) isn't counted");
		t.onPowder("Mithril", -1, PowderSource.SCOREBOARD, t0 + 31_000);
		t.onPowder("Mithril", 5_060, PowderSource.SCOREBOARD, t0 + 31_500);
		check(t.total(Resource.MITHRIL_POWDER) == 180, "unreadable numbers are skipped: " + t.total(Resource.MITHRIL_POWDER));

		System.out.println("Time and rates:");
		t = new MiningTrackerAccess().make();
		long now = t0;
		t.tick(now);
		for (int i = 0; i < 60; i++) {
			now += 1000;
			t.onSackAdded("Added items:\n  +10 Mithril (Mining Sack)", now);
			t.tick(now);
		}
		check(Math.abs(t.activeMs() - 59_000) <= 1000, "a minute of mining is about a minute: " + t.activeMs());
		double ph = t.perHour(Resource.MITHRIL);
		check(ph > 34_000 && ph < 38_000, "600 a minute is about 36,000 an hour: " + Math.round(ph));
		for (int i = 0; i < 300; i++) {
			now += 1000;
			t.tick(now);
		}
		check(t.activeMs() < 125_000 && !t.active(now), "the timer stops a minute after the last gain: " + t.activeMs());
		t.reset();
		check(t.mined().isEmpty() && t.activeMs() == 0, "reset");

		System.out.println("In the hub:");
		TrackerConfig.INSTANCE.enabled = true;
		ModEntry own = OwnSettings.entry("oneforall");
		Library lib = Library.build(List.of(own));
		Feature tracker = lib.features.stream().filter(f -> f.title.equals("Mining Tracker")).findFirst().orElse(null);
		check(lib.features.size() == 1 && tracker != null, "the tracker is one card: " + lib.features);
		if (tracker != null) {
			check(tracker.place.topic() == Topics.MINING, "in Mining: " + tracker.place.topic().name);
			check(tracker.hasToggle() && tracker.isOn(), "its switch is the Enabled setting");
			tracker.toggle();
			check(!TrackerConfig.INSTANCE.enabled, "and switching it changes the tracker");
			check(tracker.main().options.size() >= 18, "with its options inside: " + tracker.main().options.size());
		}

		System.out.println(failures == 0 ? "ALL PASSED" : failures + " FAILED");
		System.exit(failures == 0 ? 0 : 1);
	}

	/** Fresh trackers for each test, rather than the shared one. */
	static final class MiningTrackerAccess {
		MiningTracker make() {
			try {
				var c = MiningTracker.class.getDeclaredConstructor();
				c.setAccessible(true);
				return c.newInstance();
			} catch (ReflectiveOperationException e) {
				throw new IllegalStateException(e);
			}
		}
	}
}
