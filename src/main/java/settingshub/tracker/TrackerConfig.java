package settingshub.tracker;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.EnumSet;
import java.util.Properties;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** The mining tracker's options, kept in config/oneforall/tracker.properties. */
public final class TrackerConfig {
	public static final TrackerConfig INSTANCE = new TrackerConfig();
	private static final Logger LOG = LoggerFactory.getLogger("One For All");

	public boolean enabled = true;
	public boolean onlyInMiningAreas = true;
	public boolean showPerHour = true;
	public boolean showTime = true;
	public boolean showCoins = true;
	/** Percent of the free space to the left and above the box, so it never goes off screen. */
	public double x = 1, y = 35;
	public double scale = 1;
	public final Set<MiningTracker.Resource> hidden = EnumSet.noneOf(MiningTracker.Resource.class);
	/** Saved in the same file, so progress survives restarts. */
	public final Goals goals = new Goals();

	private Path file;

	public void load(Path configDir) {
		file = configDir.resolve("oneforall").resolve("tracker.properties");
		if (!Files.exists(file)) return;
		Properties p = new Properties();
		try (Reader in = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
			p.load(in);
		} catch (IOException e) {
			LOG.warn("[One For All] couldn't read tracker.properties", e);
			return;
		}
		enabled = bool(p, "enabled", enabled);
		onlyInMiningAreas = bool(p, "onlyInMiningAreas", onlyInMiningAreas);
		showPerHour = bool(p, "showPerHour", showPerHour);
		showTime = bool(p, "showTime", showTime);
		showCoins = bool(p, "showCoins", showCoins);
		x = number(p, "x", x, 0, 100);
		y = number(p, "y", y, 0, 100);
		scale = number(p, "scale", scale, 0.5, 2);
		hidden.clear();
		for (String name : p.getProperty("hidden", "").split(",")) {
			for (MiningTracker.Resource r : MiningTracker.Resource.values()) if (r.name().equals(name.trim())) hidden.add(r);
		}
		goals.clearAll();
		for (MiningTracker.Resource r : MiningTracker.Resource.values()) {
			long target = whole(p, "goal." + r.name());
			if (target > 0) goals.restore(r, target, whole(p, "progress." + r.name()));
		}
		goals.saved();
	}

	public void save() {
		if (file == null) return;
		Properties p = new Properties();
		p.setProperty("enabled", Boolean.toString(enabled));
		p.setProperty("onlyInMiningAreas", Boolean.toString(onlyInMiningAreas));
		p.setProperty("showPerHour", Boolean.toString(showPerHour));
		p.setProperty("showTime", Boolean.toString(showTime));
		p.setProperty("showCoins", Boolean.toString(showCoins));
		p.setProperty("x", Double.toString(x));
		p.setProperty("y", Double.toString(y));
		p.setProperty("scale", Double.toString(scale));
		StringBuilder h = new StringBuilder();
		for (MiningTracker.Resource r : hidden) h.append(h.length() == 0 ? "" : ",").append(r.name());
		p.setProperty("hidden", h.toString());
		for (MiningTracker.Resource r : goals.set()) {
			p.setProperty("goal." + r.name(), Long.toString(goals.target(r)));
			p.setProperty("progress." + r.name(), Long.toString(goals.progress(r)));
		}
		goals.saved();
		try {
			Files.createDirectories(file.getParent());
			try (Writer out = Files.newBufferedWriter(file, StandardCharsets.UTF_8)) {
				p.store(out, "One For All mining tracker");
			}
		} catch (IOException e) {
			LOG.warn("[One For All] couldn't write tracker.properties", e);
		}
	}

	private static boolean bool(Properties p, String key, boolean fallback) {
		String v = p.getProperty(key);
		return v == null ? fallback : Boolean.parseBoolean(v.trim());
	}

	private static long whole(Properties p, String key) {
		try {
			String v = p.getProperty(key);
			return v == null ? 0 : Long.parseLong(v.trim());
		} catch (NumberFormatException e) {
			return 0;
		}
	}

	private static double number(Properties p, String key, double fallback, double min, double max) {
		try {
			String v = p.getProperty(key);
			return v == null ? fallback : Math.max(min, Math.min(max, Double.parseDouble(v.trim())));
		} catch (NumberFormatException e) {
			return fallback;
		}
	}
}
