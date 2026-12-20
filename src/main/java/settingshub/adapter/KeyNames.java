package settingshub.adapter;

import com.mojang.blaze3d.platform.InputConstants;

/** A readable name for a stored key code, for showing keybinds the hub can't edit. */
final class KeyNames {
	private KeyNames() {}

	static String of(int code) {
		if (code <= 0) return "None";
		try {
			return InputConstants.Type.KEYSYM.getOrCreate(code).getDisplayName().getString();
		} catch (Throwable t) {
			return "Key " + code;
		}
	}
}
