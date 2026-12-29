package fakerc;
import com.teamresourceful.resourcefulconfig.api.types.*;
import com.teamresourceful.resourcefulconfig.api.types.entries.*;
import com.teamresourceful.resourcefulconfig.common.config.Configurations;
import com.teamresourceful.resourcefulconfig.api.types.options.*;
import java.util.*;
/** A second mod, with number boxes that have no slider range and a text that was never set. */
public final class Numbers {
  public static Entry whole = new Entry(EntryType.INTEGER, "Whole", 5, Map.of()), part = new Entry(EntryType.FLOAT, "Part", 0.1f, Map.of()),
      big = new Entry(EntryType.DOUBLE, "Big", 2.5e7, Map.of()), text = new Entry(EntryType.STRING, "Text", null, Map.of());
  public static void setup() {
    Cfg c = new Cfg("numbers");
    for (Entry e : List.of(whole, part, big, text)) c.els.add(new El("entry" + c.els.size(), e));
    Configurations.INSTANCE.configs().put("numbers", c);
    Configurations.INSTANCE.modToConfigs().put("numbers", Set.of("numbers"));
  }
}
