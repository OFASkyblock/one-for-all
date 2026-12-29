import java.awt.AlphaComposite;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import javax.imageio.ImageIO;
import settingshub.ui.Draw;

/** Draws the hub into an image with Minecraft's own font sheet and item textures, read from the game jar. */
final class PreviewDraw implements Draw {
	private static final BufferedImage LOGO;

	static {
		try {
			LOGO = ImageIO.read(PreviewDraw.class.getResource("/assets/oneforall/icon.png"));
		} catch (java.io.IOException e) {
			throw new java.io.UncheckedIOException(e);
		}
	}

	final BufferedImage image;
	final Graphics2D g;
	final int scale;
	private final ZipFile jar;
	private final BufferedImage font;
	private final int[] widths = new int[256];
	private final Map<String, BufferedImage> items = new HashMap<>();
	private List<String> tooltip;
	private int tipX, tipY;

	PreviewDraw(ZipFile jar, int w, int h, int scale) throws Exception {
		this.jar = jar;
		this.scale = scale;
		this.image = new BufferedImage(w * scale, h * scale, BufferedImage.TYPE_INT_ARGB);
		this.g = image.createGraphics();
		g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
		font = read("assets/minecraft/textures/font/ascii.png");
		int cell = font.getWidth() / 16;
		for (int c = 0; c < 256; c++) {
			int gx = (c % 16) * cell, gy = (c / 16) * cell;
			int right = -1;
			for (int x = cell - 1; x >= 0 && right < 0; x--) {
				for (int y = 0; y < cell; y++) {
					if ((font.getRGB(gx + x, gy + y) >>> 24) != 0) {
						right = x;
						break;
					}
				}
			}
			widths[c] = right + 1;
		}
		widths[' '] = 3;
	}

	private BufferedImage read(String path) throws Exception {
		ZipEntry entry = jar.getEntry(path);
		if (entry == null) return null;
		try (InputStream in = jar.getInputStream(entry)) {
			return ImageIO.read(in);
		}
	}

	private static final char MIDDOT = '\u00b7';

	private int advance(char c) {
		if (c == MIDDOT) return 2;
		return (c < 256 ? widths[c] : 5) + 1;
	}

	private final java.util.Map<Fitted, java.util.List<String>> fitted = new java.util.HashMap<>();

	public java.util.Map<Fitted, java.util.List<String>> memory() {
		return fitted;
	}

	@Override
	public void fill(int x0, int y0, int x1, int y1, int argb) {
		if (x1 <= x0 || y1 <= y0) return;
		g.setComposite(AlphaComposite.SrcOver);
		g.setColor(new java.awt.Color(argb, true));
		g.fillRect(x0 * scale, y0 * scale, (x1 - x0) * scale, (y1 - y0) * scale);
	}

	@Override
	public void gradient(int x0, int y0, int x1, int y1, int top, int bottom) {
		for (int y = y0; y < y1; y++) {
			float t = (y1 - y0) <= 1 ? 0 : (y - y0) / (float) (y1 - y0 - 1);
			fill(x0, y, x1, y + 1, mix(top, bottom, t));
		}
	}

	private static int mix(int a, int b, float t) {
		int[] out = new int[4];
		for (int i = 0; i < 4; i++) {
			int ca = (a >>> (24 - 8 * i)) & 0xFF, cb = (b >>> (24 - 8 * i)) & 0xFF;
			out[i] = Math.round(ca + (cb - ca) * t);
		}
		return out[0] << 24 | out[1] << 16 | out[2] << 8 | out[3];
	}

	@Override
	public void text(String s, int x, int y, int argb, boolean bold, boolean shadow) {
		if (shadow) {
			int r = ((argb >> 16) & 0xFF) / 4, gg = ((argb >> 8) & 0xFF) / 4, b = (argb & 0xFF) / 4;
			glyphs(s, x + 1, y + 1, (argb & 0xFF000000) | r << 16 | gg << 8 | b, bold);
		}
		glyphs(s, x, y, argb, bold);
	}

	private void glyphs(String s, int x, int y, int argb, boolean bold) {
		int cell = font.getWidth() / 16;
		int cx = x;
		java.awt.Color color = new java.awt.Color(argb, true);
		g.setColor(color);
		for (char c : s.toCharArray()) {
			if (c == MIDDOT) {
				// The game draws it from a sheet the preview doesn't load: a one-pixel dot at mid height
				g.fillRect(cx * scale, (y + 3) * scale, scale, scale);
				cx += advance(c);
				continue;
			}
			char ch = c < 256 ? c : '?';
			int gx = (ch % 16) * cell, gy = (ch / 16) * cell;
			for (int py = 0; py < cell; py++) {
				for (int px = 0; px < widths[ch]; px++) {
					if ((font.getRGB(gx + px, gy + py) >>> 24) == 0) continue;
					g.fillRect((cx + px) * scale, (y + py) * scale, scale, scale);
					if (bold) g.fillRect((cx + px + 1) * scale, (y + py) * scale, scale, scale);
				}
			}
			cx += advance(ch) + (bold ? 1 : 0);
		}
	}

	@Override
	public int width(String s, boolean bold) {
		int w = 0;
		for (char c : s.toCharArray()) w += advance(c == MIDDOT || c < 256 ? c : '?') + (bold ? 1 : 0);
		return w;
	}

	@Override
	public void title(String s, int x, int y, int argb) {
		java.awt.geom.AffineTransform before = g.getTransform();
		g.translate(x * scale, y * scale);
		g.scale(2, 2);
		text(s, 0, 0, argb, false, true);
		g.setTransform(before);
	}

	@Override
	public void logo(int x, int y, int size) {
		g.setComposite(AlphaComposite.SrcOver);
		g.drawImage(LOGO, x * scale, y * scale, size * scale, size * scale, null);
	}

	@Override
	public void item(String id, int x, int y) {
		item(id, x, y, 16);
	}

	@Override
	public void item(String id, int x, int y, int size) {
		BufferedImage icon = items.computeIfAbsent(id, key -> {
			for (String path : new String[] {"assets/minecraft/textures/item/" + key + ".png",
					"assets/minecraft/textures/item/" + key + "_00.png", "assets/minecraft/textures/block/" + key + ".png"}) {
				try {
					BufferedImage img = read(path);
					if (img != null) return img.getSubimage(0, 0, Math.min(16, img.getWidth()), Math.min(16, img.getWidth()));
				} catch (Exception ignored) {
				}
			}
			return null;
		});
		if (icon == null) {
			fill(x + 2, y + 2, x + size - 2, y + size - 2, 0xFF8A2BE2);
			return;
		}
		g.setComposite(AlphaComposite.SrcOver);
		g.drawImage(icon, x * scale, y * scale, size * scale, size * scale, null);
	}

	@Override
	public void clip(int x0, int y0, int x1, int y1) {
		g.setClip(x0 * scale, y0 * scale, (x1 - x0) * scale, (y1 - y0) * scale);
	}

	@Override
	public void endClip() {
		g.setClip(null);
	}

	@Override
	public void tooltip(List<String> lines, int x, int y) {
		tooltip = new ArrayList<>(lines);
		tipX = x;
		tipY = y;
	}

	/** Minecraft's tooltip look: dark box, purple border, first line white, the rest grey. */
	void finish() {
		if (tooltip == null) return;
		List<String> lines = new ArrayList<>();
		for (String line : tooltip) lines.addAll(wrap(line, 200));
		int w = 0;
		for (String line : lines) w = Math.max(w, width(line, false));
		int h = lines.size() * 10 - 2;
		int x = tipX + 12, y = tipY - 12;
		int max = image.getWidth() / scale;
		if (x + w + 4 > max) x = tipX - 16 - w;
		fill(x - 3, y - 4, x + w + 3, y - 3, 0xF0100010);
		fill(x - 3, y + h + 3, x + w + 3, y + h + 4, 0xF0100010);
		fill(x - 3, y - 3, x + w + 3, y + h + 3, 0xF0100010);
		fill(x - 4, y - 3, x - 3, y + h + 3, 0xF0100010);
		fill(x + w + 3, y - 3, x + w + 4, y + h + 3, 0xF0100010);
		gradient(x - 3, y - 2, x - 2, y + h + 2, 0x505000FF, 0x5028007F);
		gradient(x + w + 2, y - 2, x + w + 3, y + h + 2, 0x505000FF, 0x5028007F);
		fill(x - 3, y - 3, x + w + 3, y - 2, 0x505000FF);
		fill(x - 3, y + h + 2, x + w + 3, y + h + 3, 0x5028007F);
		for (int i = 0; i < lines.size(); i++) text(lines.get(i), x, y + i * 10, i == 0 ? 0xFFFFFFFF : 0xFFA8A8A8, false, true);
	}

	private List<String> wrap(String text, int max) {
		List<String> out = new ArrayList<>();
		StringBuilder line = new StringBuilder();
		for (String word : text.split(" ")) {
			String next = line.length() == 0 ? word : line + " " + word;
			if (width(next, false) > max && line.length() > 0) {
				out.add(line.toString());
				line = new StringBuilder(word);
			} else {
				line = new StringBuilder(next);
			}
		}
		if (line.length() > 0) out.add(line.toString());
		return out;
	}
}
