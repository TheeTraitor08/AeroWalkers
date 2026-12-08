package aerowalker.engine.walker;

import aerowalker.engine.content.WalkerCoreBlockEntity;
import aerowalker.engine.core.PlatformLoad;
import aerowalker.legs.GroundProbe;
import dev.ryanhcode.sable.api.physics.mass.MassData;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import net.minecraft.world.phys.Vec3;
import net.minecraft.server.level.ServerLevel;
import org.joml.Quaterniond;
import org.joml.Vector3d;
import java.util.List;
import java.util.ArrayList;
import java.util.Set;
import java.util.UUID;

 

public final class PlatformSupport {
 private PlatformSupport() {}
 public static List<double[]> footprint(WalkerCoreBlockEntity c,ServerSubLevel hull,LegRuntime leg,Set<UUID> own){
  var out=new ArrayList<double[]>();
  if(leg.damaged||leg.heldElsewhere()||leg.jumpReleased||leg.anchor==null||leg.built.segments.isEmpty()||leg.built.footPlot==null||!(c.getLevel() instanceof ServerLevel level))return out;
  var container=SubLevelContainer.getContainer(level);
  if(container==null||!(container.getSubLevel(leg.built.segments.getLast()) instanceof ServerSubLevel foot)||foot.isRemoved())return out;
  var facing=WalkerFrame.turn(c.toSurface,foot.logicalPose().transformNormal(new Vec3(1,0,0)));
  double yaw=Math.atan2(-facing.z,facing.x);
  var normal=leg.soleNormal;
  var target=new Quaterniond().rotationTo(0,1,0,normal.x,normal.y,normal.z).mul(new Quaterniond().rotationY(yaw));
  Vec3 centre=WalkerFrame.intoFrame(c.toSurface,c.frameScale,foot.logicalPose().transformPosition(leg.built.footPlot));
  for(Vec3 offset:GroundProbe.supportOffsets(c,leg)){
   Vec3 delta=WalkerFrame.intoFrame(c.toSurface,c.frameScale,foot.logicalPose().transformPosition(leg.built.footPlot.add(offset))).subtract(centre);
   if((leg.built.dynamicFoot()&&!leg.built.staticFoot)||BuiltLegDriver.hasPoseOverride(leg)){
    var v=target.transform(new Vector3d(offset.x,offset.y,offset.z));delta=new Vec3(v.x,v.y,v.z);
   }
   Vec3 sample=leg.anchor.add(delta);
   var hit=GroundProbe.down(c,hull,sample,.22,.22,own);
   if(hit!=null&&Math.abs(hit.point().y-sample.y)<.22)out.add(new double[]{hit.point().x,hit.point().z});
  }
   
   
  if(out.isEmpty()&&GroundProbe.plannedContact(c,hull,leg,leg.anchor,.5,.45)!=null)out.add(new double[]{leg.anchor.x,leg.anchor.z});
  return out;
 }
  
 public record TippedContact(List<double[]> points,int feet,double gap,double loadUnits) {}
 public static TippedContact tippedContact(WalkerCoreBlockEntity c,ServerSubLevel hull){
  if(!FootContactDrive.standaloneGround(c))return null;
  var up=hull.logicalPose().orientation().transform(new Vector3d(0,1,0));
  var budget=aerowalker.legs.GyroAuthority.budget(hull,c.totalMass);
  var localAxis=hull.logicalPose().orientation().transformInverse(up.cross(c.surfaceUp,new Vector3d()));
  double norm=Math.hypot(localAxis.x,localAxis.z);
  double authority=norm>1e-8?(Math.abs(localAxis.x)*budget.authorityX()+Math.abs(localAxis.z)*budget.authorityZ())/(Math.abs(localAxis.x)+Math.abs(localAxis.z)):budget.authority();
  if(!aerowalker.legs.WalkerBalance.contactOnly(up.dot(c.surfaceUp),authority))return null;
  return actualContact(c,hull);
 }
 private static double installedUnits(WalkerCoreBlockEntity c){
  return c.walking().stream().filter(l->!l.damaged&&!l.heldElsewhere()).mapToDouble(l->l.loadUnits).sum();
 }
 public static boolean overloaded(WalkerCoreBlockEntity c){
  return PlatformLoad.overloaded(c.totalMass,installedUnits(c));
 }
 public static boolean travelBlocked(WalkerCoreBlockEntity c,ServerSubLevel hull){
  if(!FootContactDrive.standaloneGround(c))return false;
  var mass=hull.getMassTracker();
  double assembly=mass!=null&&!mass.isInvalid()?Math.max(mass.getMass(),c.totalMass):c.totalMass;
  return PlatformLoad.travelBlocked(assembly,installedUnits(c),c.hullClearance);
 }
 public static TippedContact actualContact(WalkerCoreBlockEntity c,ServerSubLevel hull){
  var points=new ArrayList<double[]>();int feet=0;double loadUnits=0;double gap=Double.POSITIVE_INFINITY;
  if(!(c.getLevel() instanceof ServerLevel level))return new TippedContact(points,0,gap,0);
  var container=SubLevelContainer.getContainer(level);
  if(container==null)return new TippedContact(points,0,gap,0);
  var own=GroundProbe.ownIds(c,hull);
  for(var leg:c.walking()){
   if(leg.damaged||leg.heldElsewhere()||leg.jumpReleased||leg.state==LegRuntime.State.SWING||leg.built.segments.isEmpty()||leg.built.footPlot==null)continue;
   if(!(container.getSubLevel(leg.built.segments.getLast()) instanceof ServerSubLevel foot)||foot.isRemoved())continue;
   boolean touching=false;
    
   for(Vec3 offset:GroundProbe.supportOffsets(c,leg)){
    Vec3 sample=WalkerFrame.intoFrame(c.toSurface,c.frameScale,foot.logicalPose().transformPosition(leg.built.footPlot.add(offset)));
    var hit=GroundProbe.down(c,hull,sample,.32,.08,own);
    if(hit==null)continue;
    double clearance=sample.y-hit.point().y;
    if(clearance>.08||clearance<-.20)continue;
    touching=true;gap=Math.min(gap,clearance);
    points.add(new double[]{hit.point().x,hit.point().z});
   }
   if(touching){feet++;loadUnits+=leg.loadUnits;}
  }
  return new TippedContact(List.copyOf(points),feet,gap,loadUnits);
 }
 public static double limitLift(WalkerCoreBlockEntity c,MassData mass,double gravity,double dt,double requested){
  return limitLift(c,mass,gravity,dt,requested,c.groundLoadUnits);
 }
 public static double limitLift(WalkerCoreBlockEntity c,MassData mass,double gravity,double dt,double requested,double feet){
  if(!Double.isFinite(requested))return 0;
  return Math.max(0,Math.min(requested,PlatformLoad.liftLimit(mass.getMass(),Math.max(mass.getMass(),c.totalMass),gravity,dt,feet)));
 }
  
 public static Vector3d moment(WalkerCoreBlockEntity c,ServerSubLevel hull,MassData mass,double surfaceLift){
  return moment(c,hull,mass,surfaceLift,c.groundFootprint,c.stanceCount>0?c.groundFootCount:0);
 }
 public static Vector3d moment(WalkerCoreBlockEntity c,ServerSubLevel hull,MassData mass,double surfaceLift,List<double[]> footprint,int feet){
  if(feet<=0||footprint.isEmpty()||surfaceLift<=0||!Double.isFinite(surfaceLift))return new Vector3d();
  var center=mass.getCenterOfMass();
  if(center==null)return new Vector3d();
  double scale=WalkerFrame.scaleOf(hull.logicalPose());
  Vec3 com=WalkerFrame.intoFrame(c.toSurface,scale,hull.logicalPose().transformPosition(new Vec3(center.x(),center.y(),center.z()))).add(c.assemblyComOffset);
  var point=PlatformLoad.nearest(footprint,com.x,com.z);
  if(point==null)return new Vector3d();
  double[] t=PlatformLoad.moment(point[0]-com.x,point[1]-com.z,surfaceLift*scale*scale);
  var world=c.toSurface.transformInverse(new Vector3d(t[0],t[1],t[2]));
  var local=hull.logicalPose().orientation().transformInverse(world);
  return local.isFinite()?local:new Vector3d();
 }
}
