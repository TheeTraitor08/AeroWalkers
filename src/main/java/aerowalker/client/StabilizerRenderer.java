package aerowalker.client;
import aerowalker.StabilizerEntity;
import com.simibubi.create.content.kinetics.base.KineticBlockEntityRenderer;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.resources.ResourceLocation;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.sublevel.ClientSubLevel;
import org.joml.Vector3d;
import java.util.WeakHashMap;
public final class StabilizerRenderer extends KineticBlockEntityRenderer<StabilizerEntity> {
 public static final ModelResourceLocation ROTOR=ModelResourceLocation.standalone(ResourceLocation.fromNamespaceAndPath("aerowalker","block/stabilizer_rotor"));
 public static final ModelResourceLocation SHAFT=ModelResourceLocation.standalone(ResourceLocation.fromNamespaceAndPath("aerowalker","block/stabilizer_shaft"));
 private record Motion(double tick,double angle,double tilt,double rate){}
 private final WeakHashMap<StabilizerEntity,Motion> motion=new WeakHashMap<>();
 public StabilizerRenderer(BlockEntityRendererProvider.Context context){super(context);}
 @Override protected void renderSafe(StabilizerEntity be,float partial,PoseStack pose,MultiBufferSource buffer,int light,int overlay){
  float shaft=getAngleForBe(be,be.getBlockPos(),be.axis());
  double speed=be.getSpeed(),tilt=0;
  if(be.getLevel()!=null&&Sable.HELPER.getContaining(be.getLevel(),be.getBlockPos()) instanceof ClientSubLevel hull){var up=hull.renderPose(partial).orientation().transformInverse(new Vector3d(0,1,0),new Vector3d());tilt=switch(be.axis()){case X->-Math.atan2(up.z,up.y);case Z->Math.atan2(up.x,up.y);case Y->{var f=hull.renderPose(partial).orientation().transform(new Vector3d(0,0,1));yield Math.atan2(f.x,f.z);}};}
  double now=be.getLevel()==null?0:be.getLevel().getGameTime()+partial;
  var m=motion.get(be);double dt=m==null?0:Math.max(0,Math.min(2,now-m.tick()));double phase=m==null?0:m.angle();

  double tiltRate=m==null||dt<1e-5?0:Math.atan2(Math.sin(tilt-m.tilt()),Math.cos(tilt-m.tilt()))/dt;
  double error=be.axis()==net.minecraft.core.Direction.Axis.Y?0:tilt-Math.toRadians(be.tiltSignal()*3);double demand=Math.abs(error)<.008&&Math.abs(tiltRate)<.003?0:Math.max(-1,Math.min(1,-(error*3+tiltRate*12)));
  double target=Math.abs(speed)*Math.PI/600*demand;
  if(be.isOverStressed()||Math.abs(speed)<.01)target=0;
  double rate=m==null?0:m.rate()+(target-m.rate())*(1-Math.exp(-dt*.45));
  phase=(phase+dt*rate)%(Math.PI*2);motion.put(be,new Motion(now,phase,tilt,rate));
  pose.pushPose();pose.translate(.5,.5,.5);
  switch(be.axis()){case X->pose.mulPose(Axis.YP.rotationDegrees(90));case Y->pose.mulPose(Axis.XP.rotationDegrees(90));case Z->{}}
  draw(be,pose,buffer,light,overlay,SHAFT,shaft);draw(be,pose,buffer,light,overlay,ROTOR,(float)phase);pose.popPose();
 }
 private void draw(StabilizerEntity be,PoseStack pose,MultiBufferSource buffer,int light,int overlay,ModelResourceLocation model,float angle){pose.pushPose();pose.mulPose(Axis.ZP.rotation(angle));pose.translate(-.5,-.5,-.5);var mc=Minecraft.getInstance();mc.getBlockRenderer().getModelRenderer().renderModel(pose.last(),buffer.getBuffer(RenderType.solid()),be.getBlockState(),mc.getModelManager().getModel(model),1,1,1,light,overlay);pose.popPose();}
}
