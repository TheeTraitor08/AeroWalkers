package aerowalker.legs;

import aerowalker.engine.content.WalkerCoreBlockEntity;
import aerowalker.engine.walker.*;
import dev.ryanhcode.sable.companion.math.Pose3dc;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaterniond;
import org.joml.Vector3d;

public final class DynamicFeet {
 private DynamicFeet() {}
 public static boolean reachable(LegRuntime leg, Pose3dc pose, net.minecraft.core.BlockPos core, Vec3 foot) {
  return preview(leg,pose,core,foot,leg.built.angles.clone())<=.12;
 }
 public static double preview(LegRuntime leg, Pose3dc pose, net.minecraft.core.BlockPos core, Vec3 foot,double[] angles) {
  var b=leg.built;int last=angles.length-1;
  if(last<1)return Double.POSITIVE_INFINITY;
  if(b.staticFoot){Vec3 target=pose.transformPositionInverse(foot).subtract(Vec3.atLowerCornerOf(core));angles[last]=0;return b.chain.solveContact(last-1,b.restFoot,new double[]{target.x,target.y,target.z},angles,12,.08,null);}
  Vec3 local=pose.transformPositionInverse(foot).subtract(Vec3.atLowerCornerOf(core));
  var heading=pose.orientation().transform(new Vector3d(1,0,0));
  double yaw=Math.atan2(-heading.z,heading.x);
  if(leg.grounded&&leg.state==LegRuntime.State.STANCE&&foot.equals(leg.anchor)&&Double.isFinite(leg.plantedSoleYaw))yaw=leg.plantedSoleYaw;
  var orientation=new Quaterniond(pose.orientation()).conjugate().mul(new Quaterniond().rotationY(yaw));
  double[] pivot=b.restPivots[last];
  var offset=orientation.transform(new Vector3d(b.restFoot[0]-pivot[0],b.restFoot[1]-pivot[1],b.restFoot[2]-pivot[2]));
  double[] ankle={local.x-offset.x,local.y-offset.y,local.z-offset.z};
  if(aerowalker.engine.core.JointChain.dist(b.restPivots[0],ankle)>b.chain.reach()+.12)return Double.POSITIVE_INFINITY;
  return b.chain.solveContact(last-1,pivot,ankle,angles,10,.08,null);
 }
 public static void solve(WalkerCoreBlockEntity core, ServerSubLevel hull, LegRuntime leg, Pose3dc pose, Vec3 foot, Vec3 target, double[] angles) {
  var b=leg.built; int last=angles.length-1;
  if(last<0)return;
  if(b.staticFoot){b.chain.lockJoint(last,0);angles[last]=0;if(last>0)b.chain.solveContact(last-1,b.restFoot,new double[]{target.x,target.y,target.z},angles,18,.025,leg.stanceReference());leg.soleNormal=new Vec3(0,1,0);return;}
  boolean planted=leg.grounded&&leg.state==LegRuntime.State.STANCE;
  var heading=pose.orientation().transform(new Vector3d(1,0,0));
  double yaw=Math.atan2(-heading.z,heading.x);
  if(planted){
   if(leg.plantedSoleAnchor==null||leg.plantedSoleLanding!=leg.landedAt||!Double.isFinite(leg.plantedSoleYaw)){
    leg.plantedSoleAnchor=leg.anchor;leg.plantedSoleLanding=leg.landedAt;
    leg.plantedSoleYaw=yaw;

    if(core.getLevel() instanceof net.minecraft.server.level.ServerLevel level){
     var container=dev.ryanhcode.sable.api.sublevel.SubLevelContainer.getContainer(level);
     if(container!=null&&container.getSubLevel(b.segments.getLast()) instanceof ServerSubLevel part){
      var facing=WalkerFrame.turn(core.toSurface,part.logicalPose().transformNormal(new Vec3(1,0,0)));
      leg.plantedSoleYaw=Math.atan2(-facing.z,facing.x);
     }
    }
   }
   yaw=leg.plantedSoleYaw;
  }else leg.plantedSoleAnchor=null;

  Quaterniond sole=new Quaterniond().rotationY(yaw);
  if(core.flying){
   Vec3 terrain=GroundProbe.adaptiveNormal(core,hull,leg,foot);
   var normal=new Vector3d(terrain.x,terrain.y,terrain.z).add(-core.targetVelocity.x*.018,0,-core.targetVelocity.z*.018).normalize();
   double slope=Math.acos(Math.max(-1,Math.min(1,normal.y)));
   if(slope>Math.toRadians(18))normal.lerp(new Vector3d(0,1,0),1-Math.toRadians(18)/slope).normalize();
   sole=new Quaterniond().rotationTo(0,1,0,normal.x,normal.y,normal.z).mul(sole);
  }
  var local=new Quaterniond(pose.orientation()).conjugate().mul(sole);
  double[] pivot=b.restPivots[last];
  var soleOffset=local.transform(new Vector3d(b.restFoot[0]-pivot[0],b.restFoot[1]-pivot[1],b.restFoot[2]-pivot[2]));
  double[] ankle={target.x-soleOffset.x,target.y-soleOffset.y,target.z-soleOffset.z};
  if(last>0){
   b.chain.solveContact(last-1,pivot,ankle,angles,18,.025,leg.stanceReference());
  }
  var parent=new Quaterniond();
  for(int i=0;i<last;i++){double[] a=b.restAxes[i];parent.mul(new Quaterniond().fromAxisAngleRad(a[0],a[1],a[2],angles[i]));}
  var relative=new Quaterniond(parent).conjugate().mul(local).normalize();
  if(FootContactDrive.standaloneGround(core)&&!b.hasSwivel){

   for(int i=last-1;i>=0;i--){
    if(b.joints.get(i).swivel||OffsetterSettings.fixed(b,i))continue;
    Vec3 axle=b.joints.get(i).axis;
    var axis=new Vector3d(axle.x,axle.y,axle.z);
    if(!axis.isFinite()||axis.lengthSquared()<1e-9)continue;
    axis.normalize();double projection=relative.x*axis.x+relative.y*axis.y+relative.z*axis.z;
    var twist=new Quaterniond(axis.x*projection,axis.y*projection,axis.z*projection,relative.w);
    if(twist.lengthSquared()<1e-10)twist.identity();else twist.normalize();
    var swing=new Quaterniond(relative).mul(new Quaterniond(twist).conjugate()).normalize();
    if(swing.w<0)swing.set(-swing.x,-swing.y,-swing.z,-swing.w);
    double tilt=2*Math.atan2(Math.sqrt(swing.x*swing.x+swing.y*swing.y+swing.z*swing.z),swing.w);
    double max=Math.toRadians(10);
    if(tilt>max)swing=new Quaterniond().slerp(swing,max/tilt);
    relative=swing.mul(twist).normalize();break;
   }
  }
  if(relative.w<0)relative.set(-relative.x,-relative.y,-relative.z,-relative.w);
  double sin=Math.sqrt(relative.x*relative.x+relative.y*relative.y+relative.z*relative.z);
  double[] axis=sin>1e-9?new double[]{relative.x/sin,relative.y/sin,relative.z/sin}:new double[]{1,0,0};
  double angle=2*Math.atan2(sin,relative.w);
  System.arraycopy(axis,0,b.restAxes[last],0,3);
  b.chain.setJointAxis(last,axis);b.chain.lockJoint(last,angle);angles[last]=angle;
  var normal=(FootContactDrive.standaloneGround(core)&&!b.hasSwivel
      ?new Quaterniond(pose.orientation()).mul(parent).mul(relative):sole).transform(new Vector3d(0,1,0));
  leg.soleNormal=new Vec3(normal.x,normal.y,normal.z);
 }
}
