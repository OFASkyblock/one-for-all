package net.fabricmc.fabric.api.client.command.v2;
public interface ClientCommandRegistrationCallback { void register(com.mojang.brigadier.CommandDispatcher<FabricClientCommandSource> d, Object ctx);
 net.fabricmc.fabric.api.event.Event<ClientCommandRegistrationCallback> EVENT = null; }
