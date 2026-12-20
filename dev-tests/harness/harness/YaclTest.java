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
    System.out.println(Main.failures == 0 ? "ALL PASSED" : Main.failures + " FAILED");
  }
}
