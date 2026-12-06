package aerowalker.linkage;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.*;
import net.minecraft.world.phys.shapes.*;
import java.util.*;

public final class ChainWalkway {
 private record Sample(ConvoyChainPayload payload,long tick){}
 private static final Map<Level,Map<UUID,Sample>> CLIENT=new WeakHashMap<>();
 public static synchronized void receive(Level level,ConvoyChainPayload packet){if(level!=null)CLIENT.computeIfAbsent(level,k->new HashMap<>()).put(packet.trailer(),new Sample(packet,level.getGameTime()));}
 public static synchronized List<VoxelShape> nearby(Level level,AABB area){
  var result=new ArrayList<VoxelShape>();var container=SubLevelContainer.getContainer(level);if(container==null)return result;
  if(level instanceof ServerLevel server){try{
   for(var link:ConvoyFuelBalance.links(Convoys.get(server)).values()){
    if(!link.physical())continue;var a=container.getSubLevel(link.ahead().hull());var b=container.getSubLevel(link.trailer().hull());if(a==null||b==null||a.isRemoved()||b.isRemoved())continue;
    var pa=link.ahead().pos();var pb=link.trailer().pos();if(!server.hasChunkAt(pa)||!server.hasChunkAt(pb))continue;
    var sa=server.getBlockState(pa);var sb=server.getBlockState(pb);if(!(sa.getBlock() instanceof ChainWinchBlock)||!(sb.getBlock() instanceof ConvoyCouplerBlock))continue;
    var ma=Convoys.mounted(server,pa);var mb=Convoys.mounted(server,pb);
    Vec3 la=ma!=null?ma.localAnchor(true):ConvoyCouplerBlock.visualAnchor(pa,sa);Vec3 lb=mb!=null?mb.localAnchor(false):ConvoyCouplerBlock.visualAnchor(pb,sb);
    add(result,area,a.logicalPose().transformPosition(la),b.logicalPose().transformPosition(lb));
   }
  }catch(ReflectiveOperationException ex){return result;}}
  else{var map=CLIENT.get(level);if(map!=null){map.values().removeIf(v->level.getGameTime()-v.tick()>40);for(var s:map.values()){
   var packet=s.payload();if(packet.wireless())continue;var a=container.getSubLevel(packet.ahead());var b=container.getSubLevel(packet.trailer());if(a==null||b==null||a.isRemoved()||b.isRemoved())continue;
   add(result,area,a.logicalPose().transformPosition(packet.rearMount()),b.logicalPose().transformPosition(packet.frontMount()));
  }}}
  return result;
 }
 public static double floor(Level level,AABB footprint,double minY,double maxY){

  double cx=(footprint.minX+footprint.maxX)*.5,cz=(footprint.minZ+footprint.maxZ)*.5;
  var query=new AABB(cx-.16,minY-.3,cz-.16,cx+.16,maxY+.01,cz+.16);
  double highest=Double.NEGATIVE_INFINITY;
  for(var shape:nearby(level,query))for(var b:shape.toAabbs()){
   if(b.maxY>=minY-1e-6&&b.maxY<=maxY+1e-6&&b.maxX>query.minX&&b.minX<query.maxX&&b.maxZ>query.minZ&&b.minZ<query.maxZ)highest=Math.max(highest,b.maxY);
  }
  return highest;
 }
 private static void add(List<VoxelShape> out,AABB area,Vec3 a,Vec3 b){
  double length=a.distanceTo(b);if(!Double.isFinite(length)||length<.05||length>16)return;
  Vec3 embed=b.subtract(a).normalize().scale(.25);a=a.subtract(embed);b=b.add(embed);length=a.distanceTo(b);
  var bounds=new AABB(a,b).inflate(.3);if(!bounds.intersects(area))return;

  int n=Math.max(1,(int)Math.ceil(length*24));for(int i=0;i<=n;i++){var v=a.lerp(b,(double)i/n);var box=new AABB(v.x-.22,v.y-.12,v.z-.22,v.x+.22,v.y+.125,v.z+.22);if(box.intersects(area))out.add(Shapes.create(box));}
 }
}
