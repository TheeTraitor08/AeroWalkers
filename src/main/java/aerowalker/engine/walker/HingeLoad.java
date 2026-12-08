package aerowalker.engine.walker;

import aerowalker.engine.content.LegJointBlock;
import aerowalker.engine.content.LegJointBlockEntity;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;

 
final class HingeLoad {
 private HingeLoad(){}
 static double units(ServerSubLevel hull,LegRuntime leg){
  if(leg.arm||leg.damaged||leg.built.joints.isEmpty())return 1;
  var level=hull.getLevel();var container=SubLevelContainer.getContainer(level);if(container==null)return 1;
  var stages=new java.util.ArrayList<Integer>();
  for(var joint:leg.built.joints){
   if(joint.swivel||!(level.getBlockEntity(BlockPos.containing(joint.parentPlot)) instanceof LegJointBlockEntity primary)||primary.getBlockState().getBlock().getClass()!=LegJointBlock.class)continue;
   if(!(container.getSubLevel(joint.parent) instanceof ServerSubLevel parent)||!(container.getSubLevel(joint.child) instanceof ServerSubLevel child))return 1;
   int count=1;var face=primary.getBlockState().getValue(LegJointBlock.FACING);
   for(var actor:parent.getPlot().getBlockEntityActors())if(actor instanceof LegJointBlockEntity extra&&extra!=primary&&!extra.isRemoved()&&joint.child.equals(extra.child())&&extra.getBlockState().getBlock()==primary.getBlockState().getBlock()&&extra.getBlockState().getValue(LegJointBlock.FACING)==face){
    Vec3 d=Vec3.atCenterOf(extra.getBlockPos()).subtract(joint.parentPlot);
    if(d.lengthSqr()<.5||d.cross(joint.axis).lengthSqr()>1e-6)continue;
    var seed=BlockPos.containing(joint.childPlot.add(d)).relative(face);
    if(level.isLoaded(seed)&&!level.getBlockState(seed).isAir()&&dev.ryanhcode.sable.Sable.HELPER.getContaining(level,seed)==child)count++;
   }
   stages.add(count);
  }
  return aerowalker.engine.core.PlatformLoad.hingeUnits(stages.stream().mapToInt(Integer::intValue).toArray());
 }
}
