package dev.isxander.yacl3.gui.controllers.string; public interface IStringController<T> { String getString(); void setFromString(String v); default boolean isInputValid(String s){ return true; } }
