package com.teamresourceful.resourcefulconfig.common.config;
import java.util.*;
public record Configurations(Map<String, Set<String>> modToConfigs, Map<String, Object> configs) {
  public static final Configurations INSTANCE = new Configurations(new HashMap<>(), new HashMap<>());
  public Object getConfig(String id){ return configs.get(id); }
  public Set<String> getConfigsForMod(String m){ return modToConfigs.getOrDefault(m, Set.of()); }
}
