package settingshub.core;

import java.util.HashMap;
import java.util.Map;
import java.util.function.Function;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.entrypoint.EntrypointContainer;
import net.minecraft.client.gui.screens.Screen;

/**
 * Gets each mod's "Configure" screen the same way Mod Menu does, through the "modmenu" entrypoint,
 * without needing Mod Menu's classes at compile time.
 */
public final class ModMenuBridge {
	private ModMenuBridge() {}

	private static Map<String, Function<Screen, Screen>> factories;

	private static synchronized Map<String, Function<Screen, Screen>> factories() {
		if (factories != null) return factories;
		Map<String, Function<Screen, Screen>> found = new HashMap<>();
		Map<String, Function<Screen, Screen>> provided = new HashMap<>();
		try {
			for (EntrypointContainer<Object> container : FabricLoader.getInstance().getEntrypointContainers("modmenu", Object.class)) {
				String modId = container.getProvider().getMetadata().getId();
				try {
					Object api = container.getEntrypoint();
					Object factory = Reflect.callIfPresent(api, "getModConfigScreenFactory");
					if (factory != null) found.put(modId, wrap(factory));
					// Some libraries hand out screens for the mods that use them (ResourcefulConfig does)
					Object others = Reflect.callIfPresent(api, "getProvidedConfigScreenFactories");
					if (others instanceof Map<?, ?> map) {
						for (Map.Entry<?, ?> entry : map.entrySet()) {
							if (entry.getKey() instanceof String id && entry.getValue() != null) provided.put(id, wrap(entry.getValue()));
						}
					}
				} catch (Throwable t) {
					Hub.LOG.warn("[One For All] skipping the Mod Menu entry of {}", modId, t);
				}
			}
		} catch (Throwable t) {
			Hub.LOG.warn("[One For All] couldn't read Mod Menu entrypoints", t);
		}
		provided.forEach(found::putIfAbsent);
		factories = found;
		return found;
	}

	private static Function<Screen, Screen> wrap(Object factory) {
		return parent -> (Screen) Reflect.call(factory, "create", parent);
	}

	/** The mod's own config screen factory, or null if it has none. */
	public static Function<Screen, Screen> factory(String modId) {
		return factories().get(modId);
	}

	/** A menu opener that just opens the mod's Mod Menu screen, ignoring the search text. */
	public static ModEntry.MenuOpener plainOpener(String modId) {
		Function<Screen, Screen> factory = factory(modId);
		if (factory == null) return null;
		return (parent, query) -> {
			Screen screen = factory.apply(parent);
			if (screen == null) throw new Reflect.Missing(modId + " returned no settings screen");
			Hub.setScreen(screen);
		};
	}
}
