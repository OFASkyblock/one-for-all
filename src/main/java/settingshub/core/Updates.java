package settingshub.core;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Looks whether GitHub has a newer One For All. Only says so: it never downloads anything. */
public final class Updates {
	private static final String LATEST = "https://api.github.com/repos/OFASkyblock/one-for-all/releases/latest";
	private static final Pattern TAG = Pattern.compile("\"tag_name\"\\s*:\\s*\"v?(\\d+(?:\\.\\d+)*)\"");

	private static boolean asked;
	private static volatile String latest;

	private Updates() {}

	/** Once per game, the first time the menu opens. */
	public static void checkOnce() {
		if (asked || !Options.checkUpdates) return;
		asked = true;
		Web.background("One For All update check", () -> {
			try {
				read(Web.get(LATEST, 2_000_000));
			} catch (Exception e) {
				Hub.LOG.info("[One For All] couldn't check for a newer version: {}", Setting.describe(e));
			}
		});
	}

	public static void read(String json) {
		Matcher m = TAG.matcher(json);
		latest = m.find() ? m.group(1) : null;
	}

	/** The newer version there is, null when you have the latest or it isn't known. */
	public static String newerThan(String version) {
		String found = latest;
		return Options.checkUpdates && found != null && compare(found, version) > 0 ? found : null;
	}

	/** "1.10.0" is newer than "1.9". */
	public static int compare(String a, String b) {
		String[] x = a.split("[^0-9]+"), y = b.split("[^0-9]+");
		for (int i = 0; i < Math.max(x.length, y.length); i++) {
			int d = Integer.compare(part(x, i), part(y, i));
			if (d != 0) return d;
		}
		return 0;
	}

	private static int part(String[] parts, int i) {
		if (i >= parts.length || parts[i].isEmpty() || parts[i].length() > 8) return 0;
		return Integer.parseInt(parts[i]);
	}
}
