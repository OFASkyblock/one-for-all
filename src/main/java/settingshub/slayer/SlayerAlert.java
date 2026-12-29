package settingshub.slayer;

import java.nio.file.Path;
import java.util.Properties;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import settingshub.core.Store;
import settingshub.ui.Draw;

/**
 * A line of text and a sound when your slayer quest spawns a miniboss. It goes by Hypixel's chat
 * message, so it only knows about your own. Options are in config/oneforall/slayer.properties.
 */
public final class SlayerAlert {
	public static final SlayerAlert INSTANCE = new SlayerAlert();

	/**
	 * "MINIBOSS! An Atoned Champion spawned!", and the older "SLAYER MINI-BOSS Atoned Champion has spawned!".
	 * Players' messages start with their name or rank, so nobody can set it off by typing it. Mods that
	 * stack repeated messages put a count at the end, like "(33)".
	 */
	private static final Pattern MINIBOSS = Pattern.compile("^\\s*(?:MINIBOSS!|SLAYER MINI-BOSS) (?:(?:An?|The) )?(.+?) (?:has )?spawned!(?: \\(\\d+\\))?\\s*$");
	/** Bold and this bright because there's no shadow or outline: darker reds get lost on stone. */
	private static final int COLOR = 0xFFF01818;

	public boolean enabled = true;
	/** Percent, 0 for no sound. */
	public double volume = 100;
	public double seconds = 2.5;
	public double scale = 1.5;
	/** Percent of the free space above the text. */
	public double y = 25;

	private Path file;
	/** The miniboss's name. */
	private String alert;
	private long until;
	private boolean test;

	/** Reads a chat message without its colours. Returns whether it set off the alert. */
	public boolean onChat(String plain, long now) {
		if (!enabled) return false;
		Matcher m = MINIBOSS.matcher(plain);
		if (!m.find()) return false;
		show(m.group(1), now);
		return true;
	}

	private void show(String name, long now) {
		alert = name;
		until = now + (long) (seconds * 1000);
	}

	/** The miniboss to show right now, or null. */
	public String current(long now) {
		if (alert != null && now >= until) alert = null;
		return alert;
	}

	/** Asks for an example, shown once the menu isn't in the way. */
	public void test() {
		test = true;
	}

	/** Shows the example if one was asked for. */
	public boolean pollTest(long now) {
		if (!test) return false;
		test = false;
		show("Atoned Champion", now);
		return true;
	}

	// ---- drawing ------------------------------------------------------------------------------

	public static final int HEIGHT = 8;

	/** Draws it centred on x = 0, from y = 0 down. */
	public static void draw(Draw d, String name) {
		String text = name + " spawned!";
		d.text(text, -d.width(text, true) / 2, 0, COLOR, true, false);
	}

	// ---- options ------------------------------------------------------------------------------

	public void load(Path configDir) {
		file = configDir.resolve("oneforall").resolve("slayer.properties");
		Properties p = Store.properties(file);
		enabled = Store.bool(p, "enabled", true);
		volume = Store.number(p, "volume", volume, 0, 100);
		seconds = Store.number(p, "seconds", seconds, 1, 10);
		scale = Store.number(p, "scale", scale, 1, 5);
		y = Store.number(p, "y", y, 0, 100);
	}

	public void save() {
		if (file == null) return;
		Properties p = new Properties();
		p.setProperty("enabled", Boolean.toString(enabled));
		p.setProperty("volume", Double.toString(volume));
		p.setProperty("seconds", Double.toString(seconds));
		p.setProperty("scale", Double.toString(scale));
		p.setProperty("y", Double.toString(y));
		Store.save(file, p, "One For All slayer miniboss alert");
	}
}
