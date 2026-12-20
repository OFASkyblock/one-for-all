package com.odtheking.odin.features;
import com.odtheking.odin.clickgui.settings.RenderableSetting;
import com.odtheking.odin.clickgui.settings.impl.*;
import java.util.*;
public final class ModuleManager {
  public static final ModuleManager INSTANCE = new ModuleManager(); public int saves;
  public enum Mode { LEAP_MENU, CLICK }
  public static final class Category { final String n; Category(String n){this.n=n;} public String getName(){return n;} }
  public static class Module { final String name, desc; final Category cat; boolean enabled; public int enables, disables; boolean dev;
    final LinkedHashMap<String, Object> settings = new LinkedHashMap<>();
    Module(String n, String d, String c, boolean on){ name=n; desc=d; cat=new Category(c); enabled=on; settings.put("Keybind", new KeybindSetting()); }
    public String getName(){return name;} public String getDescription(){return desc;} public Category getCategory(){return cat;}
    public boolean getEnabled(){return enabled;} public void toggle(){ enabled=!enabled; if (enabled) enables++; else disables++; }
    public boolean isDevModule(){return dev;} public LinkedHashMap<String, Object> getSettings(){return settings;}
    Module add(RenderableSetting<?> s){ settings.put(s.getName(), s); return this; } }
  public static final Module CROESUS = new Module("Croesus", "Highlights chests worth opening.", "Dungeon", false);
  public static final Module LEAP = new Module("Leap Menu", "A nicer spirit leap menu.", "Dungeon", true);
  public static final Module DEV = new Module("Dev Thing", "", "Render", false);
  public static final NumberSetting<Integer> SCALE = new NumberSetting<>("Scale", 2, 1, 5, 1);
  static {
    CROESUS.add(new BooleanSetting("Hide opened", true)).add(new DropdownSetting("Colors", false)).add(SCALE).add(new BooleanSetting("Secret", false).hide());
    LEAP.add(new SelectorSetting<>("Mode", Mode.LEAP_MENU));
    DEV.dev = true;
  }
  public HashMap<String, Module> getModules(){ LinkedHashMap<String, Module> m = new LinkedHashMap<>(); m.put("Croesus", CROESUS); m.put("Leap Menu", LEAP); m.put("Dev Thing", DEV); return m; }
  public void saveConfigurations(){ saves++; }
}
