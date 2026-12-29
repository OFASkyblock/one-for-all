package settingshub.core;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Zips the config files of your Skyblock mods into config/oneforall/backups, and puts one back.
 *
 * A restore can't happen while the game runs: the mods hold their settings in memory and write
 * them back over the files when they save, which they also do on quitting. So restoring only
 * leaves a note, and {@link #applyPendingRestore} unpacks the backup at the next launch, before
 * any mod has read its config. It first backs up what it's about to replace.
 *
 * No Minecraft classes here: the restore runs from Fabric's pre-launch, before the game loads.
 */
public final class Backups {
	private static final Logger LOG = LoggerFactory.getLogger("One For All");
	private static final DateTimeFormatter STAMP = DateTimeFormatter.ofPattern("yyyy-MM-dd_HH-mm-ss", Locale.ROOT);
	private static final String MARKER = "restore-on-launch.txt";
	/** Drop logs and the like can grow large and aren't settings. */
	private static final long MAX_FILE = 5L * 1024 * 1024;
	private static final int KEEP_AUTO = 5;
	/** Settings files. Downloaded data (item repos, caches, images) is left out. */
	private static final java.util.Set<String> KINDS = java.util.Set.of(
			"json", "json5", "jsonc", "toml", "txt", "cfg", "conf", "properties", "yml", "yaml", "ini", "snbt", "nbt", "dat");

	public record Backup(String name, long size, long modified, boolean auto) {}

	private static Path configDir;
	private static boolean autoDone;

	private Backups() {}

	public static void init(Path dir) {
		configDir = dir.toAbsolutePath().normalize();
	}

	public static boolean available() {
		return configDir != null;
	}

	private static Path folder() {
		return configDir.resolve("oneforall").resolve("backups");
	}

	/** The top-level entries in config/ that belong to these mods (their folder, their files). */
	static List<Path> filesOf(Collection<String> modIds) throws IOException {
		List<Path> out = new ArrayList<>();
		try (Stream<Path> top = Files.list(configDir)) {
			for (Path path : top.toList()) {
				String name = path.getFileName().toString().toLowerCase(Locale.ROOT);
				if (name.startsWith("oneforall")) continue;
				for (String id : modIds) {
					String lower = id.toLowerCase(Locale.ROOT);
					if (name.equals(lower) || name.startsWith(lower + ".") || name.startsWith(lower + "-") || name.startsWith(lower + "_")) {
						out.add(path);
						break;
					}
				}
			}
		}
		return out;
	}

	/** What a backup would hold, as paths under config/, for showing. */
	public static List<String> covered(Collection<String> modIds) {
		List<String> out = new ArrayList<>();
		if (configDir == null) return out;
		try {
			for (Path path : filesOf(modIds)) out.add(path.getFileName() + (Files.isDirectory(path) ? "/" : ""));
		} catch (IOException e) {
			LOG.warn("[One For All] couldn't list config files", e);
		}
		out.sort(String.CASE_INSENSITIVE_ORDER);
		return out;
	}

	/** @return the backup's file name */
	public static synchronized String create(Collection<String> modIds, boolean auto) throws IOException {
		Files.createDirectories(folder());
		String name = LocalDateTime.now().format(STAMP) + (auto ? "-auto" : "") + ".zip";
		Path zip = folder().resolve(name);
		int n = 1;
		while (Files.exists(zip)) zip = folder().resolve(name.replace(".zip", "-" + (n++) + ".zip"));
		// Written under another name first, so a game closed halfway never leaves a broken backup
		Path part = zip.resolveSibling(zip.getFileName() + ".part");
		try (ZipOutputStream out = new ZipOutputStream(Files.newOutputStream(part))) {
			for (Path root : filesOf(modIds)) add(out, root, false);
		} catch (IOException | RuntimeException e) {
			Files.deleteIfExists(part);
			throw e;
		}
		Files.move(part, zip, StandardCopyOption.REPLACE_EXISTING);
		if (auto) prune();
		LOG.info("[One For All] backed up the configs of {} to {}", modIds, zip.getFileName());
		return zip.getFileName().toString();
	}

	/** @param all give up when a file can't be read, instead of leaving it out */
	private static void add(ZipOutputStream out, Path root, boolean all) throws IOException {
		List<Path> files;
		if (Files.isDirectory(root)) {
			try (Stream<Path> walk = Files.walk(root)) {
				files = walk.filter(Files::isRegularFile).toList();
			}
		} else {
			files = List.of(root);
		}
		for (Path file : files) {
			if (!isSetting(configDir.relativize(file))) continue;
			byte[] bytes;
			try {
				if (Files.size(file) > MAX_FILE) continue;
				bytes = Files.readAllBytes(file);
			} catch (IOException e) {
				// Gone since it was listed, or another program has it locked. The rest is still worth having
				if (all) throw e;
				LOG.warn("[One For All] left {} out of the backup, it couldn't be read: {}", configDir.relativize(file), e.toString());
				continue;
			}
			String entry = configDir.relativize(file).toString().replace('\\', '/');
			out.putNextEntry(new ZipEntry(entry));
			out.write(bytes);
			out.closeEntry();
		}
	}

	/**
	 * Whether a file under config/ looks like settings, not data the mod downloaded: SkyHanni and
	 * Skyblocker keep whole item repos in their config folders, thousands of files that the mod
	 * downloads again anyway.
	 */
	static boolean isSetting(Path relative) {
		int n = relative.getNameCount();
		for (int i = 0; i < n - 1; i++) {
			String dir = relative.getName(i).toString().toLowerCase(Locale.ROOT);
			if (dir.endsWith("repo") || dir.contains("cache") || dir.contains("backup") || dir.equals("logs") || dir.equals("log")
					|| dir.equals("temp") || dir.equals("tmp") || dir.startsWith(".")) return false;
		}
		String name = relative.getFileName().toString().toLowerCase(Locale.ROOT);
		int dot = name.lastIndexOf('.');
		return dot > 0 && KINDS.contains(name.substring(dot + 1));
	}

	/** Once per game session, the first time the hub opens: a backup before anything is changed. */
	public static void autoBackupOnce(Collection<String> modIds) {
		if (autoDone || configDir == null || modIds.isEmpty()) return;
		autoDone = true;
		List<String> ids = List.copyOf(modIds);
		Thread thread = new Thread(() -> {
			try {
				create(ids, true);
			} catch (IOException | RuntimeException e) {
				LOG.warn("[One For All] automatic backup failed", e);
			}
		}, "One For All backup");
		thread.setDaemon(true);
		thread.start();
	}

	private static void prune() throws IOException {
		List<Backup> autos = list().stream().filter(Backup::auto).toList();
		for (int i = KEEP_AUTO; i < autos.size(); i++) Files.deleteIfExists(folder().resolve(autos.get(i).name()));
	}

	/** Newest first. */
	public static List<Backup> list() {
		if (configDir == null || !Files.isDirectory(folder())) return List.of();
		try (Stream<Path> files = Files.list(folder())) {
			return files.filter(p -> p.getFileName().toString().endsWith(".zip")).map(p -> {
				try {
					return new Backup(p.getFileName().toString(), Files.size(p), Files.getLastModifiedTime(p).toMillis(),
							p.getFileName().toString().contains("-auto"));
				} catch (IOException e) {
					return null;
				}
			}).filter(b -> b != null).sorted(Comparator.comparingLong(Backup::modified).reversed()).toList();
		} catch (IOException e) {
			return List.of();
		}
	}

	/** Restores this backup the next time the game starts. */
	public static void restoreOnNextLaunch(String name) throws IOException {
		Files.createDirectories(configDir.resolve("oneforall"));
		Files.writeString(configDir.resolve("oneforall").resolve(MARKER), name, StandardCharsets.UTF_8);
	}

	public static String pendingRestore() {
		if (configDir == null) return null;
		Path marker = configDir.resolve("oneforall").resolve(MARKER);
		try {
			return Files.exists(marker) ? Files.readString(marker, StandardCharsets.UTF_8).trim() : null;
		} catch (IOException e) {
			return null;
		}
	}

	public static void cancelRestore() throws IOException {
		Files.deleteIfExists(configDir.resolve("oneforall").resolve(MARKER));
	}

	/** Runs at launch, before the mods read their configs. */
	public static void applyPendingRestore(Path dir) {
		configDir = dir.toAbsolutePath().normalize();
		String name = pendingRestore();
		if (name == null) return;
		try {
			cancelRestore();
			Path zip = folder().resolve(name).normalize();
			if (!zip.startsWith(folder()) || !Files.exists(zip)) {
				LOG.warn("[One For All] backup {} to restore wasn't found", name);
				return;
			}
			// Keep what's there now, in case the restore was a mistake
			List<String> roots = new ArrayList<>();
			for (String entry : entries(zip)) {
				String top = entry.split("/")[0];
				if (!roots.contains(top)) roots.add(top);
			}
			Files.createDirectories(folder());
			String stamp = LocalDateTime.now().format(STAMP);
			Path before = folder().resolve(stamp + "-before-restore.zip");
			for (int n = 1; Files.exists(before); n++) before = folder().resolve(stamp + "-" + n + "-before-restore.zip");
			try (ZipOutputStream out = new ZipOutputStream(Files.newOutputStream(before))) {
				for (String top : roots) {
					Path path = configDir.resolve(top).normalize();
					if (path.startsWith(configDir) && Files.exists(path)) add(out, path, true);
				}
			}
			int count = 0;
			try (ZipInputStream in = new ZipInputStream(Files.newInputStream(zip))) {
				for (ZipEntry entry; (entry = in.getNextEntry()) != null; ) {
					if (entry.isDirectory()) continue;
					Path target = configDir.resolve(entry.getName()).normalize();
					// Never outside config/, never into our own folder
					if (!target.startsWith(configDir) || target.startsWith(configDir.resolve("oneforall"))) continue;
					Files.createDirectories(target.getParent());
					copy(in, target);
					count++;
				}
			}
			LOG.info("[One For All] restored {} files from {} (the old ones are in {})", count, name, before.getFileName());
		} catch (IOException | RuntimeException e) {
			LOG.error("[One For All] restoring {} failed", name, e);
		}
	}

	private static List<String> entries(Path zip) throws IOException {
		List<String> out = new ArrayList<>();
		try (ZipInputStream in = new ZipInputStream(Files.newInputStream(zip))) {
			for (ZipEntry entry; (entry = in.getNextEntry()) != null; ) if (!entry.isDirectory()) out.add(entry.getName());
		}
		return out;
	}

	private static void copy(InputStream in, Path target) throws IOException {
		Path temp = target.resolveSibling(target.getFileName() + ".oneforall-tmp");
		try (OutputStream out = Files.newOutputStream(temp)) {
			in.transferTo(out);
		}
		Files.move(temp, target, StandardCopyOption.REPLACE_EXISTING);
	}

	public static String folderText() {
		return configDir == null ? "" : "config/oneforall/backups";
	}
}
