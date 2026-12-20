package com.teamresourceful.resourcefulconfig.api.types.options;
public record TranslatableValue(String value, String translation) { public String toLocalizedString(){ return value; } }
