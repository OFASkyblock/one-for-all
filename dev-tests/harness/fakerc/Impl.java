package fakerc;
import com.teamresourceful.resourcefulconfig.api.types.*;
import com.teamresourceful.resourcefulconfig.api.types.elements.*;
import com.teamresourceful.resourcefulconfig.api.types.entries.*;
import com.teamresourceful.resourcefulconfig.api.types.options.*;
import com.teamresourceful.resourcefulconfig.api.annotations.ConfigOption;
import java.util.*;
import com.teamresourceful.resourcefulconfig.common.config.Configurations;
class Entry implements ResourcefulConfigValueEntry {
  EntryType t; EntryData d; Object v; double min = -1e9, max = 1e9;
  Entry(EntryType t, String title, Object v, Map<Option,Object> opts){ this.t=t; this.d=new EntryData(new TranslatableValue(title,""), new TranslatableValue("desc of "+title,""), opts); this.v=v; }
  public EntryType type(){return t;} public EntryData options(){return d;} public boolean isArray(){return false;} public Object get(){return v;} public Object[] getArray(){return null;} public Class<?> objectType(){return v.getClass();}
  public byte getByte(){return ((Number)v).byteValue();} public boolean setByte(byte x){v=x;return true;}
  public short getShort(){return ((Number)v).shortValue();} public boolean setShort(short x){v=x;return true;}
  public int getInt(){return ((Number)v).intValue();} public boolean setInt(int x){ if (x<min||x>max) return false; v=x; return true; }
  public long getLong(){return ((Number)v).longValue();} public boolean setLong(long x){v=x;return true;}
  public float getFloat(){return ((Number)v).floatValue();} public boolean setFloat(float x){v=x;return true;}
  public double getDouble(){return ((Number)v).doubleValue();} public boolean setDouble(double x){v=x;return true;}
  public boolean getBoolean(){return (Boolean)v;} public boolean setBoolean(boolean x){v=x;return true;}
  public String getString(){return (String)v;} public boolean setString(String x){v=x;return true;}
  public Enum<?> getEnum(){return (Enum<?>)v;} public boolean setEnum(Enum<?> x){v=x;return true;}
}
record El(String id, Object entry) implements ResourcefulConfigEntryElement {}
record Sep(TranslatableValue title) implements ResourcefulConfigSeparatorElement {}
class Cfg implements ResourcefulConfig {
  List<Object> els = new ArrayList<>(); LinkedHashMap<String, ResourcefulConfig> cats = new LinkedHashMap<>(); String id; int saves;
  Cfg(String id){this.id=id;}
  public List<Object> elements(){return els;} public LinkedHashMap<String, ResourcefulConfig> categories(){return cats;}
  public Object info(){ return new Info(id.toUpperCase()); } public String id(){return id;} public void save(){ saves++; }
}
record Info(String t) { public TranslatableValue title(){ return new TranslatableValue(t, ""); } }
public final class Impl {
  public enum Mode { SLOW, FAST, VERY_FAST }
  @ConfigOption.Range(min = 0, max = 10) static int rangeHolder;
  public static Entry intEntry; public static Cfg root;
  public static void setup() throws Exception {
    Object range = Impl.class.getDeclaredField("rangeHolder").getAnnotation(ConfigOption.Range.class);
    root = new Cfg("feesh");
    root.els.add(new Sep(new TranslatableValue("General", "")));
    root.els.add(new El("on", new Entry(EntryType.BOOLEAN, "Enabled", true, Map.of())));
    intEntry = new Entry(EntryType.INTEGER, "Hook timer size", 5, Map.of(Option.RANGE, range)); intEntry.min = 0; intEntry.max = 10;
    root.els.add(new El("size", intEntry));
    root.els.add(new El("name", new Entry(EntryType.STRING, "Party name", "abc", Map.of())));
    root.els.add(new El("mode", new Entry(EntryType.ENUM, "Mode", Mode.SLOW, Map.of())));
    Cfg cat = new Cfg("fishing"); cat.els.add(new El("ratio", new Entry(EntryType.DOUBLE, "Ratio", 0.5, Map.of())));
    root.cats.put("fishing", cat);
    Configurations.INSTANCE.configs().put("feesh", root);
    Configurations.INSTANCE.modToConfigs().put("feesh", Set.of("feesh"));
  }
  public static int saves(){ return root.saves; }
}
