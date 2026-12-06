package aerowalker.client;
import aerowalker.engine.client.LegJointRenderer;
import aerowalker.engine.content.LegJointBlock;
import aerowalker.engine.content.LegJointBlockEntity;
import aerowalker.legs.OffsetterSettings;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.resources.ResourceLocation;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import java.util.List;
public final class OffsetterModels {
 public static final ModelResourceLocation BASE=model("dynamic_offsetter_base"),MIDDLE=model("dynamic_offsetter_middle"),TIP=model("dynamic_offsetter_tip");
 public static final ModelResourceLocation FOOT_BASE=model("dynamic_foot_base"),FOOT_MIDDLE=model("dynamic_foot_middle"),FOOT_TIP=model("dynamic_foot_tip");
 private static ModelResourceLocation model(String name){return ModelResourceLocation.standalone(ResourceLocation.fromNamespaceAndPath("aerowalker","block/"+name));}
 public static List<LegJointRenderer.Part> pose(LegJointBlockEntity joint,Quaternionf actual){
  var f=joint.getBlockState().getValue(LegJointBlock.FACING);
  var facing=new Quaternionf().rotationTo(new Vector3f(0,0,-1),new Vector3f(f.getStepX(),f.getStepY(),f.getStepZ()));
  var q=OffsetterSettings.rotation(joint);var bend=actual!=null?new Quaternionf(actual):new Quaternionf((float)q.x(),(float)q.y(),(float)q.z(),(float)q.w());
  var half=new Quaternionf().slerp(bend,.5f);
  boolean foot=joint.getBlockState().getBlock() instanceof aerowalker.legs.DynamicFootBlock;
  return List.of(new LegJointRenderer.Part(foot?FOOT_BASE:BASE,new Quaternionf(facing)),new LegJointRenderer.Part(foot?FOOT_MIDDLE:MIDDLE,half.mul(facing)),new LegJointRenderer.Part(foot?FOOT_TIP:TIP,bend.mul(facing)));
 }
}
