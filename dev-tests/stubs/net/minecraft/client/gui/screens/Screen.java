package net.minecraft.client.gui.screens;
import net.minecraft.client.gui.*; import net.minecraft.client.gui.components.events.GuiEventListener; import net.minecraft.client.input.*; import net.minecraft.network.chat.Component;
public class Screen { protected net.minecraft.client.Minecraft minecraft; protected Font font; public int width, height;
 protected Screen(Component c){} protected void init(){} public boolean isPauseScreen(){return true;} public void onClose(){} public void removed(){}
 public void extractRenderState(GuiGraphicsExtractor g, int x, int y, float p){}
 public boolean mouseClicked(MouseButtonEvent e, boolean d){return false;} public boolean mouseDragged(MouseButtonEvent e, double x, double y){return false;}
 public boolean mouseReleased(MouseButtonEvent e){return false;} public boolean mouseScrolled(double a,double b,double c,double d){return false;}
 public boolean keyPressed(KeyEvent e){return false;}
 protected <T extends GuiEventListener & net.minecraft.client.gui.components.Renderable> T addRenderableWidget(T t){return t;}
 protected void setInitialFocus(GuiEventListener l){} public void setFocused(GuiEventListener l){} protected void removeWidget(GuiEventListener l){} }
