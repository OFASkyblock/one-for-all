package com.odtheking.odin.clickgui.settings.impl;
public final class SelectorSetting<E extends Enum<E>> extends com.odtheking.odin.clickgui.settings.RenderableSetting<E> {
  public SelectorSetting(String n, E v){ super(n, "", v); }
  public java.util.List<E> getOptions(){ return java.util.List.of(value.getDeclaringClass().getEnumConstants()); } }
