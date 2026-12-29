package settingshub.ui;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** {@link Draw} over Minecraft's GUI graphics. One per screen; point it at each frame's graphics. */
public final class GuiDraw implements Draw {
	private static final Map<String, ItemStack> ITEMS = new HashMap<>();

	private static final Identifier LOGO = Identifier.fromNamespaceAndPath("oneforall", "icon.png");

	private final Font font;
	private GuiGraphicsExtractor g;

	/** How wide texts are, and how they were cut to fit. Forgotten now and then, in case the font changes. */
	private final Map<String, Integer> widths = new HashMap<>(), boldWidths = new HashMap<>();
	private final Map<Fitted, List<String>> fitted = new HashMap<>();
	private long forgottenAt;
	private static final long KEEP_MS = 5_000;
	private static final int KEEP = 4_000;

	public GuiDraw(Font font) {
		this.font = font;
	}

	public GuiDraw frame(GuiGraphicsExtractor g) {
		this.g = g;
		long now = System.currentTimeMillis();
		if (now - forgottenAt > KEEP_MS || now < forgottenAt || widths.size() > KEEP || fitted.size() > KEEP) {
			forgottenAt = now;
			widths.clear();
			boldWidths.clear();
			fitted.clear();
		}
		return this;
	}

	@Override
	public void fill(int x0, int y0, int x1, int y1, int argb) {
		if (x1 > x0 && y1 > y0) g.fill(x0, y0, x1, y1, argb);
	}

	@Override
	public void gradient(int x0, int y0, int x1, int y1, int top, int bottom) {
		if (x1 > x0 && y1 > y0) g.fillGradient(x0, y0, x1, y1, top, bottom);
	}

	@Override
	public void text(String s, int x, int y, int argb, boolean bold, boolean shadow) {
		if (s == null || s.isEmpty()) return;
		g.text(font, component(s, bold), x, y, argb, shadow);
	}

	@Override
	public int width(String s, boolean bold) {
		if (s == null || s.isEmpty()) return 0;
		Map<String, Integer> known = bold ? boldWidths : widths;
		Integer width = known.get(s);
		if (width == null) known.put(s, width = bold ? font.width(component(s, true)) : font.width(s));
		return width;
	}

	@Override
	public Map<Fitted, List<String>> memory() {
		return fitted;
	}

	private static Component component(String s, boolean bold) {
		return bold ? Component.literal(s).withStyle(ChatFormatting.BOLD) : Component.literal(s);
	}

	@Override
	public void item(String id, int x, int y) {
		ItemStack stack = ITEMS.computeIfAbsent(id, GuiDraw::lookup);
		if (!stack.isEmpty()) g.item(stack, x, y);
	}

	@Override
	public void item(String id, int x, int y, int size) {
		g.pose().pushMatrix();
		g.pose().translate(x, y);
		g.pose().scale(size / 16f, size / 16f);
		item(id, 0, 0);
		g.pose().popMatrix();
	}

	@Override
	public void title(String s, int x, int y, int argb) {
		g.pose().pushMatrix();
		g.pose().translate(x, y);
		g.pose().scale(2f, 2f);
		text(s, 0, 0, argb, false, true);
		g.pose().popMatrix();
	}

	@Override
	public void logo(int x, int y, int size) {
		g.blit(LOGO, x, y, x + size, y + size, 0f, 1f, 0f, 1f);
	}

	private static ItemStack lookup(String id) {
		try {
			Identifier key = id.contains(":") ? Identifier.parse(id) : Identifier.withDefaultNamespace(id);
			Item item = BuiltInRegistries.ITEM.getValue(key);
			// The item registry hands back air for names it doesn't know
			if (item == null || item == Items.AIR) item = Items.PAPER;
			return new ItemStack(item);
		} catch (RuntimeException e) {
			return new ItemStack(Items.PAPER);
		}
	}

	@Override
	public void clip(int x0, int y0, int x1, int y1) {
		g.enableScissor(x0, y0, Math.max(x0, x1), Math.max(y0, y1));
	}

	@Override
	public void endClip() {
		g.disableScissor();
	}

	@Override
	public void tooltip(List<String> lines, int x, int y) {
		if (lines == null || lines.isEmpty()) return;
		List<Component> out = new ArrayList<>(lines.size());
		boolean first = true;
		for (String line : lines) {
			// First line is the title, the rest read as grey detail like vanilla tooltips
			out.add(first ? Component.literal(line) : Component.literal(line).withStyle(ChatFormatting.GRAY));
			first = false;
		}
		g.setComponentTooltipForNextFrame(font, out, x, y);
	}
}
