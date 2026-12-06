package aerowalker.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.Font;

final class WorkshopUi {
 static final int INK=0xff222628, PAPER=0xffeee7d7, GOLD=0xffdcb17b, COPPER=0xffa36346;
 private static final int PANEL=0xff34383a, RIM=0xff64686a, BORDER=0xff17191b;
 static void panel(GuiGraphics g,int x,int y,int w,int h,int face){
  boolean neutral=face==COPPER;
  int inside=neutral?PANEL:face;
  g.fill(x,y,x+w,y+h,BORDER);
  g.fill(x+1,y+1,x+w-1,y+h-1,neutral?RIM:0xff8f7559);
  g.fill(x+2,y+2,x+w-2,y+h-2,inside);
  g.fill(x+2,y+h-3,x+w-2,y+h-2,neutral?0xff24282a:0xffa68a68);
 }
 static void frame(GuiGraphics g,Font f,String title,int x,int y,int w,int h,String texture){
  var id=net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("aerowalker","textures/gui/"+texture+".png");
  g.blit(id,x,y,0f,0f,w,h,w,h);
  text(g,f,title,x+w/2,y+9,0xffffe4bf);
 }
 static void inset(GuiGraphics g,int x,int y,int w,int h){
  g.fill(x,y,x+w,y+h,BORDER);
  g.fill(x+1,y+1,x+w-1,y+h-1,RIM);
  g.fill(x+2,y+2,x+w-2,y+h-2,0xff303436);
  g.fill(x+2,y+2,x+w-2,y+3,0xff222527);
 }
 static void text(GuiGraphics g,Font f,String s,int center,int y,int c){g.drawString(f,s,center-f.width(s)/2,y,c,false);}
 static void key(GuiGraphics g,Font f,String s,int x,int y,int w){panel(g,x,y,w,15,0xffc0c1bb);text(g,f,s,x+w/2,y+4,INK);}
}
