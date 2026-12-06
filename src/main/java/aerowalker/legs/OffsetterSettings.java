package aerowalker.legs;
import aerowalker.engine.content.LegJointBlockEntity;
import aerowalker.engine.walker.BuiltLeg;
import aerowalker.engine.walker.BuiltLegAssembler;
import aerowalker.engine.content.WalkerCoreBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.Vec3;
import java.util.List;
import java.util.BitSet;
import java.util.UUID;

public final class OffsetterSettings {
 public static boolean isOffsetter(BlockEntity be){return be instanceof LegJointBlockEntity&&be.getBlockState().getBlock() instanceof DynamicOffsetterBlock;}
 public static OffsetRotation rotation(BlockEntity be){int[] v=MachineSettings.values(be);return v.length==3&&isOffsetter(be)?OffsetRotation.of(v[0],v[1],v[2]):OffsetRotation.of(0,0,0);}
 public static Vec3 axis(BlockEntity be){double[] a=rotation(be).axis();return new Vec3(a[0],a[1],a[2]);}
 public static double angle(BlockEntity be){return rotation(be).angle();}
 public static boolean canEdit(BlockEntity be){return isOffsetter(be);}
 public static boolean retargetLive(LegJointBlockEntity joint,OffsetRotation rot){
  if(!(joint.getLevel() instanceof net.minecraft.server.level.ServerLevel level)||joint.child()==null)return false;
  var container=dev.ryanhcode.sable.api.sublevel.SubLevelContainer.getContainer(level);if(container==null)return false;
  boolean found=false;double[] axis=rot.axis();double angle=rot.angle();
  for(var sub:container.getAllSubLevels())for(var actor:sub.getPlot().getBlockEntityActors())if(actor instanceof WalkerCoreBlockEntity core){
   boolean updated=false;
   for(var leg:core.legs){var b=leg.built;
    for(int i=0;i<b.joints.size()&&i<b.restAxes.length&&i<b.angles.length;i++){
     if(!BlockPos.containing(b.joints.get(i).parentPlot).equals(joint.getBlockPos())||!joint.child().equals(b.joints.get(i).child))continue;
     System.arraycopy(axis,0,b.restAxes[i],0,3);b.restOffsets[i]=angle;b.angles[i]=angle;
     var fixed=(FixedOffsetChain)(Object)b.chain;fixed.aw$axis(i,axis);var bits=(BitSet)mask(b).clone();bits.set(i);restore(b,bits);
     ((FixedOffsetLeg)(Object)b).aw$refreshStandFoot();((LiveOffsetLeg)(Object)leg).aw$refreshGeometry();
     leg.groundSeek=false;b.prevDesired=null;b.prevDesiredRot=null;RigidPoseBlend.reset(b);leg.armChain=null;leg.flightFoot=null;leg.grounded=false;leg.state=aerowalker.engine.walker.LegRuntime.State.STANCE;
     leg.lastFoothold=null;leg.blockedTicks=0;leg.outOfReachTicks=0;leg.missedGround=0;leg.footingCooldown=0;leg.hangTicks=0;leg.hangLift=0;leg.takeoff=null;leg.settled=false;leg.swingHeight=0;
     if(leg.actualFoot!=null){leg.anchor=leg.actualFoot;leg.swingFrom=leg.anchor;leg.swingTo=leg.anchor;leg.swingTicks=1;}
     leg.actualFoot=null;
     updated=found=true;
    }
   }
   if(updated){core.setChanged();core.syncToClients();}
  }
  if(found)joint.setChild(joint.child(),new Vec3(axis[0],axis[1],axis[2]),joint.locked());return found;
 }
 public static BitSet mask(BuiltLeg b){return ((FixedOffsetLeg)(Object)b).aw$offsetMask();}
 public static boolean fixed(BuiltLeg b,int i){return i>=0&&mask(b).get(i);}
 public static void restore(BuiltLeg b,BitSet mask){
  int n=Math.min(b.angles.length,b.restOffsets.length);mask=(BitSet)mask.clone();if(mask.length()>n)mask.clear(n,mask.length());
  ((FixedOffsetLeg)(Object)b).aw$offsetMask(mask);
  if(mask.isEmpty())return;
  var chain=(FixedOffsetChain)(Object)b.chain;
  for(int i=mask.nextSetBit(0);i>=0;i=mask.nextSetBit(i+1)){chain.aw$axis(i,b.restAxes[i]);chain.aw$lock(i,b.restOffsets[i]);b.angles[i]=b.restOffsets[i];}
  b.chain.refreshLegLimits(b.restOffsets);
  ((FixedOffsetLeg)(Object)b).aw$refreshStandFoot();
 }
 public static void enforce(WalkerCoreBlockEntity c){for(var l:c.legs){var b=l.built;var bits=mask(b);for(int i=bits.nextSetBit(0);i>=0&&i<b.angles.length;i=bits.nextSetBit(i+1))b.angles[i]=b.restOffsets[i];}}

 public static BuiltLeg build(List<BuiltLeg.Joint> joints,List<UUID> segments,double[][] pivots,double[][] axes,double[] foot,boolean swivel,Vec3 normal,double[] offsets,Level level){
  BitSet mask=new BitSet();
  for(int i=0;i<joints.size();i++){
   var j=joints.get(i);var be=level.getBlockEntity(BlockPos.containing(j.parentPlot));if(!isOffsetter(be))continue;
   var rot=rotation(be);axes[i]=rot.axis();offsets[i]=rot.angle();mask.set(i);
  }
  var result=new BuiltLeg(joints,segments,pivots,axes,foot,swivel,normal,offsets);restore(result,mask);return result;
 }
}
