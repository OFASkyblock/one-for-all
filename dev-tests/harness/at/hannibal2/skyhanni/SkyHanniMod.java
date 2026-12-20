package at.hannibal2.skyhanni;
import at.hannibal2.skyhanni.deps.moulconfig.annotations.*; import at.hannibal2.skyhanni.deps.moulconfig.observer.Property; import at.hannibal2.skyhanni.deps.moulconfig.gui.editors.*;
import java.lang.reflect.*; import java.util.*;
public final class SkyHanniMod {
  public static final SkyHanniMod INSTANCE = new SkyHanniMod();
  public static class Text { final String s; Text(String s){this.s=s;} public String getText(){return s;} }
  public enum Pos { TOP_LEFT, CENTER; @Override public String toString(){ return this == TOP_LEFT ? "Top Left" : "Center"; } }
  public static class Features { public int saves; public int ran = -1;
    @at.hannibal2.skyhanni.config.FeatureToggle @ConfigEditorBoolean public Property<Boolean> waypoints = new Property<>(false);
    @ConfigEditorSlider(minValue = 1, maxValue = 50, minStep = 1) public int range = 10;
    @ConfigEditorDropdown public Property<Pos> pos = new Property<>(Pos.TOP_LEFT);
    @ConfigEditorDropdown(values = {"Off", "Low", "High"}) public int level = 0;
    @ConfigEditorButton(runnableId = 7, buttonText = "Edit") public boolean editButton;
    public boolean accordionHolder;
    public void saveNow(){ saves++; } public void executeRunnable(int id){ ran = id; } }
  public static final Features FEATURES = new Features();
  public static class Opt { Field f; Object editor; String name; int acc; Opt(String field, Object editor, String name, int acc){ try { f = Features.class.getField(field);} catch(Exception e){throw new RuntimeException(e);} this.editor=editor; this.name=name; this.acc=acc; }
    public Object getEditor(){return editor;} public Text getName(){return new Text(name);} public Text getDescription(){return new Text("about "+name);}
    public Field getField(){return f;} public int getAccordionId(){return acc;}
    public Type getType(){ return f.getType()==Property.class ? ((ParameterizedType) f.getGenericType()).getActualTypeArguments()[0] : f.getGenericType(); }
    public Object get(){ try { Object o = f.get(FEATURES); return o instanceof Property<?> p ? p.get() : o; } catch(Exception e){ return null; } }
    @SuppressWarnings("unchecked") public boolean set(Object v){ try { Object o = f.get(FEATURES); if (o instanceof Property p) p.set(v); else f.set(FEATURES, v); return true; } catch(Exception e){ e.printStackTrace(); return false; } } }
  public static class Cat { public Text getDisplayName(){return new Text("Mining");} public String getParentCategoryId(){return null;}
    Opt acc = new Opt("accordionHolder", new GuiOptionEditorAccordion(), "Waypoint Stuff", -1);
    public Map<Integer, Object> getAccordionAnchors(){ return Map.of(3, acc); }
    public List<Object> getOptions(){ return List.of(acc, new Opt("waypoints", new GuiOptionEditorBoolean(), "Show Waypoints", 3), new Opt("range", new GuiOptionEditorSlider(), "Range", 3),
       new Opt("pos", new GuiOptionEditorDropdown(), "Position", -1), new Opt("level", new GuiOptionEditorDropdown(), "Level", -1), new Opt("editButton", new GuiOptionEditorButton(), "Edit GUI", -1)); } }
  public static class Processor { public Features getConfigObject(){return FEATURES;} public LinkedHashMap<String, Object> getAllCategories(){ LinkedHashMap<String,Object> m = new LinkedHashMap<>(); m.put("mining", new Cat()); return m; } }
  public static class Manager { public Processor getProcessor(){ return new Processor(); } }
  public Manager getConfigManager(){ return new Manager(); }
}
