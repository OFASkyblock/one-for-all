package settingshub.adapter;

import net.fabricmc.loader.api.ModContainer;
import net.minecraft.client.gui.screens.Screen;
import settingshub.core.ModEntry;

/** Reads the settings of mods that use one particular config system. */
public interface Adapter {
	/** Short name of the config system, shown in the sidebar tooltip. */
	String name();

	/** Cheap check: can this adapter read the given mod? Must not build any screens. */
	boolean supports(ModContainer mod);

	/**
	 * Fills the entry with the mod's settings, sets how to save them and how to open the mod's
	 * own menu. Throwing marks the mod as unreadable and the hub falls back to a plain link.
	 *
	 * @param host the hub screen, passed to mods whose menus need a parent
	 */
	void load(ModContainer mod, ModEntry entry, Screen host) throws Exception;
}
