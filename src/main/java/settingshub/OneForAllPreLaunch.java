package settingshub;

import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.entrypoint.PreLaunchEntrypoint;
import settingshub.core.Backups;

/**
 * Runs before any mod reads its config: the one moment a backup can be put back without a mod
 * writing its old settings over it again. Touches no Minecraft classes.
 */
public final class OneForAllPreLaunch implements PreLaunchEntrypoint {
	@Override
	public void onPreLaunch() {
		Backups.applyPendingRestore(FabricLoader.getInstance().getConfigDir());
	}
}
