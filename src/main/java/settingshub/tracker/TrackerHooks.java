package settingshub.tracker;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.fabric.api.client.message.v1.ClientSendMessageEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.fabricmc.fabric.api.event.client.player.ClientPlayerBlockBreakEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.scores.DisplaySlot;
import net.minecraft.world.scores.Objective;
import net.minecraft.world.scores.PlayerScoreEntry;
import net.minecraft.world.scores.PlayerTeam;
import net.minecraft.world.scores.Scoreboard;
import settingshub.core.Hub;
import settingshub.slayer.SlayerAlert;
import settingshub.ui.GuiDraw;

/**
 * Feeds the game's chat, inventory, tab list and scoreboard to {@link MiningTracker}, and draws its
 * box. Chat also goes to {@link SlayerAlert}, whose text and sound are here too.
 */
public final class TrackerHooks {
	private static final Pattern SCOREBOARD_POWDER = Pattern.compile("᠅ (Gemstone|Mithril|Glacite)(?: Powder)?: ([\\d,.]++)(?![kKmMbB])");
	private static final Pattern TAB_POWDER = Pattern.compile("^\\s*(Mithril|Gemstone|Glacite): ([\\d,.]+)\\s*$");
	private static final Pattern AREA = Pattern.compile("^\\s*Area: (.+?)\\s*$");

	private static final Pattern THOUSANDS = Pattern.compile("\\d{1,3}(?:\\.\\d{3})+");

	private static ClientLevel lastLevel;
	private static int ticks;
	/** The tab list's "Area:", null when there isn't one. */
	private static String island;
	/** What could be the location on the scoreboard. */
	private static final Set<String> zones = new HashSet<>();
	/** What the tracker's box says, worked out again a few times a second. */
	private static TrackerHud.Box box;
	private static long boxAt;
	private static GuiDraw draw;
	private static long lastGoalSave;

	private TrackerHooks() {}

	public static void register() {
		TrackerConfig config = TrackerConfig.INSTANCE;
		MiningTracker.INSTANCE.onGain(config.goals::add);
		ClientSendMessageEvents.COMMAND.register(command -> MiningTracker.INSTANCE.onCommand(command, System.currentTimeMillis()));
		ClientLifecycleEvents.CLIENT_STOPPING.register(mc -> {
			if (config.goals.dirty()) config.save();
		});
		ClientReceiveMessageEvents.GAME.register(TrackerHooks::onMessage);
		// SkyHanni's "Hide Sacks Change" and chat filters cancel the sack message; it still counts
		ClientReceiveMessageEvents.GAME_CANCELED.register(TrackerHooks::onMessage);
		// Blocks that break in one hit never count as "being broken"
		ClientPlayerBlockBreakEvents.AFTER.register((level, player, pos, state) -> dig(state));
		ClientTickEvents.END_CLIENT_TICK.register(mc -> {
			try {
				tick(mc);
			} catch (RuntimeException e) {
				failed("the tracker's tick", e);
			}
		});
		HudElementRegistry.attachElementBefore(VanillaHudElements.CHAT,
				Identifier.fromNamespaceAndPath(Hub.MOD_ID, "mining_tracker"), (g, delta) -> render(g));
		HudElementRegistry.attachElementBefore(VanillaHudElements.CHAT,
				Identifier.fromNamespaceAndPath(Hub.MOD_ID, "slayer_alert"), (g, delta) -> renderAlert(g));
	}

	/** "/ofa tracker debug": every counted gain is said in chat. Returns whether it's now on. */
	public static boolean toggleDebug() {
		MiningTracker t = MiningTracker.INSTANCE;
		if (t.debugging()) {
			t.debug(null);
			return false;
		}
		t.debug(line -> {
			Minecraft mc = Minecraft.getInstance();
			if (mc.player != null) mc.player.sendSystemMessage(Component.literal("§8[OFA debug]§7 " + line));
			Hub.LOG.info("[One For All] tracker: {}", line);
		});
		return true;
	}

	// ---- chat ---------------------------------------------------------------------------------

	private static void onMessage(Component message, boolean overlay) {
		if (overlay) return;
		long now = System.currentTimeMillis();
		String plain = strip(message.getString());
		// Apart, so trouble with one doesn't stop the other
		try {
			if (SlayerAlert.INSTANCE.onChat(plain, now)) ding();
		} catch (RuntimeException e) {
			failed("the slayer alert", e);
		}
		try {
			track(message, plain, now);
		} catch (RuntimeException e) {
			failed("the tracker, reading chat", e);
		}
	}

	private static final Set<String> FAILED = new HashSet<>();

	/** Says it in the log once. It would happen again every tick or message. */
	private static void failed(String what, RuntimeException e) {
		if (FAILED.add(what)) Hub.LOG.warn("[One For All] something went wrong in {}", what, e);
	}

	private static void track(Component message, String plain, long now) {
		MiningTracker t = MiningTracker.INSTANCE;
		if (plain.startsWith("[Sacks]")) {
			// The items are listed in the hover text of the "+N items" and "-N items" parts. Several
			// pieces of the text carry the same hover; the tracker reads one of each kind.
			List<Component> parts = new ArrayList<>();
			collect(message, parts, 0);
			List<String> hovers = new ArrayList<>();
			for (Component part : parts) {
				if (part.getStyle().getHoverEvent() instanceof HoverEvent.ShowText show) hovers.add(strip(show.value().getString()));
			}
			t.onSackHovers(hovers, now);
			return;
		}
		t.onChat(plain, now);
	}

	private static void collect(Component c, List<Component> out, int depth) {
		if (depth > 8) return;
		out.add(c);
		for (Component sibling : c.getSiblings()) collect(sibling, out, depth + 1);
	}

	// ---- every tick ---------------------------------------------------------------------------

	private static void tick(Minecraft mc) {
		MiningTracker t = MiningTracker.INSTANCE;
		long now = System.currentTimeMillis();
		if (mc.level != lastLevel) {
			lastLevel = mc.level;
			t.resetBaselines(now);
			island = null;
			zones.clear();
		}
		if (mc.player == null || mc.level == null) return;

		Screen screen = mc.gui.screen();
		if (screen == null && SlayerAlert.INSTANCE.pollTest(now)) ding();

		boolean menu = screen instanceof AbstractContainerScreen<?>;
		boolean sackMenu = menu && strip(screen.getTitle().getString()).toLowerCase(Locale.ROOT).contains("sack");
		t.onInventory(inventory(mc.player.getInventory()), menu, sackMenu, now);

		if (mc.gameMode != null && mc.gameMode.isDestroying() && mc.hitResult instanceof BlockHitResult hit) dig(mc.level.getBlockState(hit.getBlockPos()));

		t.onlyMining(TrackerConfig.INSTANCE.onlyInMiningAreas);
		if (++ticks % 10 == 0) {
			readScoreboard(mc.level.getScoreboard(), now);
			readTab(mc.getConnection(), now);
			t.onPlace(Places.kind(island, zones), now);
		}
		t.tick(now);
		goals(mc, now);
	}

	private static void dig(BlockState state) {
		if (!state.isAir()) MiningTracker.INSTANCE.onDig(BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath(), System.currentTimeMillis());
	}

	private static void goals(Minecraft mc, long now) {
		TrackerConfig c = TrackerConfig.INSTANCE;
		for (MiningTracker.Resource r : c.goals.pollReached()) {
			mc.player.sendSystemMessage(Component.literal("§6[One For All]§r Goal reached: §a"
					+ Goals.plain(c.goals.target(r)) + " " + r.label + "§r!"));
			c.save();
		}
		// Progress is saved once a minute, so a crash loses at most a minute of it
		if (c.goals.dirty() && now - lastGoalSave > 60_000) {
			lastGoalSave = now;
			c.save();
		}
	}

	/** The item data last seen in each slot, and the SkyBlock id in it if it's one that counts. */
	private static CustomData[] slotData = new CustomData[0];
	private static String[] slotIds = new String[0];

	private static Map<String, Integer> inventory(Inventory inv) {
		Map<String, Integer> counts = new HashMap<>();
		int size = inv.getContainerSize();
		if (slotData.length != size) {
			slotData = new CustomData[size];
			slotIds = new String[size];
		}
		for (int i = 0; i < size; i++) {
			ItemStack stack = inv.getItem(i);
			CustomData data = stack.isEmpty() ? null : stack.get(DataComponents.CUSTOM_DATA);
			if (data == null) continue;
			// Reading the id copies all of the item's data, and data that changes is a new object
			if (data != slotData[i]) {
				String id = data.copyTag().getStringOr("id", "");
				slotData[i] = data;
				slotIds[i] = MiningTracker.tracks(id) ? id : null;
			}
			if (slotIds[i] != null) counts.merge(slotIds[i], stack.getCount(), Integer::sum);
		}
		return counts;
	}

	private static void readScoreboard(Scoreboard board, long now) {
		Objective sidebar = board.getDisplayObjective(DisplaySlot.SIDEBAR);
		zones.clear();
		if (sidebar == null) return;
		for (PlayerScoreEntry entry : board.listPlayerScores(sidebar)) {
			if (entry.isHidden()) continue;
			PlayerTeam team = board.getPlayersTeam(entry.owner());
			String line = strip(PlayerTeam.formatNameForTeam(team, entry.ownerName()).getString());
			String zone = Places.zone(line);
			if (zone != null) zones.add(zone);
			Matcher m = SCOREBOARD_POWDER.matcher(line);
			if (m.find()) MiningTracker.INSTANCE.onPowder(m.group(1), number(m.group(2)), MiningTracker.PowderSource.SCOREBOARD, now);
		}
	}

	private static void readTab(ClientPacketListener connection, long now) {
		if (connection == null) return;
		Collection<PlayerInfo> infos = connection.getListedOnlinePlayers();
		// Hypixel orders the tab list by the hidden entry names
		List<PlayerInfo> sorted = new ArrayList<>(infos);
		sorted.sort(Comparator.comparing(p -> p.getProfile().name()));
		String foundArea = null;
		boolean inPowders = false;
		for (PlayerInfo info : sorted) {
			Component name = info.getTabListDisplayName();
			if (name == null) {
				inPowders = false;
				continue;
			}
			String line = strip(name.getString());
			Matcher a = AREA.matcher(line);
			if (a.matches()) foundArea = a.group(1);
			if (line.trim().startsWith("Powders")) {
				inPowders = true;
				continue;
			}
			if (inPowders) {
				Matcher m = TAB_POWDER.matcher(line);
				if (m.matches()) MiningTracker.INSTANCE.onPowder(m.group(1), number(m.group(2)), MiningTracker.PowderSource.TAB, now);
				else inPowders = false;
			}
		}
		island = foundArea;
	}

	// ---- drawing ------------------------------------------------------------------------------

	private static void render(GuiGraphicsExtractor g) {
		TrackerConfig c = TrackerConfig.INSTANCE;
		MiningTracker t = MiningTracker.INSTANCE;
		if (!c.enabled) return;
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null) return;
		long now = System.currentTimeMillis();
		if (!t.visible(now)) return;
		if (c.showCoins) Prices.INSTANCE.wanted(now);
		if (draw == null) draw = new GuiDraw(mc.font);
		GuiDraw d = draw.frame(g);
		if (box == null || now - boxAt > 200 || now < boxAt) {
			box = TrackerHud.box(d, t, c, now);
			boxAt = now;
		}
		float s = (float) c.scale;
		int sw = mc.getWindow().getGuiScaledWidth(), sh = mc.getWindow().getGuiScaledHeight();
		float x = (float) (c.x / 100.0 * Math.max(0, sw - box.width * s));
		float y = (float) (c.y / 100.0 * Math.max(0, sh - box.height * s));
		g.pose().pushMatrix();
		g.pose().translate(Math.round(x), Math.round(y));
		g.pose().scale(s, s);
		TrackerHud.draw(d, box);
		g.pose().popMatrix();
	}

	private static void renderAlert(GuiGraphicsExtractor g) {
		SlayerAlert a = SlayerAlert.INSTANCE;
		String alert = a.current(System.currentTimeMillis());
		if (alert == null) return;
		Minecraft mc = Minecraft.getInstance();
		if (draw == null) draw = new GuiDraw(mc.font);
		GuiDraw d = draw.frame(g);
		float s = (float) a.scale;
		int sw = mc.getWindow().getGuiScaledWidth(), sh = mc.getWindow().getGuiScaledHeight();
		g.pose().pushMatrix();
		g.pose().translate(sw / 2f, Math.round(a.y / 100.0 * Math.max(0, sh - SlayerAlert.HEIGHT * s)));
		g.pose().scale(s, s);
		SlayerAlert.draw(d, alert);
		g.pose().popMatrix();
	}

	private static void ding() {
		float volume = (float) (SlayerAlert.INSTANCE.volume / 100);
		if (volume <= 0) return;
		Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.NOTE_BLOCK_PLING.value(), 1.6f, volume));
	}

	// ---- helpers ------------------------------------------------------------------------------

	private static String strip(String s) {
		// Keeps the spaces in front: that's how loot lines are told apart
		return s == null ? "" : s.indexOf('§') < 0 ? s : s.replaceAll("§.", "");
	}

	private static long number(String s) {
		try {
			// Dots are only read as what splits the thousands
			if (s.indexOf('.') >= 0 && !THOUSANDS.matcher(s).matches()) return -1;
			return Long.parseLong(s.replace(",", "").replace(".", ""));
		} catch (NumberFormatException e) {
			return -1;
		}
	}
}
