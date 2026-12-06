package aerowalker.client;
import aerowalker.power.*;
import dev.ryanhcode.sable.Sable;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.blockentity.*;
import net.minecraft.world.phys.Vec3;

public final class PowerWireRenderer implements BlockEntityRenderer<PowerNodeEntity> {
 public PowerWireRenderer(BlockEntityRendererProvider.Context ctx){}
 @Override public boolean shouldRenderOffScreen(PowerNodeEntity be){return be.kind()==PowerNodeBlock.Kind.CONNECTOR;}
 @Override public void render(PowerNodeEntity e,float partial,PoseStack pose,MultiBufferSource buffers,int light,int overlay){
  e.registerVisible();var level=e.getLevel();if(level==null||e.kind()!=PowerNodeBlock.Kind.CONNECTOR)return;for(var id:e.links()){var dest=PowerNodeEntity.find(level,id);if(dest==null||e.id()==null||(dest.links().contains(e.id())&&e.id().compareTo(id)>0))continue;renderWire(e,dest,pose,buffers);}
 }
 private void renderWire(PowerNodeEntity e,PowerNodeEntity dest,PoseStack pose,MultiBufferSource buffers){var level=e.getLevel();
  Vec3 from=e.worldTerminal(),to=dest.worldTerminal();double length=from.distanceTo(to);if(!Double.isFinite(length)||length>.01+PowerNodeEntity.WIRE_RANGE||length<.01)return;
  var sub=Sable.HELPER.getContaining(level,e.getBlockPos());Vec3 origin=Vec3.atLowerCornerOf(e.getBlockPos());var buffer=buffers.getBuffer(RenderType.lines());Vec3 prev=e.terminal().subtract(origin);
  int segments=Math.max(4,(int)Math.ceil(length*3));for(int i=1;i<=segments;i++){double t=i/(double)segments;Vec3 world=from.lerp(to,t).add(0,-Math.min(.45,length*.04)*4*t*(1-t),0);Vec3 p=(sub==null?world:sub.logicalPose().transformPositionInverse(world)).subtract(origin);Vec3 n=p.subtract(prev).normalize();for(Vec3 v:new Vec3[]{prev,p})buffer.addVertex(pose.last(),(float)v.x,(float)v.y,(float)v.z).setColor(192,112,55,255).setNormal(pose.last(),(float)n.x,(float)n.y,(float)n.z);prev=p;}
 }
}
