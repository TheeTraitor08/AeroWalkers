package aerowalker.client;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexFormat;
import aerowalker.engine.content.WalkerCoreBlockEntity;
import aerowalker.ControlsMod;
import aerowalker.legs.LegSettings;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import org.joml.Matrix4f;

public final class WalkingDirectionArrow extends RenderType {
 private WalkingDirectionArrow(){super("aerowalker_direction",DefaultVertexFormat.POSITION_COLOR,VertexFormat.Mode.TRIANGLES,256,false,false,
  ()->{POSITION_COLOR_SHADER.setupRenderState();NO_DEPTH_TEST.setupRenderState();COLOR_WRITE.setupRenderState();NO_CULL.setupRenderState();},
  ()->{NO_CULL.clearRenderState();COLOR_WRITE.clearRenderState();NO_DEPTH_TEST.clearRenderState();com.mojang.blaze3d.systems.RenderSystem.enableDepthTest();POSITION_COLOR_SHADER.clearRenderState();});}
 private static final RenderType ARROW=new WalkingDirectionArrow();
 public static void draw(WalkerCoreBlockEntity core,PoseStack stack,MultiBufferSource buffer){
  var mc=Minecraft.getInstance();if(mc.player==null||mc.level==null||!mc.player.isHolding(ControlsMod.LIMB_TUNER.get()))return;
  if(dev.ryanhcode.sable.Sable.HELPER.distanceSquaredWithSubLevels(mc.level,mc.player.position(),net.minecraft.world.phys.Vec3.atCenterOf(core.getBlockPos()))>32*32)return;
  var direction=LegSettings.forward(core);float dx=direction.getStepX(),dz=direction.getStepZ(),sx=-dz,sz=dx;
  var out=buffer.getBuffer(ARROW);Matrix4f m=stack.last().pose();

  float[][] points={{-.62f,-.10f},{.26f,-.10f},{.26f,.10f},{-.62f,-.10f},{.26f,.10f},{-.62f,.10f},{.20f,-.33f},{.83f,0},{.20f,.33f}};
  for(var p:points)out.addVertex(m,.5f+dx*p[0]+sx*p[1],1.08f,.5f+dz*p[0]+sz*p[1]).setColor(45,255,70,255);
 }
}
