package net.fabricmc.loader.api;
public interface FabricLoader { static FabricLoader getInstance(){return null;} java.util.Collection<ModContainer> getAllMods();
 <T> java.util.List<net.fabricmc.loader.api.entrypoint.EntrypointContainer<T>> getEntrypointContainers(String k, Class<T> t); }
