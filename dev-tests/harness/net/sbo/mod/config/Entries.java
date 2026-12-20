package net.sbo.mod.config;
import java.util.*;
public final class Entries {
  public static abstract class ConfigEntry<T> { String id, name; T value; int sets; public List<Requirement> requirements = List.of(); public String under;
    ConfigEntry(String id, String name, T v){this.id=id;this.name=name;this.value=v;}
    public String getId(){return id;} public String getName(){return name;} public String getDescription(){return "d";} public T getValue(){return value;} public T get(){return value;}
    public void set(T v){ value = v; sets++; } public T getValue(Object thisRef, Object prop){ return value; }
    public List<Requirement> getRequirements(){ return requirements; } public String getUnder(){ return under; }
    public ConfigEntry<T> needs(ConfigEntry<?> other, String state){ requirements = List.of(new Requirement(List.of(new Condition(other, state)))); return this; }
    public ConfigEntry<T> under(String panel){ under = panel; return this; } }
  public static final class Condition { final ConfigEntry<?> e; final String state; Condition(ConfigEntry<?> e, String s){this.e=e;this.state=s;} public ConfigEntry<?> getEntry(){return e;} public String getState(){return state;} }
  public static final class Requirement { final List<Condition> c; Requirement(List<Condition> c){this.c=c;} public List<Condition> getConditions(){return c;} }
  public static final class Sub { final String title; boolean enabled = true; public Sub(String t){title=t;} public String getTitle(){return title;} public String getDescription(){return "";}
    public boolean getToggleable(){return !title.isEmpty();} public boolean getEnabled(){return enabled;} public void setEnabled(boolean v){enabled=v;} }
  public static final class Button { final String title; public Button(String t){title=t;} public String getTitle(){return title;} }
  public static final class BooleanEntry extends ConfigEntry<Boolean> { public BooleanEntry(String i, String n, boolean v){super(i,n,v);} }
  public static final class Range { public Integer getStart(){return 0;} public Integer getEndInclusive(){return 100;} }
  public static final class NumberEntry<T extends Number> extends ConfigEntry<T> { public NumberEntry(String i, String n, T v){super(i,n,v);} public Range getRange(){ return new Range(); }
    @SuppressWarnings("unchecked") public void setNumber(Number n){ set((T) (Integer) n.intValue()); } }
  public enum Style { CLASSIC, MODERN }
  public static final class OptionEntry<E extends Enum<E>> extends ConfigEntry<E> { public OptionEntry(String i, String n, E v){super(i,n,v);} }
  public static final class Choice { String id, label; Choice(String i, String l){id=i;label=l;} public String getId(){return id;} public String getLabel(){return label;} }
  public static final class Fn { public Object invoke(){ return List.of(new Choice("a","Alpha"), new Choice("b","Beta")); } }
  public static final class ChoiceEntry extends ConfigEntry<String> { public ChoiceEntry(String i, String n, String v){super(i,n,v);} public Fn getOptions(){ return new Fn(); } }
  /** Like SBO's: a private elements list in menu order (subs, buttons, entries), entries derived from it. */
  public static class Category { String name; String section = ""; private final List<Object> elements = new ArrayList<>(); List<Category> kids = new ArrayList<>();
    public Category(String n){name=n;} public Category(String n, String s){name=n;section=s;}
    public String getName(){return name;} public String getSection(){return section;}
    public List<ConfigEntry<?>> getEntries(){ List<ConfigEntry<?>> l = new ArrayList<>(); for (Object o : elements) if (o instanceof ConfigEntry<?> e) l.add(e); return l; }
    public Collection<Category> getChildren(){return kids;}
    public <E> E add(E element){ elements.add(element); return element; } }
}
