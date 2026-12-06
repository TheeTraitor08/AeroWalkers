package aerowalker.legs;
import aerowalker.engine.content.WalkerCoreBlockEntity;
import aerowalker.engine.walker.*;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import java.util.*;

public final class LimbIK {
 private static final ThreadLocal<Set<LegRuntime>> OWNED=new ThreadLocal<>();
 private static final Map<WalkerCoreBlockEntity,Long> LAST_IK=new WeakHashMap<>();
 public static List<LegRuntime> unmanaged(WalkerCoreBlockEntity c){var s=OWNED.get();return s==null?c.legs:c.legs.stream().filter(l->!s.contains(l)).toList();}
 public static void end(){OWNED.remove();}
 public static void begin(WalkerCoreBlockEntity c,ServerSubLevel hull){
  Set<LegRuntime> owned=Collections.newSetFromMap(new IdentityHashMap<>());OWNED.set(owned);
  if(c.getLevel()==null)return;
  var pose=WalkerFrame.pose(hull.logicalPose(),c.toSurface,WalkerFrame.scaleOf(hull.logicalPose()));
  long tick=c.getLevel().getGameTime();boolean fresh=!Objects.equals(LAST_IK.put(c,tick),tick);if(fresh)SpatialArms.update(c,pose,c.getBlockPos());
  for(var l:c.legs){var b=l.built;if(b.angles.length==0||b.joints.size()!=b.angles.length||b.restOffsets.length!=b.angles.length||l.grip!=null||l.heldElsewhere())continue;
   if(!SpatialArms.supports(l)||SpatialArms.target(c,l)==null)continue;
   double[] old=b.angles.clone();for(int i=0;i<old.length;i++)if(!Double.isFinite(old[i]))old[i]=b.restOffsets[i];
   owned.add(l);if(!fresh)continue;
   double[] lo=new double[old.length],hi=new double[old.length];
   for(int i=0;i<old.length;i++){var joint=c.getLevel().getBlockEntity(BlockPos.containing(b.joints.get(i).parentPlot));var limit=LegSettings.limits(joint);lo[i]=limit.min();hi[i]=limit.max();if(i==0){double yaw=SpatialArms.yaw(c,l,old[i]);if(LegSettings.customLimits(joint))yaw=GaitLaw.clamp(yaw,lo[i],hi[i]);lo[i]=hi[i]=yaw;}else if(!SpatialArms.pitchJoint(l,i)){lo[i]=hi[i]=GaitLaw.clamp(old[i],lo[i],hi[i]);}}
   Vec3 local=SpatialArms.targetAt(c,l,old[0]);if(local==null)continue;double[] desired={local.x,local.y,local.z};double[] q=old.clone();
   for(int i=0;i<q.length;i++)if(lo[i]==hi[i])q[i]=lo[i];
   double error=SpatialArms.needsPitch(c,l)?SpatialIK.solveRecover(b.restPivots,b.restAxes,b.restFoot,desired,q,lo,hi,24):0;
   if(!Double.isFinite(error))continue;
   for(int i=0;i<q.length;i++){double delta=q[i]-old[i];b.angles[i]=lo[i]==hi[i]?lo[i]:GaitLaw.clamp(old[i]+GaitLaw.clamp(delta,-.32,.32),lo[i],hi[i]);}
   if(SpatialArms.needsPitch(c,l)){var achieved=SpatialIK.end(b.restPivots,b.restAxes,b.restFoot,b.angles);double e=Math.hypot(Math.hypot(achieved[0]-desired[0],achieved[1]-desired[1]),achieved[2]-desired[2]);if(e<.035)SpatialArms.pitchReached(c,l);}
  }
 }
}
