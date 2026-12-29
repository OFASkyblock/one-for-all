package settingshub.core;

import java.io.IOException;
import java.io.Reader;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.List;
import java.util.Properties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Reads and writes the mod's own small files in config/oneforall. A file is written under another
 * name first and then swapped in, so a crash in the middle leaves the old one, not half a file.
 * A file that can't be read counts as not being there: it never stops the game from starting.
 */
public final class Store {
	private static final Logger LOG = LoggerFactory.getLogger("One For All");

	private Store() {}

	/** Empty when there's no such file or it's broken. */
	public static Properties properties(Path file) {
		Properties p = new Properties();
		if (file == null || !Files.exists(file)) return p;
		try (Reader in = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
			p.load(in);
			return p;
		} catch (IOException | IllegalArgumentException e) {
			// The second one is for a \\u that isn't followed by four digits
			LOG.warn("[One For All] couldn't read {}, using the defaults", file.getFileName(), e);
			return new Properties();
		}
	}

	public static void save(Path file, Properties p, String comment) {
		if (file == null) return;
		try {
			StringWriter text = new StringWriter();
			p.store(text, comment);
			write(file, text.toString().getBytes(StandardCharsets.UTF_8));
		} catch (IOException e) {
			LOG.warn("[One For All] couldn't write {}", file.getFileName(), e);
		}
	}

	public static List<String> lines(Path file) {
		try {
			return Files.exists(file) ? Files.readAllLines(file, StandardCharsets.UTF_8) : List.of();
		} catch (IOException e) {
			LOG.warn("[One For All] couldn't read {}", file.getFileName(), e);
			return List.of();
		}
	}

	public static void save(Path file, List<String> lines) {
		try {
			StringBuilder text = new StringBuilder();
			for (String line : lines) text.append(line).append('\n');
			write(file, text.toString().getBytes(StandardCharsets.UTF_8));
		} catch (IOException e) {
			LOG.warn("[One For All] couldn't write {}", file.getFileName(), e);
		}
	}

	private static void write(Path file, byte[] bytes) throws IOException {
		Files.createDirectories(file.getParent());
		Path temp = file.resolveSibling(file.getFileName() + ".tmp");
		Files.write(temp, bytes);
		try {
			Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
		} catch (AtomicMoveNotSupportedException e) {
			Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING);
		}
	}

	// ---- reading values ------------------------------------------------------------------------

	public static boolean bool(Properties p, String key, boolean fallback) {
		String v = p.getProperty(key);
		return v == null ? fallback : Boolean.parseBoolean(v.trim());
	}

	public static double number(Properties p, String key, double fallback, double min, double max) {
		try {
			String v = p.getProperty(key);
			double n = v == null ? fallback : Double.parseDouble(v.trim());
			return Double.isNaN(n) ? fallback : Math.max(min, Math.min(max, n));
		} catch (NumberFormatException e) {
			return fallback;
		}
	}
}
