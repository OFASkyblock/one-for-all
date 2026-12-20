package net.sbo.mod.settings;
import net.sbo.mod.config.Entries.*;
public final class Settings extends Category {
  public static final Settings INSTANCE = new Settings(); public int saves; public boolean lastAutosave;
  public static Sub rareMobs;
  private Settings(){ super("config");
    Category d = new Category("Burrows", "Diana");
    BooleanEntry burrows = d.add(new BooleanEntry("burrows","Burrow waypoints",true));
    d.add(new NumberEntry<Integer>("vol","Volume",50));
    d.add(new OptionEntry<Style>("style","Style",Style.CLASSIC));
    d.add(new ChoiceEntry("ch","Choice","a"));
    d.add(new BooleanEntry("lines","Burrow lines",true).needs(burrows, ""));
    d.add(new BooleanEntry("lone","Hide in hub",false).needs(burrows, "off"));
    rareMobs = d.add(new Sub("Rare Mobs"));
    BooleanEntry inq = d.add(new BooleanEntry("inq","Inquisitor alert",true));
    d.add(new NumberEntry<Integer>("inqvol","Alert volume",80).needs(inq, ""));
    d.add(new Button("Announce"));
    d.add(new BooleanEntry("ann","Announce in party",false).under("Announce"));
    d.add(new ChoiceEntry("annch","Channel","a").under("Announce"));
    Category sub = new Category("Tracker"); sub.add(new BooleanEntry("t","Tracker on",false)); d.getChildren().add(sub); getChildren().add(d); }
  public void save(boolean autosave){ saves++; lastAutosave = autosave; }
}
