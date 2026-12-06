package aerowalker.linkage;
import aerowalker.engine.content.WalkerCoreBlockEntity;
import aerowalker.FlightSupport;
import net.minecraft.server.level.ServerLevel;
import java.util.*;
public final class ConvoyFuelBalance {
 private record Sample(long tick,double scale){}
 private static final Map<WalkerCoreBlockEntity,Sample> CACHE=new WeakHashMap<>();
 @SuppressWarnings("unchecked") static Map<UUID,Convoys.Link> links(Convoys state) throws ReflectiveOperationException {
  var f=Convoys.class.getDeclaredField("links");f.setAccessible(true);return (Map<UUID,Convoys.Link>)f.get(state);
 }
 private record LinkSample(long tick,boolean linked){}
 private static final Map<WalkerCoreBlockEntity,LinkSample> LINK_CACHE=new WeakHashMap<>();
 public static synchronized boolean linked(WalkerCoreBlockEntity c){
  if(!(c.getLevel() instanceof ServerLevel level))return false;
  long tick=level.getGameTime();var old=LINK_CACHE.get(c);if(old!=null&&old.tick()==tick)return old.linked();boolean linked=false;try{for(var l:links(Convoys.get(level)).values()){if(l.physical()&&(l.ahead().walker().equals(c.walkerId())||l.trailer().walker().equals(c.walkerId()))){linked=true;break;}}}catch(ReflectiveOperationException ignored){}LINK_CACHE.put(c,new LinkSample(tick,linked));return linked;
 }
 public static int boostInput(WalkerCoreBlockEntity c){
  if(!(c.getLevel() instanceof ServerLevel level))return c.input;
  try{var map=links(Convoys.get(level));var root=c;var seen=new HashSet<UUID>();while(seen.add(root.walkerId())){var l=map.get(root.walkerId());if(l==null||!l.physical())break;var m=Convoys.mounted(level,l.ahead().pos());if(m==null)break;root=m.core();}
   if(root==c)return c.input;return root.parked||!root.isPowered()?0:(level.getGameTime()-root.lastInputTime<=10?root.input:root.latchedInput);
  }catch(ReflectiveOperationException ignored){return c.input;}
 }
 public static synchronized double scale(WalkerCoreBlockEntity c){
  if(!(c.getLevel() instanceof ServerLevel level))return FlightSupport.localScale(c);
  long tick=level.getGameTime();var cached=CACHE.get(c);if(cached!=null&&cached.tick==tick)return cached.scale;
  double sum=0;int n=0;Set<WalkerCoreBlockEntity> seen=Collections.newSetFromMap(new IdentityHashMap<>());ArrayDeque<WalkerCoreBlockEntity> q=new ArrayDeque<>();q.add(c);
  try{var all=links(Convoys.get(level)).values();Map<WalkerCoreBlockEntity,List<WalkerCoreBlockEntity>> graph=new IdentityHashMap<>();
   for(var l:all){if(!l.physical())continue;var a=Convoys.mounted(level,l.ahead().pos());var b=Convoys.mounted(level,l.trailer().pos());if(a==null||b==null)continue;graph.computeIfAbsent(a.core(),k->new ArrayList<>()).add(b.core());graph.computeIfAbsent(b.core(),k->new ArrayList<>()).add(a.core());}
   while(!q.isEmpty()&&seen.size()<128){var next=q.remove();if(!seen.add(next))continue;if(next.flying||next==c){sum+=FlightSupport.localScale(next);n++;}for(var other:graph.getOrDefault(next,List.of()))if(!seen.contains(other))q.add(other);}
  }catch(ReflectiveOperationException ignored){return FlightSupport.localScale(c);}
  double average=n==0?FlightSupport.localScale(c):sum/n;for(var member:seen)CACHE.put(member,new Sample(tick,average));return average;
 }
}
