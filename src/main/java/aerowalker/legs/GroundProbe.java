package aerowalker.legs;
import aerowalker.engine.content.WalkerCoreBlockEntity;
import aerowalker.engine.walker.*;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.mixinterface.clip_overwrite.ClipContextExtension;
import dev.ryanhcode.sable.sublevel.*;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.*;
import net.minecraft.world.phys.shapes.CollisionContext;
import java.util.*;

public final class GroundProbe {
 private GroundProbe(){}
 private static ClipContext walkingClip(WalkerCoreBlockEntity c,Vec3 a,Vec3 b){return walkingClip(c,a,b,null);}
 private static ClipContext walkingClip(WalkerCoreBlockEntity c,Vec3 a,Vec3 b,LegRuntime escape){
  if(!FootContactDrive.standaloneGround(c)||!aerowalker.engine.WalkersConfig.ignoreNaturalLeaves())return new ClipContext(a,b,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,CollisionContext.empty());
  return new ClipContext(a,b,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,CollisionContext.empty()){
   @Override public net.minecraft.world.phys.shapes.VoxelShape getBlockShape(net.minecraft.world.level.block.state.BlockState state,net.minecraft.world.level.BlockGetter getter,net.minecraft.core.BlockPos pos){
    if(getter instanceof net.minecraft.world.level.Level level && (GroundLimbSafety.naturalLeaves(level,pos,state) || escape!=null && GroundLimbSafety.canEscapeLog(c,escape,pos)))return net.minecraft.world.phys.shapes.Shapes.empty();
    return super.getBlockShape(state,getter,pos);
   }
  };
 }

 private record Geometry(long tick,boolean ground,List<Vec3> sole,List<Vec3> collision) {}
 private static final Map<BuiltLeg,Geometry> GEOMETRY=new WeakHashMap<>();
 private static Geometry geometry(WalkerCoreBlockEntity c,LegRuntime l){
  var b=l.built;var level=c.getLevel();long tick=level==null?Long.MIN_VALUE:level.getGameTime();
  boolean ground=FootContactDrive.standaloneGround(c);
  var cached=GEOMETRY.get(b);if(cached!=null&&cached.tick()==tick&&cached.ground()==ground)return cached;
  List<Vec3> sole=new ArrayList<>(),tops=new ArrayList<>();
  if(level!=null&&b.footPlot!=null){
   List<net.minecraft.core.BlockPos> cells=new ArrayList<>();
   if(b.dynamicFoot()){
    for(Vec3 offset:b.soleSamples)cells.add(net.minecraft.core.BlockPos.containing(b.footPlot.add(offset).add(0,.5,0)));
    if(b.functionalFootPlot!=null&&!cells.contains(b.footBlockPlot()))cells.add(b.footBlockPlot());
    for(var p:b.functionalFootCells)if(!cells.contains(p))cells.add(p);
   }else cells.add(b.footBlockPlot());
   List<net.minecraft.core.BlockPos> corners=new ArrayList<>();
   if(!cells.isEmpty())for(int sx:new int[]{-1,1})for(int sz:new int[]{-1,1}){
    var corner=cells.stream().max(Comparator.comparingDouble((net.minecraft.core.BlockPos p)->(double)sx*p.getX()+sz*p.getZ())).orElseThrow();
    if(!corners.contains(corner))corners.add(corner);
   }
   for(var p:cells){
    if(!level.isLoaded(p))continue;var shape=level.getBlockState(p).getCollisionShape(level,p);if(shape.isEmpty())continue;
    var box=shape.bounds();double x=p.getX()-b.footPlot.x,y=p.getY()-b.footPlot.y,z=p.getZ()-b.footPlot.z;
    sole.add(new Vec3(x+(box.minX+box.maxX)*.5,y+box.minY,z+(box.minZ+box.maxZ)*.5));
    if(corners.contains(p)||cells.size()<=4){
     double dx=Math.min(.015,(box.maxX-box.minX)*.2),dz=Math.min(.015,(box.maxZ-box.minZ)*.2);
     for(double px:new double[]{box.minX+dx,box.maxX-dx})for(double pz:new double[]{box.minZ+dz,box.maxZ-dz}){
      sole.add(new Vec3(x+px,y+box.minY,z+pz));tops.add(new Vec3(x+px,y+box.maxY-.008,z+pz));
     }
    }
   }
  }
  List<Vec3> collision=new ArrayList<>(sole);collision.addAll(tops);
  if(ground&&level instanceof net.minecraft.server.level.ServerLevel server&&!b.segments.isEmpty()){
   var container=dev.ryanhcode.sable.api.sublevel.SubLevelContainer.getContainer(server);
   if(container!=null&&container.getSubLevel(b.segments.getLast()) instanceof ServerSubLevel part){
    var box=part.getPlot().getBoundingBox();
    long sx=(long)box.maxX()-box.minX()+1,sy=(long)box.maxY()-box.minY()+1,sz=(long)box.maxZ()-box.minZ()+1;
    if(sx>0&&sy>0&&sz>0&&sx<=8192&&sy<=8192&&sz<=8192&&sx*sy*sz<=8192){
     for(int x=box.minX();x<=box.maxX();x++)for(int y=box.minY();y<=box.maxY();y++)for(int z=box.minZ();z<=box.maxZ();z++){
      var p=new net.minecraft.core.BlockPos(x,y,z);if(!level.isLoaded(p)||Sable.HELPER.getContaining(level,p)!=part)continue;
      for(var shape:level.getBlockState(p).getCollisionShape(level,p).toAabbs()){
       double dx=Math.min(.012,(shape.maxX-shape.minX)*.2),dy=Math.min(.012,(shape.maxY-shape.minY)*.2),dz=Math.min(.012,(shape.maxZ-shape.minZ)*.2);
       for(double px:new double[]{shape.minX+dx,shape.maxX-dx})for(double py:new double[]{shape.minY+dy,shape.maxY-dy})for(double pz:new double[]{shape.minZ+dz,shape.maxZ-dz})
        collision.add(new Vec3(x+px-b.footPlot.x,y+py-b.footPlot.y,z+pz-b.footPlot.z));
      }
     }
    }
   }
  }
  Geometry g=new Geometry(tick,ground,List.copyOf(sole),List.copyOf(collision));GEOMETRY.put(b,g);return g;
 }
 public static List<Vec3> soleOffsets(WalkerCoreBlockEntity c,LegRuntime l){return geometry(c,l).sole();}
 public static List<Vec3> supportOffsets(WalkerCoreBlockEntity c,LegRuntime l){return geometry(c,l).sole();}
 public static List<Vec3> collisionOffsets(WalkerCoreBlockEntity c,LegRuntime l){return geometry(c,l).collision();}
 public static TerrainProbe.Ground contact(WalkerCoreBlockEntity c,ServerSubLevel hull,LegRuntime l,Vec3 centre,double up,double down){return contact(c,hull,l,centre,up,down,false);}
 public static TerrainProbe.Ground plannedContact(WalkerCoreBlockEntity c,ServerSubLevel hull,LegRuntime l,Vec3 centre,double up,double down){return contact(c,hull,l,centre,up,down,true);}
 private static TerrainProbe.Ground contact(WalkerCoreBlockEntity c,ServerSubLevel hull,LegRuntime l,Vec3 centre,double up,double down,boolean planned){
  if(!(c.getLevel() instanceof net.minecraft.server.level.ServerLevel server)||l.built.segments.isEmpty())return down(c,hull,centre,up,down);
  var container=dev.ryanhcode.sable.api.sublevel.SubLevelContainer.getContainer(server);
  if(container==null||!(container.getSubLevel(l.built.segments.get(l.built.segments.size()-1)) instanceof ServerSubLevel foot))return down(c,hull,centre,up,down);
  TerrainProbe.Ground best=null;double highest=-Double.MAX_VALUE;
  var samples=supportOffsets(c,l);
  var own=ownIds(c,hull);
  var facing=WalkerFrame.turn(c.toSurface,foot.logicalPose().transformNormal(new Vec3(1,0,0)));
  double yaw=Math.atan2(-facing.z,facing.x);
  Vec3 normal=l.soleNormal;
  var target=new org.joml.Quaterniond().rotationTo(0,1,0,normal.x,normal.y,normal.z).mul(new org.joml.Quaterniond().rotationY(yaw));
  for(int i=0;i<samples.size();i++){
   Vec3 offset=samples.get(i);
   Vec3 delta=WalkerFrame.intoFrame(c.toSurface,c.frameScale,foot.logicalPose().transformPosition(l.built.footPlot.add(offset))).subtract(WalkerFrame.intoFrame(c.toSurface,c.frameScale,foot.logicalPose().transformPosition(l.built.footPlot)));
   if((planned&&l.built.dynamicFoot()&&!l.built.staticFoot)||((planned||!GroundLimbSafety.shoreEligible(c))&&BuiltLegDriver.hasPoseOverride(l))){
    var d=target.transform(new org.joml.Vector3d(offset.x,offset.y,offset.z));delta=new Vec3(d.x,d.y,d.z);
   }
   Vec3 sample=centre.add(delta);var hit=down(c,hull,sample,up,down,own);if(hit==null)continue;
   double y=hit.point().y-delta.y;if(y>highest){highest=y;best=new TerrainProbe.Ground(new Vec3(centre.x,y,centre.z),hit.normal(),hit.state(),hit.friction());}
  }return best;
 }
 public static Vec3 adaptiveNormal(WalkerCoreBlockEntity c,ServerSubLevel hull,LegRuntime l,Vec3 centre){
  if(!(c.getLevel() instanceof net.minecraft.server.level.ServerLevel server)||l.built.segments.isEmpty())return new Vec3(0,1,0);
  var container=dev.ryanhcode.sable.api.sublevel.SubLevelContainer.getContainer(server);
  if(container==null||!(container.getSubLevel(l.built.segments.getLast()) instanceof ServerSubLevel foot))return new Vec3(0,1,0);
  var own=ownIds(c,hull);var hits=new ArrayList<double[]>();
  var facing=WalkerFrame.turn(c.toSurface,foot.logicalPose().transformNormal(new Vec3(1,0,0)));
  double yaw=Math.atan2(-facing.z,facing.x),cs=Math.cos(yaw),sn=Math.sin(yaw);
  for(Vec3 offset:soleOffsets(c,l)){
   Vec3 sample=centre.add(cs*offset.x+sn*offset.z,offset.y,-sn*offset.x+cs*offset.z);
   double depth=Math.min(6,1.1+Math.hypot(offset.x,offset.z)*.40);
   var hit=down(c,hull,sample,depth,depth,own);if(hit!=null)hits.add(new double[]{hit.point().x,hit.point().y,hit.point().z});
  }
  double[] normal=FootAlignment.terrainNormal(hits.toArray(double[][]::new));return new Vec3(normal[0],normal[1],normal[2]);
 }
 public static boolean insideTerrain(WalkerCoreBlockEntity c,ServerSubLevel hull,Vec3 point,Set<UUID> own){return insideTerrain(c,hull,point,own,null);}
 public static boolean insideTerrain(WalkerCoreBlockEntity c,ServerSubLevel hull,Vec3 point,Set<UUID> own,LegRuntime escape){
  var level=hull.getLevel();Vec3 world=WalkerFrame.outOfFrame(c.toSurface,c.frameScale,point);
  if(!Double.isFinite(world.x+world.y+world.z))return true;
  var p=net.minecraft.core.BlockPos.containing(world);
  if(!level.hasChunkAt(p))return true;
  var sub=Sable.HELPER.getContaining(level,p);if(sub!=null&&own.contains(sub.getUniqueId()))return false;
  if(FootContactDrive.standaloneGround(c)&&(GroundLimbSafety.naturalLeaves(level,p,level.getBlockState(p))||escape!=null&&GroundLimbSafety.canEscapeLog(c,escape,p)))return false;
  var shape=level.getBlockState(p).getCollisionShape(level,p);
  for(var box:shape.toAabbs())if(box.move(p.getX(),p.getY(),p.getZ()).contains(world))return true;
  return false;
 }
 public static boolean crossesSolid(WalkerCoreBlockEntity c,ServerSubLevel hull,Vec3 a,Vec3 b,Set<UUID> own){return crossesSolid(c,hull,a,b,own,null);}
 public static boolean crossesSolid(WalkerCoreBlockEntity c,ServerSubLevel hull,Vec3 a,Vec3 b,Set<UUID> own,LegRuntime escape){
  if(a.distanceToSqr(b)<1e-10)return false;
  var level=hull.getLevel();
  var clip=walkingClip(c,WalkerFrame.outOfFrame(c.toSurface,c.frameScale,a),WalkerFrame.outOfFrame(c.toSurface,c.frameScale,b),escape);
  if(clip instanceof ClipContextExtension ext){ext.sable$setIgnoredSubLevel(hull);ext.sable$setSubLevelIgnoring(s->own.contains(s.getUniqueId()));}
  var hit=level.clip(clip);if(hit.getType()!=HitResult.Type.BLOCK)return false;
  if(hit.isInside()&&b.y>a.y+.002){

   var reverse=walkingClip(c,WalkerFrame.outOfFrame(c.toSurface,c.frameScale,b),WalkerFrame.outOfFrame(c.toSurface,c.frameScale,a),escape);
   if(reverse instanceof ClipContextExtension ext){ext.sable$setIgnoredSubLevel(hull);ext.sable$setSubLevelIgnoring(s->own.contains(s.getUniqueId()));}
   var back=level.clip(reverse);
   if(back.getType()!=HitResult.Type.BLOCK||!back.isInside()&&back.getBlockPos().equals(hit.getBlockPos()))return false;
  }
  var sub=Sable.HELPER.getContaining(level,hit.getBlockPos());if(sub!=null&&own.contains(sub.getUniqueId()))return false;
  var state=level.getBlockState(hit.getBlockPos());return !state.isAir()&&!state.getCollisionShape(level,hit.getBlockPos()).isEmpty();
 }
 public static Set<UUID> ownIds(WalkerCoreBlockEntity c,ServerSubLevel hull){
  Set<UUID> own=new HashSet<>();own.add(hull.getUniqueId());own.addAll(c.carried.keySet());for(var l:c.legs)own.addAll(l.built.segments);return own;
 }
 public static TerrainProbe.Ground down(WalkerCoreBlockEntity c,ServerSubLevel hull,Vec3 point,double up,double down){return down(c,hull,point,up,down,ownIds(c,hull));}
 public static TerrainProbe.Ground down(WalkerCoreBlockEntity c,ServerSubLevel hull,Vec3 point,double up,double down,Set<UUID> own){
  var level=hull.getLevel();var from=point.add(0,up,0);var to=point.add(0,-down,0);
  var clip=walkingClip(c,WalkerFrame.outOfFrame(c.toSurface,c.frameScale,from),WalkerFrame.outOfFrame(c.toSurface,c.frameScale,to));
  if(clip instanceof ClipContextExtension ext){ext.sable$setIgnoredSubLevel(hull);ext.sable$setSubLevelIgnoring(s->own.contains(s.getUniqueId()));}
  var hit=level.clip(clip);if(hit.getType()!=HitResult.Type.BLOCK)return null;
  var sub=Sable.HELPER.getContaining(level,hit.getBlockPos());if(sub!=null&&own.contains(sub.getUniqueId()))return null;
  Vec3 p=hit.getLocation(),n=Vec3.atLowerCornerOf(hit.getDirection().getNormal());
  if(sub!=null){p=sub.logicalPose().transformPosition(p);n=sub.logicalPose().transformNormal(n);}
  p=WalkerFrame.intoFrame(c.toSurface,c.frameScale,p);n=WalkerFrame.turn(c.toSurface,n);
  if(p.y>=from.y-.001||p.y<to.y-.05)return null;
  var state=level.getBlockState(hit.getBlockPos());if(state.isAir()||state.getCollisionShape(level,hit.getBlockPos()).isEmpty()||n.y<.55)return null;var g=new TerrainProbe.Ground(p,n,state,TerrainProbe.frictionOf(state));
  return TerrainProbe.standable(g)?g:null;
 }
}
