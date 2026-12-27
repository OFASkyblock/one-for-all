package settingshub.core;

import java.util.ArrayList;
import java.util.List;

/**
 * Every change made from the hub while the game is running, so it can be undone. Quick repeats
 * on the same setting (dragging a slider, clicking through choices) count as one change, and a
 * change that ends where it started disappears. Changes made together (picking which mod runs
 * a feature switches several) share a batch and are undone together with Ctrl+Z.
 */
public final class History {
	private static final long MERGE_MS = 2500;
	private static final int MAX = 300;

	public static final class Change {
		public final Setting setting;
		final String key;
		public final Setting.Kind kind;
		final Object before;
		Object after;
		int steps;
		public final String beforeText;
		public String afterText;
		final int batch;
		long time;

		Change(Setting setting, Object before, Object after, String beforeText, String afterText, int steps, int batch) {
			this.setting = setting;
			this.key = setting.key();
			this.kind = setting.kind;
			this.before = before;
			this.after = after;
			this.beforeText = beforeText;
			this.afterText = afterText;
			this.steps = steps;
			this.batch = batch;
			this.time = System.currentTimeMillis();
		}
	}

	private static final List<Change> changes = new ArrayList<>();
	private static boolean replaying;
	private static int nextBatch = 1;
	private static int batch;

	private History() {}

	/** Changes made until {@link #end()} are undone as one. */
	public static void begin() {
		batch = nextBatch++;
	}

	public static void end() {
		batch = 0;
	}

	static void record(Setting s, Object before, Object after, String beforeText, String afterText, int steps) {
		if (replaying) return;
		long now = System.currentTimeMillis();
		Change last = changes.isEmpty() ? null : changes.get(changes.size() - 1);
		// Standalone changes (batch 0) each get their own negative id, so match those by sign
		boolean sameBatch = last != null && (batch == 0 ? last.batch < 0 : last.batch == batch);
		if (last != null && last.setting == s && sameBatch && now - last.time < MERGE_MS) {
			last.after = after;
			last.afterText = afterText;
			last.steps += steps;
			last.time = now;
			boolean back = s.kind == Setting.Kind.CYCLE ? last.steps == 0 || last.afterText.equals(last.beforeText)
					: last.afterText.equals(last.beforeText);
			if (back) changes.remove(changes.size() - 1);
			return;
		}
		changes.add(new Change(s, before, after, beforeText, afterText, steps, batch == 0 ? -(nextBatch++) : batch));
		// Never cut a batch in half: pasting a whole setup can be more than this on its own
		while (changes.size() > MAX && changes.get(0).batch != changes.get(changes.size() - 1).batch) changes.remove(0);
	}

	/** Oldest first. */
	public static List<Change> all() {
		return List.copyOf(changes);
	}

	public static int size() {
		return changes.size();
	}

	/** Undoes the last change, or the last group of changes made together. */
	public static boolean undoLast(List<ModEntry> mods) {
		if (changes.isEmpty()) return false;
		int last = changes.get(changes.size() - 1).batch;
		boolean any = false;
		for (int i = changes.size() - 1; i >= 0; i--) {
			if (changes.get(i).batch == last) any |= undo(changes.get(i), mods);
		}
		return any;
	}

	public static void undoAll(List<ModEntry> mods) {
		for (int i = changes.size() - 1; i >= 0; i--) undo(changes.get(i), mods);
	}

	/** Puts one setting back to how it was before the change. */
	public static boolean undo(Change change, List<ModEntry> mods) {
		Setting target = resolve(change, mods);
		changes.remove(change);
		if (target == null) return false;
		replaying = true;
		try {
			switch (change.kind) {
				case TOGGLE -> target.setBoolean((Boolean) change.before);
				case SLIDER -> target.restoreNumber((Double) change.before);
				case TEXT -> target.setText((String) change.before);
				case CYCLE -> {
					int back = -Integer.signum(change.steps);
					for (int i = 0; i < Math.abs(change.steps); i++) target.cycle(back);
				}
				default -> {
					return false;
				}
			}
			return target.error == null;
		} finally {
			replaying = false;
		}
	}

	/**
	 * The setting to write to: the same object if its mod is still loaded as it was, otherwise
	 * the matching setting after the hub re-read the mods (coming back from a mod's own menu).
	 */
	private static Setting resolve(Change change, List<ModEntry> mods) {
		for (ModEntry mod : mods) if (mod == change.setting.mod) return change.setting;
		for (ModEntry mod : mods) {
			if (!mod.id.equals(change.setting.mod.id)) continue;
			for (Setting s : mod.settings) if (s.key().equals(change.key)) return s;
		}
		return mods.isEmpty() ? change.setting : null;
	}

	public static void clear() {
		changes.clear();
	}
}
