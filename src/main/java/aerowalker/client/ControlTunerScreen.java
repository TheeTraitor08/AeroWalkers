package aerowalker.client;

import com.simibubi.create.foundation.gui.AllIcons;
import com.simibubi.create.foundation.gui.widget.IconButton;
import aerowalker.engine.client.PilotInput;
import aerowalker.legs.TuningPackets;
import net.createmod.catnip.gui.AbstractSimiScreen;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;

public final class ControlTunerScreen extends AbstractSimiScreen {
 private static final int W=248,H=210;
 private final BlockPos pos;
 private final boolean redstone;
 public static void open(BlockPos p,boolean r){Minecraft.getInstance().setScreen(new ControlTunerScreen(p,r));}
 private ControlTunerScreen(BlockPos p,boolean r){super(Component.literal("Control Tuner"));pos=p;redstone=r;}
 @Override protected void init(){setWindowSize(W,H);super.init();
  if(!redstone){IconButton links=new IconButton(guiLeft+7,guiTop+187,AllIcons.I_CONFIG_OPEN);links.setToolTip(Component.literal("Configure Redstone Link frequencies"));links.withCallback(()->{PacketDistributor.sendToServer(new TuningPackets.OpenLinks(pos));onClose();});addRenderableWidget(links);}
  IconButton close=new IconButton(guiLeft+197,guiTop+187,AllIcons.I_CONFIRM);close.setToolTip(Component.literal("Close"));close.withCallback(this::onClose);addRenderableWidget(close);
 }
 private String key(KeyMapping k){var binding=k.getKey();if(binding.getType()==com.mojang.blaze3d.platform.InputConstants.Type.MOUSE){return switch(binding.getValue()){case 0->"LMB";case 1->"RMB";case 2->"MMB";default->"Mouse "+(binding.getValue()+1);};}return k.getTranslatedKeyMessage().getString();}
 private void entry(GuiGraphics g,int x,int y,String keys,String action){
  WorkshopUi.panel(g,x,y,116,16,WorkshopUi.COPPER);
  String shortKey=font.plainSubstrByWidth(keys,46);WorkshopUi.key(g,font,shortKey,x+2,y+1,50);
  g.drawString(font,font.plainSubstrByWidth(action,60),x+55,y+4,WorkshopUi.PAPER,false);
 }
 private void pair(GuiGraphics g,int x,int y,KeyMapping k,String action){entry(g,x,y,key(k),action);}
 @Override protected void renderWindow(GuiGraphics g,int mouseX,int mouseY,float partial){
  int x=guiLeft,y=guiTop;WorkshopUi.frame(g,font,redstone?"Redstone Controller":"Pilot Controls",x,y,W,H,redstone?"redstone_controls":"pilot_tuner");
  if(redstone){
   WorkshopUi.text(g,font,"Signal inputs relative to the controller",x+W/2,y+31,WorkshopUi.PAPER);
   entry(g,x+5,y+53,"Front","Forward");entry(g,x+127,y+53,"Back","Reverse");
   entry(g,x+5,y+72,"Left","Turn left");entry(g,x+127,y+72,"Right","Turn right");
   entry(g,x+66,y+91,"Top","Height");
   WorkshopUi.text(g,font,"Signal strength 0–15",x+W/2,y+121,WorkshopUi.PAPER);
   WorkshopUi.text(g,font,"Front/back and left/right are differential.",x+W/2,y+137,WorkshopUi.PAPER);
  }else{
   var o=Minecraft.getInstance().options;
   WorkshopUi.text(g,font,"Movement",x+63,y+29,WorkshopUi.GOLD);WorkshopUi.text(g,font,"Walker actions",x+185,y+29,WorkshopUi.GOLD);
   pair(g,x+5,y+42,o.keyUp,"Forward");pair(g,x+5,y+59,o.keyDown,"Reverse");pair(g,x+5,y+76,o.keyLeft,"Left");pair(g,x+5,y+93,o.keyRight,"Right");
   entry(g,x+5,y+110,"Wheel","Gear");pair(g,x+5,y+127,o.keyJump,"Jump");pair(g,x+5,y+144,o.keySprint,"Gallop");pair(g,x+5,y+161,o.keyShift,"Leave");
   pair(g,x+127,y+42,PilotInput.RAISE,"Raise hull");pair(g,x+127,y+59,PilotInput.LOWER,"Lower hull");pair(g,x+127,y+76,PilotInput.CRAB,"Crab walk");pair(g,x+127,y+93,PilotInput.FLIGHT,"Flight");
   for(int i=0;i<4;i++)entry(g,x+127,y+110+i*17,key(PilotInput.redstoneKey(i)),"Link "+(i+1));
   g.drawString(font,"Redstone links",x+29,y+192,WorkshopUi.PAPER,false);
  }
  g.drawString(font,"Done",x+219,y+192,WorkshopUi.PAPER,false);
 }
}
