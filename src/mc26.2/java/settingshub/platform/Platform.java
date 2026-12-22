package settingshub.platform;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.screens.ConfirmLinkScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;

/**
 * Everything that differs between Minecraft versions, in the 26.2 flavour. The 26.3 one is in
 * src/mc26.3. The rest of the mod uses the GLFW key and button numbers, which are 26.2's own.
 */
public final class Platform {
	private Platform() {}

	/** The hub's own keybind, ] unless the player changes it. (Right Shift is Odin's.) */
	public static KeyMapping openKey(String name, KeyMapping.Category category) {
		return new KeyMapping(name, InputConstants.Type.KEYSYM, InputConstants.KEY_RBRACKET, category);
	}

	public static int key(KeyEvent event) {
		return event.key();
	}

	/** 0 left, 1 right, 2 middle. */
	public static int button(MouseButtonEvent event) {
		return event.button();
	}

	/** A readable name for a key code as this version's mods store it. */
	public static String keyName(int code) {
		return InputConstants.Type.KEYSYM.getOrCreate(code).getDisplayName().getString();
	}

	/** Lets the screen receive typed characters. 26.2 always sends them, so there's nothing to switch on. */
	public static void startTyping(Screen screen) {}

	public static void stopTyping(Screen screen) {}

	/** Asks before opening the link, then goes back to the screen. */
	public static void openLink(Screen from, String url) {
		ConfirmLinkScreen.confirmLinkNow(from, url);
	}
}
