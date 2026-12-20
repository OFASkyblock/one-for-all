package com.odtheking.odin.clickgui.settings.impl;
public final class NumberSetting<E extends Number> extends com.odtheking.odin.clickgui.settings.RenderableSetting<E> {
  private final double minimum, maximum, step; private final E def;
  public NumberSetting(String n, E v, double min, double max, double step){ super(n, "", v); def = v; minimum = min; maximum = max; this.step = step; }
  public E getDefault(){ return def; }
  @SuppressWarnings("unchecked") @Override public void setValue(E v){ double d = Math.max(minimum, Math.min(maximum, Math.round(v.doubleValue() / step) * step)); value = (E) (def instanceof Integer ? (Object) (int) Math.round(d) : (Object) d); } }
