package com.teamresourceful.resourcefulconfig.api.types.entries;
import com.teamresourceful.resourcefulconfig.api.types.options.*;
public interface ResourcefulConfigValueEntry { EntryType type(); EntryData options(); boolean isArray(); Object get(); Object[] getArray(); Class<?> objectType();
  byte getByte(); boolean setByte(byte v); short getShort(); boolean setShort(short v); int getInt(); boolean setInt(int v); long getLong(); boolean setLong(long v);
  float getFloat(); boolean setFloat(float v); double getDouble(); boolean setDouble(double v); boolean getBoolean(); boolean setBoolean(boolean v);
  String getString(); boolean setString(String v); Enum<?> getEnum(); boolean setEnum(Enum<?> v); }
