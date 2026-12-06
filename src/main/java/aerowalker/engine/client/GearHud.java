package aerowalker.engine.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.simibubi.create.foundation.gui.AllGuiTextures;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.neoforged.neoforge.client.event.RenderGuiLayerEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;

public final class GearHud {
   private static double speed;
   private GearHud() {
   }

   public static void onRenderLayer(RenderGuiLayerEvent.Pre event) {
      if (!PilotInput.isActive()) {
         speed = 0;
      } else {
         if (event.getName().equals(VanillaGuiLayers.EXPERIENCE_LEVEL)) {
            event.setCanceled(true);
         } else if (event.getName().equals(VanillaGuiLayers.EXPERIENCE_BAR)) {
            event.setCanceled(true);
            RenderSystem.enableBlend();
            RenderSystem.defaultBlendFunc();
            render(event.getGuiGraphics(), event.getPartialTick().getGameTimeDeltaPartialTick(false));
            RenderSystem.disableBlend();
         }

      }
   }

   private static void render(GuiGraphics g,float partial){
  var mc=Minecraft.getInstance();if(mc.options.hideGui){return;}
  var status=PilotInput.status();boolean measured=status.found();
  speed=measured?status.speed():0;
  int x=g.guiWidth()/2-91,y=g.guiHeight()-30;
  AllGuiTextures.TRAIN_HUD_FRAME.render(g,x-2,y+1);AllGuiTextures.TRAIN_HUD_SPEED_BG.render(g,x,y);
  float jump=PilotInput.jumpCharge(partial),dash=PilotInput.dashCharge(partial); boolean charging=jump>=0||dash>=0; double fraction=charging?Math.max(jump,dash):speed/25; var bar=AllGuiTextures.TRAIN_HUD_SPEED;int w=(int)(bar.getWidth()*Math.max(0,Math.min(1,fraction)));
  if((measured||charging)&&w>0)g.blit(bar.location,x,y,0,(float)bar.getStartX(),(float)bar.getStartY(),w,bar.getHeight(),256,256);
  float heat=measured?Math.max(0,Math.min(1,status.jetHeat())):0;
  if(heat>0){int heatWidth=(int)Math.ceil(bar.getWidth()*heat);
    g.blit(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("aerowalker","textures/gui/jet_heat.png"),x,y,0,0f,0f,heatWidth,bar.getHeight(),bar.getWidth(),bar.getHeight());
  }
  AllGuiTextures.TRAIN_HUD_DIRECTION.render(g,x+77,y-10);
  g.drawCenteredString(mc.font,charging?((jump>=0?"Jump ":"Dash ")+Math.round(fraction*100)+"%"):measured?String.format(java.util.Locale.ROOT,"%.1f m/s",speed):"-- m/s",x+91,y-19,0xfff2dfb0);
  g.drawCenteredString(mc.font,Integer.toString(Math.max(1,Math.min(5,PilotInput.gear()+1))),x+91,y,0xffffffff);
   }
}
