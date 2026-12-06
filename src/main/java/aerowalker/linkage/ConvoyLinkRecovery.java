package aerowalker.linkage;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import net.minecraft.server.level.ServerLevel;
import java.util.*;

public final class ConvoyLinkRecovery {
 private static boolean attachment(ServerLevel level,Convoys.Endpoint e){if(!level.hasChunkAt(e.pos()))return false;var b=level.getBlockState(e.pos()).getBlock();return b instanceof ChainWinchBlock||b instanceof ConvoyCouplerBlock c&&c.physical();}
 private static Convoys.Endpoint refresh(ServerLevel level,Convoys.Endpoint e){var m=Convoys.mounted(level,e.pos());if(m==null||!attachment(level,e))return e;var next=m.endpoint();return next.hull().equals(e.hull())?next:e;}
 @SuppressWarnings("unchecked") public static void repair(ServerLevel level){try{
  Convoys state=Convoys.get(level);var links=ConvoyFuelBalance.links(state);var f=Convoys.class.getDeclaredField("outgoing");f.setAccessible(true);var outgoing=(Map<UUID,UUID>)f.get(state);
  var replaced=new LinkedHashMap<UUID,Convoys.Link>();var nextOutgoing=new HashMap<UUID,UUID>();boolean changed=false;
  for(var l:links.values()) {var a=l.physical()?refresh(level,l.ahead()):l.ahead();var b=l.physical()?refresh(level,l.trailer()):l.trailer();if(a.walker().equals(b.walker())||replaced.containsKey(b.walker())||nextOutgoing.containsKey(a.walker()))return;var n=new Convoys.Link(a,b,l.physical(),l.gap(),l.physical()?WinchLaw.length(l.chainLength(),.5,SolidChain.LENGTH):l.chainLength());replaced.put(b.walker(),n);nextOutgoing.put(a.walker(),b.walker());changed|=!n.equals(l);}
  if(changed){links.clear();links.putAll(replaced);outgoing.clear();outgoing.putAll(nextOutgoing);state.setDirty();}
 }catch(Exception ex){}}
 @SuppressWarnings("unchecked") public static void keepOrphanJoints(ServerLevel level){try{
  var f=AirConvoy.class.getDeclaredField("joints");f.setAccessible(true);var joints=(Map<Object,Object>)f.get(null);var links=ConvoyFuelBalance.links(Convoys.get(level));
  for(var entry:joints.entrySet()){
   Object joint=entry.getValue();if(AirConvoy.field(joint,"level")!=level)continue;
   Object a0=AirConvoy.field(entry.getKey(),"ahead"),b0=AirConvoy.field(entry.getKey(),"trailer");if(!(a0 instanceof Convoys.Endpoint a)||!(b0 instanceof Convoys.Endpoint b))continue;
   var link=links.get(b.walker());if(link==null||!link.physical()||!link.ahead().equals(a)||!link.trailer().equals(b)||!attachment(level,a)||!attachment(level,b))continue;
   if(Convoys.mounted(level,a.pos())!=null&&Convoys.mounted(level,b.pos())!=null)continue;
   Object ha=AirConvoy.field(joint,"a"),hb=AirConvoy.field(joint,"z");if(!(ha instanceof ServerSubLevel sa)||!(hb instanceof ServerSubLevel sb)||sa.isRemoved()||sb.isRemoved())continue;
   if(Sable.HELPER.getContaining(level,a.pos())!=sa||Sable.HELPER.getContaining(level,b.pos())!=sb)continue;
   Object handle=AirConvoy.field(joint,"handle");if(!Boolean.TRUE.equals(AirConvoy.call(handle,"isValid")))continue;
   var ctor=joint.getClass().getDeclaredConstructor(Object.class,Object.class,Object.class,Object.class,long.class);ctor.setAccessible(true);entry.setValue(ctor.newInstance(handle,level,sa,sb,level.getGameTime()));
  }
 }catch(Exception ex){}}
}
