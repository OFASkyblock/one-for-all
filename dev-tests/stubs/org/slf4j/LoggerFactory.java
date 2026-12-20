package org.slf4j;
public class LoggerFactory { public static Logger getLogger(String n){ return new Logger(){
  public void info(String s, Object... a){ System.out.println("    [log info] " + s + " " + java.util.Arrays.toString(a)); }
  public void warn(String s, Object... a){ System.out.println("    [log warn] " + s + " " + java.util.Arrays.toString(a)); }
  public void error(String s, Object... a){ System.out.println("    [log error] " + s + " " + java.util.Arrays.toString(a)); } }; } }
