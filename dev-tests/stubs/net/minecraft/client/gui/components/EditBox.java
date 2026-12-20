package net.minecraft.client.gui.components;
import net.minecraft.client.gui.Font; import net.minecraft.network.chat.Component; import java.util.function.Consumer;
public class EditBox implements Renderable, net.minecraft.client.gui.components.events.GuiEventListener {
 public EditBox(Font f, int x, int y, int w, int h, Component c){} public void setMaxLength(int m){} public void setHint(Component c){} public void setValue(String s){}
 public String getValue(){return "";} public void setResponder(Consumer<String> r){} public int getX(){return 0;} public int getWidth(){return 0;} }
