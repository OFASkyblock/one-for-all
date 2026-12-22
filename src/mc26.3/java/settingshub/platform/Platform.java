package settingshub.platform;

import com.mojang.blaze3d.platform.InputConstants;
import java.net.URI;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ConfirmLinkScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;

/**
 * Everything that differs between Minecraft versions, in the 26.3 flavour. 26.3 moved from GLFW to
 * SDL, so keys and mouse buttons have different numbers. The rest of the mod uses GLFW's, so this
 * translates them. The 26.2 version is in src/mc26.2.
 */
public final class Platform {
	private Platform() {}

	/** The hub's own keybind, ] unless the player changes it. (Right Shift is Odin's.) */
	public static KeyMapping openKey(String name, KeyMapping.Category category) {
		return new KeyMapping(name, InputConstants.Type.KEYBOARD, InputConstants.KEY_RBRACKET, category);
	}

	public static int key(KeyEvent event) {
		return switch (event.key()) {
			case InputConstants.KEY_ESCAPE -> 256;
			case InputConstants.KEY_RETURN -> 257;
			case InputConstants.KEY_BACKSPACE -> 259;
			case InputConstants.KEY_PAGEUP -> 266;
			case InputConstants.KEY_PAGEDOWN -> 267;
			case InputConstants.KEY_NUMPADENTER -> 335;
			default -> {
				// Letters go by what's printed on the key, the way 26.3's own shortcuts do
				int letter = event.shortcutKey();
				yield letter >= InputConstants.KEYCODE_A && letter <= InputConstants.KEYCODE_Z
						? 'A' + letter - InputConstants.KEYCODE_A : -1;
			}
		};
	}

	/** 0 left, 1 right, 2 middle. SDL counts from 1 and has middle before right. */
	public static int button(MouseButtonEvent event) {
		return switch (event.button()) {
			case InputConstants.MOUSE_BUTTON_LEFT -> 0;
			case InputConstants.MOUSE_BUTTON_RIGHT -> 1;
			case InputConstants.MOUSE_BUTTON_MIDDLE -> 2;
			default -> event.button() - 1;
		};
	}

	/** A readable name for a key code as this version's mods store it. */
	public static String keyName(int code) {
		return InputConstants.Type.KEYBOARD.getOrCreate(code).getDisplayName().getString();
	}

	/** Lets the screen receive typed characters. 26.3 only sends them while something has asked for them. */
	public static void startTyping(Screen screen) {
		Minecraft.getInstance().textInputManager().startTextInput(screen);
	}

	public static void stopTyping(Screen screen) {
		Minecraft.getInstance().textInputManager().stopTextInput(screen);
	}

	/** Asks before opening the link, then goes back to the screen. */
	public static void openLink(Screen from, String url) {
		ConfirmLinkScreen.confirmLinkNow(from, URI.create(url));
	}
}
