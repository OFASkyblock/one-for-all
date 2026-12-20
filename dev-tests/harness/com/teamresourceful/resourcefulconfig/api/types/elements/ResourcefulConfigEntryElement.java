package com.teamresourceful.resourcefulconfig.api.types.elements;
public interface ResourcefulConfigEntryElement { String id(); Object entry(); default boolean isHidden(){ return false; } }
