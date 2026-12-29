package settingshub.ui;

import com.mojang.blaze3d.platform.InputConstants;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.SharedConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import settingshub.SettingsHubClient;
import settingshub.core.Backups;
import settingshub.core.Hub;
import settingshub.core.Impl;
import settingshub.core.Library;
import settingshub.core.ModEntry;
import settingshub.core.Options;
import settingshub.core.Updates;
import settingshub.platform.Platform;

/**
 * The hub screen. All of the layout and behaviour lives in {@link HubView}, which doesn't know
 * about Minecraft; this class only passes the game's frames and input through to it.
 */
public final class HubScreen extends Screen implements HubView.Host {
	private final Screen parent;
	private final HubView view = new HubView(this);
	private GuiDraw draw;
	private Library library = Library.build(java.util.List.of());
	private boolean refreshOnInit = true;
	private String version;
	/** The key that opened the hub is still held, so the characters it repeats aren't a search. */
	private boolean openKeyHeld;

	/**
	 * Coming back from a mod's own menu. Menus that know their parent come back by themselves;
	 * most Skyblock mods' menus close to the game instead, so the tick watches for that and opens
	 * the hub again.
	 */
	private static HubScreen returnTo;
	private static boolean sawOther;
	private static int waited;

	public HubScreen(Screen parent, String query) {
		super(Component.literal("One For All"));
		this.parent = parent;
		if (Options.startWhereLeft) view.goTo(Options.lastPage);
		if (query != null && !query.isBlank()) view.setSearch(query.trim());
	}

	/** Opened with the keybind. @param held whether the key is still down */
	public void openedByKey(boolean held) {
		openKeyHeld = held;
	}

	// ---- HubView.Host ----------------------------------------------------------------------

	@Override
	public Library library() {
		return library;
	}

	@Override
	public void openInMod(Impl impl) {
		// Coming back here should show whatever was changed in the mod's own menu
		Hub.saveAll();
		refreshOnInit = true;
		returnTo = this;
		sawOther = false;
		waited = 0;
		if (!impl.mod.openMenu(this, impl.title)) {
			refreshOnInit = false;
			returnTo = null;
			view.say("Couldn't open " + impl.mod.name + "'s menu.");
		}
	}

	/** Every client tick. */
	public static void tick(Minecraft mc) {
		if (returnTo == null) return;
		Screen now = mc.gui.screen();
		if (mc.level == null || now == returnTo) {
			returnTo = null;
			return;
		}
		if (now != null) {
			sawOther = true;
			return;
		}
		if (sawOther) {
			// The mod's menu closed to the game: back to the hub
			HubScreen hub = returnTo;
			returnTo = null;
			mc.gui.setScreen(hub);
		} else if (++waited > 40) {
			// Its menu never opened
			returnTo = null;
		}
	}

	@Override
	public void openLink(String url) {
		// Asks first, then comes back here
		Platform.openLink(this, url);
	}

	@Override
	public String minecraft() {
		return SharedConstants.getCurrentVersion().name();
	}

	@Override
	public String keyName() {
		return SettingsHubClient.openKey().getTranslatedKeyMessage().getString();
	}

	@Override
	public String keyClash() {
		KeyMapping own = SettingsHubClient.openKey();
		if (minecraft == null || own.isUnbound()) return null;
		for (KeyMapping other : minecraft.options.keyMappings) {
			if (other != own && other.same(own)) return Component.translatable(other.getName()).getString();
		}
		return null;
	}

	@Override
	public String clipboard() {
		return minecraft == null ? "" : minecraft.keyboardHandler.getClipboard();
	}

	@Override
	public void copy(String text) {
		if (minecraft != null) minecraft.keyboardHandler.setClipboard(text);
	}

	/** The key that was just pressed opens the menu from now on. */
	private void pickKey(KeyEvent event) {
		KeyMapping own = SettingsHubClient.openKey();
		own.setKey(InputConstants.getKey(event));
		KeyMapping.resetMapping();
		if (minecraft != null) minecraft.options.save();
		String clash = keyClash();
		view.keyPicked(keyName() + " opens this menu now." + (clash == null ? "" : " Careful: " + clash + " is on it too."));
		// It would also be typed into the search box
		openKeyHeld = true;
	}

	@Override
	public String version() {
		if (version == null) {
			version = FabricLoader.getInstance().getModContainer(Hub.MOD_ID)
					.map(m -> m.getMetadata().getVersion().getFriendlyString()).orElse("?");
			// 1.0.1+mc26.3 reads as 1.0.1
			int build = version.indexOf('+');
			if (build > 0) version = version.substring(0, build);
		}
		return version;
	}

	// ---- lifecycle -------------------------------------------------------------------------

	@Override
	protected void init() {
		Platform.startTyping(this);
		if (draw == null) draw = new GuiDraw(font);
		if (refreshOnInit) {
			refreshOnInit = false;
			Hub.refresh(this);
			library = Library.build(Hub.mods());
			view.libraryChanged();
			List<String> ids = new ArrayList<>();
			for (ModEntry mod : library.mods) if (!mod.settings.isEmpty()) ids.add(mod.id);
			if (Options.autoBackup) Backups.autoBackupOnce(ids);
			Updates.checkOnce();
		}
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	@Override
	public void onClose() {
		Hub.saveAll();
		if (minecraft != null) minecraft.gui.setScreen(parent);
	}

	@Override
	public void removed() {
		// Also covers leaving some other way (disconnecting, another mod opening a screen)
		Options.leftAt(view.page());
		Hub.saveAll();
		Platform.stopTyping(this);
		super.removed();
	}

	// ---- drawing ---------------------------------------------------------------------------

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
		super.extractRenderState(g, mouseX, mouseY, partialTick);
		view.render(draw.frame(g), width, height, mouseX, mouseY);
	}

	// ---- input -----------------------------------------------------------------------------

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		return view.mouseClicked(event.x(), event.y(), Platform.button(event)) || super.mouseClicked(event, doubleClick);
	}

	@Override
	public boolean mouseDragged(MouseButtonEvent event, double dragX, double dragY) {
		return view.mouseDragged(event.x(), event.y(), Platform.button(event)) || super.mouseDragged(event, dragX, dragY);
	}

	@Override
	public boolean mouseReleased(MouseButtonEvent event) {
		openKeyHeld = false;
		return view.mouseReleased(event.x(), event.y(), Platform.button(event)) || super.mouseReleased(event);
	}

	@Override
	public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
		return view.mouseScrolled(mouseX, mouseY, scrollY) || super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		int key = Platform.key(event);
		if (view.pickingKey()) {
			if (key == 256) view.keyPicked(null);
			else pickKey(event);
			return true;
		}
		if (key == 256) {
			// Esc backs out one level (edit, popup, search, island) before it closes the hub
			if (!view.escape()) onClose();
			return true;
		}
		if (view.keyPressed(key, event.hasControlDown())) return true;
		return super.keyPressed(event);
	}

	@Override
	public boolean keyReleased(KeyEvent event) {
		openKeyHeld = false;
		return super.keyReleased(event);
	}

	@Override
	public boolean charTyped(CharacterEvent event) {
		if (openKeyHeld) return true;
		return view.charTyped(event.codepoint()) || super.charTyped(event);
	}

	/** For the /oneforall command: shows the results for a search right away. */
	public void search(String query) {
		view.setSearch(query == null ? "" : query.trim());
	}
}
