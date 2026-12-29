package settingshub.core;

import java.nio.file.Path;
import java.util.Properties;

/** How the menu itself behaves, kept in config/oneforall/menu.properties. Set on its Home page. */
public final class Options {
	/** Open where you left off instead of on Home. */
	public static boolean startWhereLeft;
	public static boolean autoBackup = true;
	/** Ask GitHub once per game whether there's a newer version. */
	public static boolean checkUpdates = true;
	/** The page that was open last, as the menu writes it. */
	public static String lastPage = "";

	private static Path file;

	private Options() {}

	public static void init(Path configDir) {
		file = configDir.resolve("oneforall").resolve("menu.properties");
		startWhereLeft = false;
		autoBackup = true;
		checkUpdates = true;
		lastPage = "";
		Properties p = Store.properties(file);
		startWhereLeft = Store.bool(p, "startWhereLeft", false);
		autoBackup = Store.bool(p, "autoBackup", true);
		checkUpdates = Store.bool(p, "checkUpdates", true);
		lastPage = p.getProperty("lastPage", "");
	}

	public static void save() {
		if (file == null) return;
		Properties p = new Properties();
		p.setProperty("startWhereLeft", Boolean.toString(startWhereLeft));
		p.setProperty("autoBackup", Boolean.toString(autoBackup));
		p.setProperty("checkUpdates", Boolean.toString(checkUpdates));
		p.setProperty("lastPage", lastPage);
		Store.save(file, p, "One For All menu");
	}

	/** Remembers the page, writing the file only when it's needed. */
	public static void leftAt(String page) {
		if (page.equals(lastPage)) return;
		lastPage = page;
		if (startWhereLeft) save();
	}
}
