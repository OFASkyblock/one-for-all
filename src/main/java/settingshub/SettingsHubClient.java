package settingshub;

import com.mojang.brigadier.arguments.StringArgumentType;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.KeyMapping;
import net.minecraft.resources.Identifier;
import settingshub.core.Backups;
import settingshub.core.Hub;
import settingshub.core.News;
import settingshub.core.Options;
import settingshub.core.Prefs;
import settingshub.platform.Platform;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;
import settingshub.slayer.SlayerAlert;
import settingshub.tracker.GoalCommand;
import settingshub.tracker.Goals;
import settingshub.tracker.MiningTracker;
import settingshub.tracker.TrackerConfig;
import settingshub.tracker.TrackerHooks;
import settingshub.ui.HubScreen;

public final class SettingsHubClient implements ClientModInitializer {
	private static KeyMapping openKey;
	/** Set by the command, opened on the next tick: chat closes itself right after running a command. */
	private static String pendingQuery;

	public static KeyMapping openKey() {
		return openKey;
	}

	@Override
	public void onInitializeClient() {
		Prefs.init(FabricLoader.getInstance().getConfigDir());
		Backups.init(FabricLoader.getInstance().getConfigDir());
		Options.init(FabricLoader.getInstance().getConfigDir());
		News.init(FabricLoader.getInstance().getConfigDir());
		TrackerConfig.INSTANCE.load(FabricLoader.getInstance().getConfigDir());
		SlayerAlert.INSTANCE.load(FabricLoader.getInstance().getConfigDir());
		TrackerHooks.register();

		openKey = KeyMappingHelper.registerKeyMapping(Platform.openKey(
				"key." + Hub.MOD_ID + ".open",
				KeyMapping.Category.register(Identifier.fromNamespaceAndPath(Hub.MOD_ID, "main"))));

		ClientTickEvents.END_CLIENT_TICK.register(client -> {
			HubScreen.tick(client);
			if (client.isGameLoadFinished() && client.gui.overlay() == null) Hub.warmUp();
			if (pendingQuery != null) {
				String query = pendingQuery;
				pendingQuery = null;
				client.gui.setScreen(new HubScreen(client.gui.screen(), query));
			}
			while (openKey.consumeClick()) {
				if (client.gui.screen() != null) continue;
				HubScreen hub = new HubScreen(null, "");
				hub.openedByKey(openKey.isDown());
				client.gui.setScreen(hub);
			}
		});

		// /oneforall [search], and /ofa for short
		ClientCommandRegistrationCallback.EVENT.register((dispatcher, registryAccess) -> {
			for (String name : new String[] {"oneforall", "ofa"}) {
				dispatcher.register(ClientCommands.literal(name)
						.executes(context -> {
							pendingQuery = "";
							return 1;
						})
						.then(ClientCommands.literal("tracker")
								.executes(context -> {
									pendingQuery = "mining tracker";
									return 1;
								})
								.then(ClientCommands.literal("reset").executes(context -> {
									MiningTracker.INSTANCE.reset();
									context.getSource().sendFeedback(Component.literal("§6[One For All]§r Mining tracker reset."));
									return 1;
								}))
								.then(ClientCommands.literal("debug").executes(context -> {
									boolean on = TrackerHooks.toggleDebug();
									context.getSource().sendFeedback(Component.literal("§6[One For All]§r Tracker debug "
											+ (on ? "on: every count is shown in chat with where it came from. /ofa tracker debug again to stop." : "off.")));
									return 1;
								})))
						.then(ClientCommands.literal("goal")
								.executes(context -> {
									context.getSource().sendFeedback(Component.literal(
											GoalCommand.list(TrackerConfig.INSTANCE, MiningTracker.INSTANCE)));
									return 1;
								})
								.then(ClientCommands.argument("item", StringArgumentType.word())
										.suggests((context, builder) -> SharedSuggestionProvider.suggest(Goals.names(), builder))
										.then(ClientCommands.argument("amount", StringArgumentType.greedyString())
												.suggests((context, builder) -> SharedSuggestionProvider.suggest(
														java.util.List.of("100k", "1m", "clear", "restart"), builder))
												.executes(context -> {
													context.getSource().sendFeedback(Component.literal(GoalCommand.run(
															TrackerConfig.INSTANCE, MiningTracker.INSTANCE,
															StringArgumentType.getString(context, "item"),
															StringArgumentType.getString(context, "amount"))));
													return 1;
												}))))
						.then(ClientCommands.argument("search", StringArgumentType.greedyString())
								.executes(context -> {
									pendingQuery = StringArgumentType.getString(context, "search");
									return 1;
								})));
			}
		});

		Hub.LOG.info("[One For All] ready: /oneforall, /ofa or the ] key");
	}
}
