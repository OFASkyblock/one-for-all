package com.butcher;
public final class ButcherClient { public static Cfg config = new Cfg();
  public enum AnimationMode { NONE, GUILLOTINE, SCOPE }
  public static final class Cfg { public int animationDurationMs = 2600; public boolean petDropFirework = true; public AnimationMode animationMode = AnimationMode.SCOPE;
    public AnimationMode lastStyle = AnimationMode.SCOPE; public boolean welcomed = true;
    public boolean vanguardAnimation = true; public boolean vanguardHideChat = true; public int vanguardSpeed = 100; public int vanguardVolume = 100;
    public boolean dianaAnimation = true; public int dianaBusts = 0; public int dianaHidePct = 5;
    public int cutsceneVolume = 75; public int minWorth = 0;
    public static final long[] MIN = {1}; public java.util.List<String> list = new java.util.ArrayList<>(); public int saves; public void save(){ saves++; } } }
