package settingshub.adapter;

import settingshub.platform.Platform;

/** A readable name for a stored key code, for showing keybinds the hub can't edit. */
final class KeyNames {
	private KeyNames() {}

	static String of(int code) {
		if (code <= 0) return "None";
		try {
			return Platform.keyName(code);
		} catch (Throwable t) {
			return "Key " + code;
		}
	}
}
