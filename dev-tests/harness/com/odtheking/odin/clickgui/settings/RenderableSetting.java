package com.odtheking.odin.clickgui.settings;
public abstract class RenderableSetting<T> { final String name, desc; protected T value; boolean hidden;
  protected RenderableSetting(String n, String d, T v){name=n;desc=d;value=v;}
  public String getName(){return name;} public String getDescription(){return desc;} public T getValue(){return value;} public void setValue(T v){value=v;} public boolean getHidden(){return hidden;}
  public RenderableSetting<T> hide(){hidden=true;return this;} }
