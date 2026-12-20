package com.teamresourceful.resourcefulconfig.api.types.options;
import java.util.Map;
public record EntryData(TranslatableValue title, TranslatableValue comment, Map<Option, Object> options) {
  public boolean hasOption(Option o){ return options.containsKey(o); }
  public Object getOption(Option o){ return options.get(o); }
}
