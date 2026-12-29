package settingshub.core;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.client.gui.screens.Screen;

/** One installed mod in the hub: its settings, how to save them and how to open its own menu. */
public final class ModEntry {
	/** Opens the mod's own settings screen, at the given setting when the mod supports searching. */
	public interface MenuOpener {
		void open(Screen parent, String query);
	}

	public final String id;
	public final String name;
	public final int color;
	public final List<Setting> settings = new ArrayList<>();

	/** The installed version, as the mod writes it. */
	public String version = "";
	/** Which reader handled it, like "YACL" or "MoulConfig", shown in the sidebar tooltip. */
	public String source = "";
	/** Why the settings couldn't be read, null when they were. */
	public String problem;

	/** Kept by {@link Share}: its settings by their number in a setup code. Null until they're asked for. */
	Map<Integer, Setting> shareIds;

	private Runnable saver;
	private MenuOpener opener;
	private boolean dirty;
	/** The problem is that it couldn't be saved, which is over once it can. */
	private boolean unsaved;

	public ModEntry(String id, String name) {
		this.id = id;
		this.name = name;
		this.color = colorFor(id);
	}

	public void setSaver(Runnable saver) {
		this.saver = saver;
	}

	public void setOpener(MenuOpener opener) {
		this.opener = opener;
	}

	public boolean hasOpener() {
		return opener != null;
	}

	public void markDirty() {
		dirty = true;
	}

	public boolean isDirty() {
		return dirty;
	}

	/** Writes the mod's settings to disk if anything was changed from the hub. */
	public void save() {
		if (!dirty || saver == null) return;
		try {
			saver.run();
			dirty = false;
			if (unsaved) problem = null;
			unsaved = false;
		} catch (Throwable t) {
			Hub.LOG.error("[One For All] couldn't save {}", name, t);
			problem = "Couldn't save: " + Setting.describe(t);
			unsaved = true;
		}
	}

	/** @return false if the mod has no menu the hub knows how to open */
	public boolean openMenu(Screen parent, String query) {
		if (opener == null) return false;
		save();
		try {
			opener.open(parent, query);
			return true;
		} catch (Throwable t) {
			Hub.LOG.error("[One For All] couldn't open the menu of {}", name, t);
			problem = "Couldn't open its menu: " + Setting.describe(t);
			return false;
		}
	}

	private static int colorFor(String id) {
		return switch (id.toLowerCase(Locale.ROOT)) {
			case "skyblocker" -> 0xFF4FA3FF;
			case "skyhanni" -> 0xFFFFB02E;
			case "feesh" -> 0xFF4DE3D0;
			case "skyocean" -> 0xFF6F8CFF;
			case "sbo" -> 0xFFE0566B;
			case "butcher" -> 0xFFD94040;
			case "odin" -> 0xFF5AD1A0;
			case "firmament" -> 0xFFB57CFF;
			default -> {
				int[] palette = {0xFF7FD67F, 0xFFE8D25A, 0xFFE58AD6, 0xFF8AD0E5, 0xFFF29C6B, 0xFFB0B0FF};
				yield palette[Math.floorMod(id.hashCode(), palette.length)];
			}
		};
	}
}
