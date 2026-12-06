package aerowalker.legs;
import aerowalker.engine.content.WalkerCoreBlockEntity;
import aerowalker.engine.walker.*;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3d;
import java.util.*;

public final class FlightLookahead {
 private record Sample(long tick,double correction){}
 private record Lane(Vec3 point,double clearance){}
 private static final Map<WalkerCoreBlockEntity,Sample> LAST=new WeakHashMap<>();
 public static void update(WalkerCoreBlockEntity c,ServerSubLevel s,List<LegRuntime> legs,Vec3 forward,Vector3d velocity){
  if(!c.flying||c.jetsStopping||!c.upright()||!WalkerFrame.isWorld(c.toSurface,c.frameScale)){LAST.remove(c);return;}
  Vec3 v=new Vec3(velocity.x,0,velocity.z);double speed=v.length();
  if(speed<.15){v=new Vec3(c.targetVelocity.x,0,c.targetVelocity.z);speed=v.length();}
  if(speed<.15||!Double.isFinite(speed)){LAST.remove(c);return;}
  Vec3 dir=v.normalize();double distance=Math.min(12,Math.max(1.5,speed*.75+1));double hover=Math.max(.5,aerowalker.FlightSupport.effectiveHover(c)*c.jetPower),correction=Double.NEGATIVE_INFINITY;
  var pose=s.logicalPose();var lanes=new ArrayList<Lane>();
  for(var l:legs)if(l.actualFoot!=null&&!l.arm&&lanes.size()<12)lanes.add(new Lane(l.actualFoot,hover));
  if(c.undersides!=null&&!c.undersides.isEmpty()){

   Vec3 side=new Vec3(-dir.z,0,dir.x);
   for(int f:new int[]{-1,1})for(int a:new int[]{-1,1}){var axis=dir.scale(f).add(side.scale(a));var q=c.undersides.stream().map(pose::transformPosition).max(Comparator.comparingDouble(p->p.dot(axis))).orElse(null);if(q!=null)lanes.add(new Lane(q,.55));}
  }
  if(lanes.isEmpty())lanes.add(new Lane(pose.transformPosition(Vec3.atCenterOf(c.getBlockPos())),1));
  for(var lane:lanes){var p=lane.point();var base=GroundProbe.down(c,s,p,.35,24);
   double reference=base==null?p.y-lane.clearance():base.point().y;
   for(double d=.5;d<=distance+.01;d+=.5){var ahead=GroundProbe.down(c,s,p.add(dir.scale(d)),5,24);if(ahead==null)continue;double delta=ahead.point().y-reference;
    if(delta>.12)correction=Math.max(correction,Math.min(5,ahead.point().y+lane.clearance()+.25-p.y));}}
  long tick=s.getLevel().getGameTime();var old=LAST.get(c);double need=Double.isFinite(correction)?Math.max(0,correction):0;double prev=old!=null&&tick-old.tick<=2?old.correction:0;double smooth=need>prev?Math.min(need,prev+1.25):Math.max(need,prev-.18);LAST.put(c,new Sample(tick,smooth));
  if(smooth>.01)c.heightError=Math.max(c.heightError,smooth);

  if(need>1.25){double factor=Math.max(.35,1-need*.13);c.targetVelocity.x*=factor;c.targetVelocity.z*=factor;}
 }
}
