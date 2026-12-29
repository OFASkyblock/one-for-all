package settingshub.core;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.zip.CRC32;
import java.util.zip.Deflater;
import java.util.zip.DeflaterOutputStream;
import java.util.zip.InflaterInputStream;

/**
 * Your setup as a code you can send to someone: "OFA1:" and then letters. It holds switches,
 * choices and numbers. Text you typed is never in it (that's where API keys, names and webhooks
 * are), and neither is anything the hub can't set itself, like colours, keys and lists.
 *
 * A setting is in there as a number made from its place and name, so the code stays short and
 * whoever pastes it sees the names their own mods use, not text somebody put in a code.
 */
public final class Share {
	private static final String START = "OFA1:";
	private static final Pattern CODE = Pattern.compile("OFA1:([A-Za-z0-9_-]+)");
	/** What Fabric allows as a mod id. */
	private static final Pattern MOD_ID = Pattern.compile("[a-z][a-z0-9_-]{1,63}");
	private static final int MAX_CODE = 300_000, MAX_BYTES = 1_000_000, MAX_SETTINGS = 30_000, MAX_LABEL = 60;
	/** A number on its own. Long ones are more likely an id of something. */
	private static final Pattern NUMBER = Pattern.compile("-?\\d{1,9}(?:[.,]\\d{1,6})?[kKmMbB%]?");
	private static final Pattern PRIVATE = Pattern.compile("\\b(?:api|key|token|password|secret|webhook|url|uuid|id|user|port|ip)\\b");

	private Share() {}

	/** A code that can't be used, with the reason to show. */
	public static final class Broken extends Exception {
		Broken(String message) {
			super(message);
		}
	}

	/** One setting the code would change. */
	public static final class Change {
		public final Setting setting;
		public final String before, after;
		final Object value;
		/** Left out by clicking its row. */
		public boolean skip;

		Change(Setting setting, String before, String after, Object value) {
			this.setting = setting;
			this.before = before;
			this.after = after;
			this.value = value;
		}
	}

	/**
	 * What pasting a code would do.
	 *
	 * @param same how many settings are already like that
	 * @param missing settings this game doesn't have, by mod, from a mod that's installed
	 * @param noMod how many settings are from mods that aren't installed, by mod id
	 */
	public record Plan(List<Change> changes, int same, Map<String, Integer> missing, Map<String, Integer> noMod) {}

	/** @param failed settings the mod refused or whose choice doesn't exist here */
	public record Result(int changed, List<Setting> failed) {}

	// ---- what can be shared --------------------------------------------------------------------

	/** Whether a setting can be in a code at all. */
	static boolean shareable(Setting s) {
		if (s.readOnly || s.personal) return false;
		// SkyHanni's debugging page
		if (!s.category.isEmpty() && s.category.get(0).equalsIgnoreCase("Dev")) return false;
		return switch (s.kind) {
			case TOGGLE, CYCLE -> true;
			// Where something is on screen, in pixels of one particular screen
			case SLIDER -> !position(s);
			case TEXT -> !position(s) && !PRIVATE.matcher(s.name.toLowerCase(Locale.ROOT)).find();
			default -> false;
		};
	}

	private static boolean position(Setting s) {
		String name = s.name.toLowerCase(Locale.ROOT);
		return name.equals("x") || name.equals("y") || name.endsWith(" x") || name.endsWith(" y");
	}

	private static int id(Setting s) {
		CRC32 crc = new CRC32();
		crc.update(s.key().getBytes(StandardCharsets.UTF_8));
		return (int) crc.getValue();
	}

	/** A mod's shareable settings by their number. Any two that can't be told apart are left out. */
	private static Map<Integer, Setting> byId(ModEntry mod) {
		// The window makes a code for every mod and category, so this is only worked out the first time
		if (mod.shareIds == null) mod.shareIds = Map.copyOf(ids(mod));
		return mod.shareIds;
	}

	private static Map<Integer, Setting> ids(ModEntry mod) {
		Map<Integer, Setting> out = new HashMap<>();
		Set<Integer> twice = new HashSet<>();
		for (Setting s : mod.settings) if (out.put(id(s), s) != null) twice.add(id(s));
		out.keySet().removeAll(twice);
		out.values().removeIf(s -> !shareable(s));
		return out;
	}

	// ---- making a code -------------------------------------------------------------------------

	/** @param count how many settings are in it */
	public record Code(String text, int count) {}

	/** @param only leave out everything that isn't one of these, null for every setting */
	public static Code make(List<ModEntry> mods, Collection<Setting> only) {
		Set<Setting> wanted = null;
		if (only != null) {
			wanted = java.util.Collections.newSetFromMap(new IdentityHashMap<>());
			wanted.addAll(only);
		}
		int count = 0;
		try {
			ByteArrayOutputStream bytes = new ByteArrayOutputStream();
			DataOutputStream out = new DataOutputStream(bytes);
			for (ModEntry mod : mods) {
				// The switches as two lists of numbers, then the ones that need a value written with them
				TreeMap<Long, Object> on = new TreeMap<>(), off = new TreeMap<>(), numbers = new TreeMap<>(), texts = new TreeMap<>();
				for (Map.Entry<Integer, Setting> e : byId(mod).entrySet()) {
					Setting s = e.getValue();
					if (wanted != null && !wanted.contains(s)) continue;
					long id = Integer.toUnsignedLong(e.getKey());
					// Read first: a setting that can't be read isn't shared as "off"
					String shown = s.display();
					if (s.error != null) continue;
					switch (s.kind) {
						case TOGGLE -> (s.getBoolean() ? on : off).put(id, true);
						case SLIDER -> {
							double v = s.getNumber();
							if (!Double.isNaN(v) && !Double.isInfinite(v)) numbers.put(id, v);
						}
						case CYCLE -> {
							if (!shown.isBlank() && shown.length() <= MAX_LABEL) texts.put(id, shown);
						}
						case TEXT -> {
							if (NUMBER.matcher(shown).matches()) texts.put(id, shown);
						}
						default -> {}
					}
				}
				int size = on.size() + off.size() + numbers.size() + texts.size();
				if (size == 0) continue;
				count += size;
				out.writeUTF(mod.id);
				ids(out, on);
				ids(out, off);
				ids(out, numbers);
				for (Object v : numbers.values()) number(out, (Double) v);
				ids(out, texts);
				for (Object v : texts.values()) out.writeUTF((String) v);
			}
			out.writeUTF("");
			byte[] body = bytes.toByteArray();
			CRC32 crc = new CRC32();
			crc.update(body);
			ByteArrayOutputStream packed = new ByteArrayOutputStream();
			Deflater deflater = new Deflater(Deflater.BEST_COMPRESSION);
			try (DataOutputStream zip = new DataOutputStream(new DeflaterOutputStream(packed, deflater))) {
				zip.writeInt((int) crc.getValue());
				zip.write(body);
			} finally {
				deflater.end();
			}
			return new Code(START + Base64.getUrlEncoder().withoutPadding().encodeToString(packed.toByteArray()), count);
		} catch (IOException e) {
			throw new IllegalStateException(e); // everything here is in memory
		}
	}

	/** Sorted, each as the distance from the one before: about three bytes instead of four. */
	private static void ids(DataOutputStream out, TreeMap<Long, Object> map) throws IOException {
		small(out, map.size());
		long last = 0;
		for (long id : map.keySet()) {
			small(out, id - last);
			last = id;
		}
	}

	private static List<Long> ids(DataInputStream in, int[] left) throws IOException {
		long n = small(in);
		left[0] -= (int) Math.min(n, Integer.MAX_VALUE / 2);
		if (n < 0 || left[0] < 0) throw new IOException("too many settings");
		List<Long> out = new ArrayList<>();
		long last = 0;
		for (long i = 0; i < n; i++) out.add(last += small(in));
		return out;
	}

	private static void small(DataOutputStream out, long v) throws IOException {
		while (v > 127) {
			out.writeByte((int) (v & 127) | 128);
			v >>>= 7;
		}
		out.writeByte((int) v);
	}

	private static long small(DataInputStream in) throws IOException {
		long v = 0;
		for (int shift = 0; shift < 35; shift += 7) {
			int b = in.readUnsignedByte();
			v |= (long) (b & 127) << shift;
			if (b < 128) return v;
		}
		throw new IOException("a number that's too long");
	}

	private static void number(DataOutputStream out, double v) throws IOException {
		boolean whole = v == Math.rint(v) && Math.abs(v) < 1_000_000_000;
		out.writeBoolean(whole);
		if (whole) out.writeInt((int) v);
		else out.writeDouble(v);
	}

	private static double number(DataInputStream in) throws IOException {
		return in.readBoolean() ? in.readInt() : in.readDouble();
	}

	// ---- reading one ---------------------------------------------------------------------------

	/** Whether there's a code somewhere in this text. */
	public static boolean hasCode(String text) {
		return text != null && text.contains(START);
	}

	/** Works out what a pasted code would change, without changing anything. */
	public static Plan read(String text, List<ModEntry> mods) throws Broken {
		if (!hasCode(text)) throw new Broken("There's no setup code in what you copied. Codes start with \"OFA1\".");
		if (text.length() > MAX_CODE) throw new Broken("That's too long to be a setup code.");
		Map<String, Map<Long, Object>> values = null;
		// As it is first, then as if something broke its line, which mail and some chats do
		for (String attempt : new String[] {text, text.replaceAll("\\s+", "")}) {
			Matcher m = CODE.matcher(attempt);
			if (values != null || !m.find()) continue;
			try {
				values = unpack(m.group(1));
			} catch (IOException | IllegalArgumentException e) {
				// The next way of reading it, or it's broken
			}
		}
		if (values == null) throw new Broken("The code is cut off or damaged. Copy all of it and try again.");

		List<Change> changes = new ArrayList<>();
		Map<String, Integer> missing = new LinkedHashMap<>(), noMod = new LinkedHashMap<>();
		int same = 0;
		for (Map.Entry<String, Map<Long, Object>> part : values.entrySet()) {
			ModEntry mod = null;
			for (ModEntry entry : mods) if (entry.id.equals(part.getKey())) mod = entry;
			if (mod == null) {
				noMod.put(part.getKey(), part.getValue().size());
				continue;
			}
			Map<Integer, Setting> here = byId(mod);
			Map<Setting, Object> found = new IdentityHashMap<>();
			for (Map.Entry<Long, Object> e : part.getValue().entrySet()) {
				Setting s = here.get((int) (long) e.getKey());
				if (s == null || !fits(s, e.getValue())) missing.merge(mod.name, 1, Integer::sum);
				else found.put(s, e.getValue());
			}
			// In the mod's own order, which is how the list reads best
			for (Setting s : mod.settings) {
				Object value = found.get(s);
				if (value == null) continue;
				if (value instanceof Double number) value = Math.max(s.min, Math.min(s.max, number));
				String before = s.display(), after = value instanceof Boolean on ? on ? "ON" : "OFF"
						: value instanceof Double number ? s.formatNumber(number) : (String) value;
				if (before.equals(after)) same++;
				else changes.add(new Change(s, before, after, value));
			}
		}
		return new Plan(changes, same, missing, noMod);
	}

	private static boolean fits(Setting s, Object value) {
		return switch (s.kind) {
			case TOGGLE -> value instanceof Boolean;
			case SLIDER -> value instanceof Double d && !d.isNaN() && !d.isInfinite();
			case CYCLE -> value instanceof String;
			case TEXT -> value instanceof String text && NUMBER.matcher(text).matches();
			default -> false;
		};
	}

	private static Map<String, Map<Long, Object>> unpack(String code) throws IOException {
		byte[] packed = Base64.getUrlDecoder().decode(code);
		byte[] all;
		try (InflaterInputStream in = new InflaterInputStream(new ByteArrayInputStream(packed))) {
			all = in.readNBytes(MAX_BYTES + 1);
		}
		if (all.length < 4 || all.length > MAX_BYTES) throw new IOException("not the right size");
		DataInputStream in = new DataInputStream(new ByteArrayInputStream(all));
		int sum = in.readInt();
		CRC32 crc = new CRC32();
		crc.update(all, 4, all.length - 4);
		if ((int) crc.getValue() != sum) throw new IOException("damaged");
		Map<String, Map<Long, Object>> out = new LinkedHashMap<>();
		int[] left = {MAX_SETTINGS};
		while (true) {
			String mod = in.readUTF();
			if (mod.isEmpty()) return out;
			if (out.size() >= 100 || !MOD_ID.matcher(mod).matches()) throw new IOException("not a mod");
			Map<Long, Object> values = new LinkedHashMap<>();
			for (long id : ids(in, left)) values.put(id, true);
			for (long id : ids(in, left)) values.put(id, false);
			for (long id : ids(in, left)) values.put(id, 0.0);
			for (Map.Entry<Long, Object> e : values.entrySet()) if (e.getValue() instanceof Double) e.setValue(number(in));
			for (long id : ids(in, left)) values.put(id, "");
			for (Map.Entry<Long, Object> e : values.entrySet()) if (e.getValue() instanceof String) e.setValue(plain(in.readUTF()));
			out.put(mod, values);
		}
	}

	/** Text from somebody else: no colour codes, nothing invisible, not too long. */
	private static String plain(String text) {
		String clean = text.replaceAll("§.?", "").replaceAll("[\\p{Cntrl}\\p{Cf}\\p{Zl}\\p{Zp}]", "").trim();
		return clean.length() > MAX_LABEL ? clean.substring(0, MAX_LABEL) : clean;
	}

	// ---- using one -----------------------------------------------------------------------------

	/** Makes the changes that weren't skipped, as one step for Ctrl+Z. */
	public static Result apply(Plan plan) {
		int changed = 0;
		List<Setting> failed = new ArrayList<>();
		History.begin();
		try {
			for (Change c : plan.changes()) {
				if (c.skip) continue;
				Setting s = c.setting;
				switch (s.kind) {
					case TOGGLE -> s.setBoolean((Boolean) c.value);
					case SLIDER -> s.setExact((Double) c.value);
					case TEXT -> s.setText((String) c.value);
					case CYCLE -> s.choose((String) c.value);
					default -> {}
				}
				boolean done = s.kind == Setting.Kind.SLIDER ? s.error == null : s.display().equals(c.after);
				if (done) changed++;
				else failed.add(s);
			}
		} finally {
			History.end();
		}
		return new Result(changed, failed);
	}
}
