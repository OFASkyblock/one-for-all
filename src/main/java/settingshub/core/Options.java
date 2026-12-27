package settingshub.core;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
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
		if (!Files.exists(file)) return;
		Properties p = new Properties();
		try (Reader in = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
			p.load(in);
		} catch (IOException | IllegalArgumentException e) {
			Hub.LOG.warn("[One For All] couldn't read menu.properties", e);
			return;
		}
		startWhereLeft = Boolean.parseBoolean(p.getProperty("startWhereLeft", "false").trim());
		autoBackup = Boolean.parseBoolean(p.getProperty("autoBackup", "true").trim());
		checkUpdates = Boolean.parseBoolean(p.getProperty("checkUpdates", "true").trim());
		lastPage = p.getProperty("lastPage", "");
	}

	public static void save() {
		if (file == null) return;
		Properties p = new Properties();
		p.setProperty("startWhereLeft", Boolean.toString(startWhereLeft));
		p.setProperty("autoBackup", Boolean.toString(autoBackup));
		p.setProperty("checkUpdates", Boolean.toString(checkUpdates));
		p.setProperty("lastPage", lastPage);
		try {
			Files.createDirectories(file.getParent());
			try (Writer out = Files.newBufferedWriter(file, StandardCharsets.UTF_8)) {
				p.store(out, "One For All menu");
			}
		} catch (IOException e) {
			Hub.LOG.warn("[One For All] couldn't write menu.properties", e);
		}
	}

	/** Remembers the page, writing the file only when it's needed. */
	public static void leftAt(String page) {
		if (page.equals(lastPage)) return;
		lastPage = page;
		if (startWhereLeft) save();
	}
}
