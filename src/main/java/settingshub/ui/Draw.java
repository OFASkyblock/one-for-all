package settingshub.ui;

import java.util.List;
import java.util.Map;

/**
 * The few drawing calls the hub makes. The game implements them over Minecraft's GUI graphics
 * ({@link GuiDraw}); a preview tool implements them with Java2D to render the same screen to an
 * image without starting the game. Coordinates are GUI pixels, colours are ARGB.
 */
public interface Draw {
	/** Text and the room it had. {@code count} is how many lines at most, 0 for one that's cut. */
	record Fitted(String text, int max, int count) {}

	/**
	 * Remembers text that was cut or wrapped to fit, because the same lines are drawn frame after
	 * frame and measuring them is most of the work. Null for one that doesn't.
	 */
	default Map<Fitted, List<String>> memory() {
		return null;
	}

	/** Filled rectangle from (x0, y0) to (x1, y1), exclusive. */
	void fill(int x0, int y0, int x1, int y1, int argb);

	/** Filled rectangle fading from {@code top} to {@code bottom}. */
	void gradient(int x0, int y0, int x1, int y1, int top, int bottom);

	/** One line of text in the game font, top-left at (x, y). */
	void text(String s, int x, int y, int argb, boolean bold, boolean shadow);

	int width(String s, boolean bold);

	/** A vanilla item's 16 x 16 icon, by registry path ("diamond_pickaxe"). */
	void item(String id, int x, int y);

	/** The same icon blown up to {@code size} pixels, kept blocky. */
	void item(String id, int x, int y, int size);

	/** One line of shadowed text at twice the normal size. It's 2 x {@link #width} wide. */
	void title(String s, int x, int y, int argb);

	/** One For All's logo, {@code size} pixels square. */
	void logo(int x, int y, int size);

	/** Clips everything until {@link #endClip()} to the rectangle. Calls don't nest. */
	void clip(int x0, int y0, int x1, int y1);

	void endClip();

	/** A tooltip at the mouse, drawn on top of everything after this frame. */
	void tooltip(List<String> lines, int x, int y);
}
