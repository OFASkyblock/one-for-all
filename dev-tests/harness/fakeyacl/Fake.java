package fakeyacl;
import dev.isxander.yacl3.gui.controllers.cycling.ICyclingController; import dev.isxander.yacl3.gui.controllers.slider.ISliderController; import dev.isxander.yacl3.gui.controllers.string.IStringController;
import net.minecraft.network.chat.Component; import java.util.*;
public final class Fake {
  record Txt(String s) implements Component { public String getString(){ return s; } }
  public static final class Desc { String t; Desc(String t){this.t=t;} public Component text(){ return new Txt(t); } }
  public static final class Binding<T> { public T v; Binding(T v){this.v=v;} }
  public static class Opt<T> { public String name; public Object controller; public Binding<T> binding; public T pending; public boolean available = true; public int applied;
    Opt(String n, T v){ name=n; binding=new Binding<>(v); pending=v; }
    public Component name(){ return new Txt(name); } public Desc description(){ return new Desc("about " + name); } public Object controller(){ return controller; }
    public T pendingValue(){ return pending; } public void requestSet(T v){ pending = v; } public boolean applyValue(){ binding.v = pending; applied++; return true; }
    public void forgetPendingValue(){ pending = binding.v; } public boolean available(){ return available; } }
  public static final class TickBoxController { }
  static final class IntegerSliderController implements ISliderController<Integer> { public double min(){return 0;} public double max(){return 20;} public double interval(){return 2;} }
  public enum Mode { A, B, C }
  static final class EnumController implements ICyclingController<Mode> { Opt<Mode> o; EnumController(Opt<Mode> o){this.o=o;}
    public void setPendingValue(int i){ o.requestSet(Mode.values()[i]); } public int getPendingValue(){ return o.pendingValue().ordinal(); } public int getCycleLength(){ return 3; } public Component formatValue(){ return new Txt(o.pendingValue().name()); } }
  static final class StringController implements IStringController<String> { Opt<String> o; StringController(Opt<String> o){this.o=o;} public String getString(){return o.pendingValue();} public void setFromString(String v){ o.requestSet(v); } public boolean isInputValid(String s){ return !s.isEmpty(); } }
  /** Like YACL's typed number boxes: a slider and a string controller at once, with an interval of -1. */
  static final class FloatFieldController implements ISliderController<Float>, IStringController<Float> { Opt<Float> o; double lo, hi; FloatFieldController(Opt<Float> o, double lo, double hi){this.o=o;this.lo=lo;this.hi=hi;} public double min(){return lo;} public double max(){return hi;} public double interval(){return -1;} public String getString(){return java.text.NumberFormat.getInstance().format(o.pendingValue());} public void setFromString(String v){ throw new IllegalStateException("not used"); } }
  static final class LabelController { }
  static final class ActionController { public Component formatValue(){ return new Txt("Open"); } }
  /** Like YACL's ButtonOptionImpl: a button has no value, and asking for one throws. */
  static final class Button extends Opt<Object> implements dev.isxander.yacl3.api.ButtonOption { Button(String n){ super(n, null); controller = new ActionController(); }
    public Object pendingValue(){ throw new UnsupportedOperationException(); } public void requestSet(Object v){ throw new UnsupportedOperationException(); } }
  /** An option this adapter has never seen, that throws when read. */
  static final class Odd extends Opt<Object> { Odd(String n){ super(n, null); controller = new TickBoxController(); } public Object pendingValue(){ throw new IllegalStateException("odd"); } }
  static final class ColorController implements IStringController<Object> { public String getString(){return "#FF0000";} public void setFromString(String v){} public Component formatValue(){ return new Txt("#FF0000"); } }
  public static final class Group { String n; boolean root; List<Opt<?>> opts; Group(String n, boolean r, List<Opt<?>> o){this.n=n;root=r;opts=o;} public Component name(){return new Txt(n);} public boolean isRoot(){return root;} public List<Opt<?>> options(){return opts;} }
  public static final class Cat { public Component name(){ return new Txt("Dungeons"); } List<Group> g; Cat(List<Group> g){this.g=g;} public List<Group> groups(){ return g; } }
  public static final class Config { int saves; List<Cat> cats; public List<Cat> categories(){ return cats; } public Runnable saveFunction(){ return () -> saves++; } }
  public static Opt<Boolean> bool; public static Opt<Integer> slider; public static Opt<Mode> mode; public static Opt<String> text; public static Opt<Float> scaling, title; public static Config config;
  public static Object build() {
    bool = new Opt<>("Croesus Helper", true); bool.controller = new TickBoxController();
    slider = new Opt<>("Map Scale", 10); slider.controller = new IntegerSliderController();
    mode = new Opt<>("Highlight Mode", Mode.A); mode.controller = new EnumController(mode);
    text = new Opt<>("Party Message", "hi"); text.controller = new StringController(text);
    scaling = new Opt<>("Map Scaling", 1f); scaling.controller = new FloatFieldController(scaling, Float.MIN_VALUE, Float.MAX_VALUE);
    title = new Opt<>("Title Scale", 1100f); title.controller = new FloatFieldController(title, 30, 1400);
    Opt<Component> label = new Opt<>("Some label", new Txt("x")); label.controller = new LabelController();
    Opt<Object> color = new Opt<>("Box Colour", new Object()); color.controller = new ColorController();
    Opt<Boolean> locked = new Opt<>("Locked One", false); locked.controller = new TickBoxController(); locked.available = false;
    // a pending value left behind (like the backend switch would) must be dropped by forgetPendingValue
    bool.pending = false;
    config = new Config();
    config.cats = List.of(new Cat(List.of(new Group("", true, List.of(bool, label, new Button("Edit HUD"), new Odd("Odd One"))), new Group("Map", false, List.of(slider, mode, text, color, locked, scaling, title)))));
    return config;
  }
}
