package aerowalker.linkage;
import aerowalker.engine.content.WalkerCoreBlockEntity;
import dev.ryanhcode.sable.api.SubLevelHelper;
import dev.ryanhcode.sable.api.sublevel.ServerSubLevelContainer;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.SubLevel;
import net.minecraft.server.level.ServerLevel;
import java.util.*;

public final class ConvoyLoading {
 private ConvoyLoading(){}
 public static Iterable<SubLevel> dependencies(WalkerCoreBlockEntity core,Iterable<SubLevel> original){
  var out=new LinkedHashSet<SubLevel>();if(original!=null)for(var s:original)out.add(s);
  if(!(core.getLevel() instanceof ServerLevel level))return out;
  var container=SubLevelContainer.getContainer(level);if(container==null)return out;
  try{for(var link:ConvoyFuelBalance.links(Convoys.get(level)).values())if(link.physical()){
   UUID peer=null;if(link.ahead().walker().equals(core.walkerId()))peer=link.trailer().hull();else if(link.trailer().walker().equals(core.walkerId()))peer=link.ahead().hull();
   if(peer!=null&&container.getSubLevel(peer) instanceof ServerSubLevel s&&!s.isRemoved())out.add(s);
  }}catch(ReflectiveOperationException ex){}
  return out;
 }
 public static Collection<ServerSubLevel> loaded(ServerSubLevelContainer container){
  var out=new HashSet<ServerSubLevel>(container.collectForceLoadedSubLevels());var level=container.getLevel();
  try{
   var graph=new HashMap<ServerSubLevel,Set<ServerSubLevel>>();
   for(var l:ConvoyFuelBalance.links(Convoys.get(level)).values())if(l.physical()&&container.getSubLevel(l.ahead().hull()) instanceof ServerSubLevel a&&container.getSubLevel(l.trailer().hull()) instanceof ServerSubLevel b&&!a.isRemoved()&&!b.isRemoved()){
    graph.computeIfAbsent(a,k->new HashSet<>()).add(b);graph.computeIfAbsent(b,k->new HashSet<>()).add(a);
   }
   var queue=new ArrayDeque<ServerSubLevel>();var seen=new HashSet<ServerSubLevel>();
   for(var s:graph.keySet()){
    var p=s.logicalPose().position();boolean near=level.players().stream().anyMatch(player->player.distanceToSqr(p.x(),p.y(),p.z())<=128*128);
    if(near||out.contains(s))queue.add(s);
   }
   while(!queue.isEmpty()){var s=queue.remove();if(!seen.add(s))continue;out.add(s);var dependencies=SubLevelHelper.getLoadingDependencyChain(s);out.addAll(dependencies);for(var d:dependencies){seen.add(d);queue.addAll(graph.getOrDefault(d,Set.of()));}queue.addAll(graph.getOrDefault(s,Set.of()));}
  }catch(ReflectiveOperationException ex){}
  return out;
 }
}
