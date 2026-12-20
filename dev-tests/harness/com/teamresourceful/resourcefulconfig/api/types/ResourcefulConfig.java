package com.teamresourceful.resourcefulconfig.api.types;
import java.util.*;
public interface ResourcefulConfig { List<Object> elements(); LinkedHashMap<String, ResourcefulConfig> categories(); Object info(); String id(); void save(); }
