package aerowalker.legs;
import aerowalker.engine.content.WalkerCoreBlockEntity;
import aerowalker.engine.network.WalkerControlPayload;
import aerowalker.engine.walker.*;
import dev.ryanhcode.sable.companion.math.Pose3dc;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import java.util.*;

public final class SpatialArms {
 private static final class Aim { LegRuntime leg; double yaw,radius,height,scroll; double[] axis,radial; int up,side; boolean pitchDirty; Vec3 target; }
 private static final Map<WalkerCoreBlockEntity,Aim> AIMS=new WeakHashMap<>();
 public static boolean supports(LegRuntime l){return l!=null&&l.arm&&!l.built.joints.isEmpty()&&!OffsetterSettings.fixed(l.built,0)&&l.built.joints.get(0).swivel&&l.built.restAxes.length>0&&l.built.restAxes[0][1]>.8;}
 public static boolean scroll(WalkerCoreBlockEntity c,int limb,double amount){var l=WalkerLimbs.limb(c,limb);if(!supports(l))return false;Aim a=AIMS.get(c);if(a==null||a.leg!=l){a=init(c,l);AIMS.put(c,a);}a.scroll=GaitLaw.clamp(a.scroll+amount,-24,24);return true;}
 private static Aim init(WalkerCoreBlockEntity c,LegRuntime l){
  Aim a=new Aim();a.leg=l;var b=l.built;double[] r=b.restPivots[0],q=b.angles.clone();a.yaw=q[0];q[0]=0;double[] end=SpatialIK.end(b.restPivots,b.restAxes,b.restFoot,q);
  Vec3 axis=new Vec3(b.restAxes[0][0],b.restAxes[0][1],b.restAxes[0][2]).normalize();Vec3 delta=new Vec3(end[0]-r[0],end[1]-r[1],end[2]-r[2]);a.height=delta.dot(axis);Vec3 radial=delta.subtract(axis.scale(a.height));a.radius=radial.length();
  if(radial.lengthSqr()<.0025){for(int i=1;i<b.restPivots.length&&radial.lengthSqr()<.0025;i++){var v=b.restPivots[i];Vec3 d=new Vec3(v[0]-r[0],v[1]-r[1],v[2]-r[2]);radial=d.subtract(axis.scale(d.dot(axis)));}}
  if(radial.lengthSqr()<.0025){Vec3 basis=Math.abs(axis.x)<.8?new Vec3(1,0,0):new Vec3(0,0,1);radial=basis.subtract(axis.scale(basis.dot(axis)));}
  radial=radial.normalize();a.axis=new double[]{axis.x,axis.y,axis.z};a.radial=new double[]{radial.x,radial.y,radial.z};a.up=c.manualUp;a.side=c.manualFwd;return a;
 }
 public static boolean pitchJoint(LegRuntime l,int i){if(i==0)return false;var a=l.built.restAxes[0];var b=l.built.restAxes[i];return !l.built.joints.get(i).swivel&&Math.abs(a[0]*b[0]+a[1]*b[1]+a[2]*b[2])<.35;}
 public static boolean update(WalkerCoreBlockEntity c,Pose3dc pose,BlockPos origin){
  var l=WalkerLimbs.limb(c,c.manualLimb);if(!supports(l)){var old=AIMS.remove(c);if(old!=null&&old.leg.arm){old.leg.manualFoot=null;old.leg.manualAim=null;old.leg.manualHand=null;}return false;}
  if(c.getLevel().getGameTime()-c.lastInputTime>20)return AIMS.containsKey(c);
  Aim a=AIMS.get(c);if(a==null||a.leg!=l){a=init(c,l);AIMS.put(c,a);}
  for(var other:c.legs)if(other!=l&&other.arm&&other.manualFoot!=null){other.manualFoot=null;other.manualAim=null;other.manualHand=null;}
  int du=WalkerControlPayload.countsMoved(c.manualUp,a.up),ds=WalkerControlPayload.countsMoved(c.manualFwd,a.side);a.up=c.manualUp;a.side=c.manualFwd;
  var b=l.built;double reach=b.chain.reach();double sign=b.restAxes[0][1]<-.5?-1:1;
  a.yaw+=sign*GaitLaw.clamp(ds,-250,250)*.008;
  if(du!=0||Math.abs(a.scroll)>1e-8)a.pitchDirty=true;
  a.height=GaitLaw.clamp(a.height+GaitLaw.clamp(du,-250,250)*Math.min(.035,reach*.009),-reach*.995,reach*.995);
  double maxRadius=Math.sqrt(Math.max(.0025,reach*reach-a.height*a.height));
  a.radius=GaitLaw.clamp(a.radius+a.scroll*Math.max(.20,reach*.09),.02,maxRadius);a.scroll=0;
  var limit=LegSettings.limits(c.getLevel().getBlockEntity(BlockPos.containing(b.joints.get(0).parentPlot)));if(LegSettings.customLimits(c.getLevel().getBlockEntity(BlockPos.containing(b.joints.get(0).parentPlot))))a.yaw=GaitLaw.clamp(a.yaw,limit.min(),limit.max());
  a.target=targetAt(c,l,b.angles[0]);
  l.manualAim=null;l.manualHand=null;l.manualFoot=a.target.add(Vec3.atLowerCornerOf(origin));l.state=LegRuntime.State.STANCE;l.grounded=false;l.takeoff=null;l.anchor=pose.transformPosition(l.manualFoot);c.limbSeenUp=c.manualUp;c.limbSeenFwd=c.manualFwd;return true;
 }
 public static boolean needsPitch(WalkerCoreBlockEntity c,LegRuntime l){Aim a=AIMS.get(c);return a!=null&&a.leg==l&&a.pitchDirty;}
 public static void pitchReached(WalkerCoreBlockEntity c,LegRuntime l){Aim a=AIMS.get(c);if(a!=null&&a.leg==l)a.pitchDirty=false;}
 public static double yaw(WalkerCoreBlockEntity c,LegRuntime l,double old){Aim a=AIMS.get(c);return a!=null&&a.leg==l?old+GaitLaw.clamp(a.yaw-old,-.22,.22):old;}
 public static Vec3 targetAt(WalkerCoreBlockEntity c,LegRuntime l,double old){Aim a=AIMS.get(c);if(a==null||a.leg!=l)return null;var b=l.built;double[] p=SpatialIK.axisRadial(b.restPivots[0],a.axis,a.radial,a.radius,a.height,yaw(c,l,old));return new Vec3(p[0],p[1],p[2]);}
 public static Vec3 target(WalkerCoreBlockEntity c,LegRuntime l){Aim a=AIMS.get(c);return a!=null&&a.leg==l?a.target:null;}
 public static void clear(WalkerCoreBlockEntity c){AIMS.remove(c);}
}
