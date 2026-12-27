package net.fabricmc.loader.api;
public interface FabricLoader { static FabricLoader getInstance(){return null;} java.util.Collection<ModContainer> getAllMods(); java.util.Optional<ModContainer> getModContainer(String id);
 <T> java.util.List<net.fabricmc.loader.api.entrypoint.EntrypointContainer<T>> getEntrypointContainers(String k, Class<T> t); }
