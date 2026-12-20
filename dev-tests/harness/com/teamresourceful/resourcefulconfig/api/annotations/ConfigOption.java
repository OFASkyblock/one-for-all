package com.teamresourceful.resourcefulconfig.api.annotations;
import java.lang.annotation.*;
public final class ConfigOption { @Retention(RetentionPolicy.RUNTIME) public @interface Range { double min(); double max(); } }
