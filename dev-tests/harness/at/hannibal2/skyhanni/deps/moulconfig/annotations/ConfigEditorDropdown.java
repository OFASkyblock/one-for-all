package at.hannibal2.skyhanni.deps.moulconfig.annotations; import java.lang.annotation.*; @Retention(RetentionPolicy.RUNTIME) public @interface ConfigEditorDropdown { String[] values() default {}; }
