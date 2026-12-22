package harness;
import settingshub.adapter.YaclAdapter; import settingshub.core.*; import fakeyacl.Fake;
public final class YaclTest {
  public static void main(String[] a) {
    System.out.println("YACL (Skyblocker-like):");
    ModEntry sb = new ModEntry("skyblocker", "Skyblocker");
    YaclAdapter.readConfig(sb, Fake.build());
    System.out.println("  read: " + Main.names(sb));
    Setting cr = Main.find(sb, "Croesus Helper");
    Main.check(cr.getBoolean(), "stale pending value dropped, reads the mod's real value (true)");
    Main.check(cr.path.equals("Dungeons"), "root group path is just the category: " + cr.path);
    cr.toggle(); Main.check(!Fake.bool.binding.v && Fake.bool.applied == 1, "toggle applies to the binding");
    Main.check(sb.settings.stream().noneMatch(s -> s.name.equals("Some label")), "labels skipped");
    Setting sl = Main.find(sb, "Map Scale"); Main.check(sl.kind == Setting.Kind.SLIDER && sl.step == 2 && sl.path.equals("Dungeons > Map"), "slider with interval 2 in group");
    sl.setNumber(13); Main.check(Fake.slider.binding.v == 14, "slider snaps to step and writes an Integer: " + Fake.slider.binding.v);
    Setting md = Main.find(sb, "Highlight Mode"); md.cycle(-1); Main.check(Fake.mode.binding.v == Fake.Mode.C, "cycling controller wraps backwards");
    Setting tx = Main.find(sb, "Party Message"); Main.check(tx.setText("gg") && Fake.text.binding.v.equals("gg"), "string controller writes"); Main.check(!tx.setText(""), "invalid input refused");
    Setting co = Main.find(sb, "Box Colour"); Main.check(co.kind == Setting.Kind.LINK && co.display().equals("#FF0000"), "colour becomes a link showing its value");
    Setting lk = Main.find(sb, "Locked One"); Main.check(lk.readOnly, "unavailable option is read-only"); lk.toggle(); Main.check(!Fake.bool.binding.v && lk.getBoolean() == false, "read-only option not written");
    Setting bt = Main.find(sb, "Edit HUD"); Main.check(bt.kind == Setting.Kind.LINK && bt.display().equals("Open"), "a button becomes a link instead of failing the whole mod");
    Main.check(Main.find(sb, "Odd One").kind == Setting.Kind.LINK, "an option that can't be read becomes a link too");
    Setting sc = Main.find(sb, "Map Scaling"); Main.check(sc.kind == Setting.Kind.TEXT, "a typed number box isn't a slider from 0 to 3e38: " + sc.kind);
    if (sc.kind == Setting.Kind.TEXT) {
      Main.check(sc.getText().equals("1"), "shows 1.0 as 1: " + sc.getText());
      Main.check(sc.setText("1.25") && Fake.scaling.binding.v == 1.25f && sc.getText().equals("1.25"), "typing a number writes a Float: " + Fake.scaling.binding.v);
      Main.check(!sc.setText("abc") && !sc.setText("") && Fake.scaling.binding.v == 1.25f, "not a number: refused");
      Main.check(!sc.setText("NaN") && !sc.setText("Infinity") && Fake.scaling.binding.v == 1.25f, "NaN and Infinity: refused");
      Main.check(!sc.setText("0") && !sc.setText("-3") && Fake.scaling.binding.v == 1.25f, "below the mod's minimum: refused");
      Setting ti = Main.find(sb, "Title Scale"); Main.check(ti.getText().equals("1100") && !ti.setText("1401") && ti.setText("1,200") && Fake.title.binding.v == 1200f, "above the maximum refused, 1,200 accepted: " + ti.getText());
    }
    // the mod's own value can sit between two steps: undo has to put exactly that back
    Fake.slider.binding.v = 13; Fake.slider.pending = 13; History.clear();
    sl.setNumber(20); History.undoLast(java.util.List.of(sb)); Main.check(Fake.slider.binding.v == 13, "undo doesn't round to the slider's step: " + Fake.slider.binding.v);
    System.out.println(Main.failures == 0 ? "ALL PASSED" : Main.failures + " FAILED");
  }
}
