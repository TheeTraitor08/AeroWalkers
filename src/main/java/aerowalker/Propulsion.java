package aerowalker;

import aerowalker.engine.content.*;
import aerowalker.engine.walker.*;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import aerowalker.jet.AmphibiousSupport;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.Vec3;
import java.util.*;

public final class Propulsion {
 public record Engine(BlockEntity entity, boolean electric, boolean sealed, boolean wet, boolean hull){}
 private record Cached(long tick,List<Engine> engines){}
 private static final Map<WalkerCoreBlockEntity,Cached> CACHE=new WeakHashMap<>();
 private static final Set<WalkerCoreBlockEntity> NOTIFIED=Collections.newSetFromMap(new WeakHashMap<>());
 public static boolean notice(WalkerCoreBlockEntity c){return NOTIFIED.add(c);}
 private record Excluded(long tick,int mask){}
 private static final Map<WalkerCoreBlockEntity,Excluded> EXCLUDED=new WeakHashMap<>();
 private static boolean allowed(WalkerCoreBlockEntity c,Engine e){if(c.isCalcifer()||JetHeat.blocked(c))return false;var x=EXCLUDED.get(c);return x==null||c.getLevel()==null||x.tick()!=c.getLevel().getGameTime()||(x.mask()&(e.electric()?1:2))==0;}
 private static void exclude(WalkerCoreBlockEntity c,int mask){if(c.getLevel()!=null)EXCLUDED.put(c,new Excluded(c.getLevel().getGameTime(),mask));}
 public static void invalidate(WalkerCoreBlockEntity c){CACHE.remove(c);}
 private Propulsion(){}
 private static boolean submerged(WalkerCoreBlockEntity core,Vec3 point){
  var level=core.getLevel();if(level==null||point==null)return false;
  var pos=BlockPos.containing(point);var fluid=level.getFluidState(pos);
  return fluid.is(FluidTags.WATER)&&point.y<pos.getY()+fluid.getHeight(level,pos);
 }
 public static List<Engine> engines(WalkerCoreBlockEntity core){
  var level=core.getLevel();if(level==null)return List.of();long now=level.getGameTime();
  var cached=CACHE.get(core);if(cached!=null&&cached.tick()==now)return cached.engines();
  var out=new ArrayList<Engine>();var seen=new HashSet<BlockPos>();
  for(var leg:core.walking()){
   var pos=leg.built.footBlockPlot();if(pos==null||!seen.add(pos))continue;
   var be=level.getBlockEntity(pos);if(be==null||be.isRemoved()||!(level.getBlockState(pos).getBlock() instanceof JetFootBlock))continue;
   Vec3 foot=leg.actualFoot==null?null:WalkerFrame.outOfFrame(core.toSurface,core.frameScale,leg.actualFoot).add(0,.1,0);
   out.add(new Engine(be,ElectricDrive.ion(be),AmphibiousSupport.isWaterproof(be),submerged(core,foot),false));
  }

  if(Sable.HELPER.getContaining(level,core.getBlockPos()) instanceof ServerSubLevel hull){
   for(var holder:hull.getPlot().getLoadedChunks())for(var be:holder.getChunk().getBlockEntities().values()){
    if(be.isRemoved()||Sable.HELPER.getContaining(level,be.getBlockPos())!=hull||!(be.getBlockState().getBlock() instanceof JetFootBlock)||!seen.add(be.getBlockPos()))continue;
    var pos=hull.logicalPose().transformPosition(Vec3.atCenterOf(be.getBlockPos()).add(JetOrientation.vector(be.getBlockState()).scale(.4)));
    out.add(new Engine(be,ElectricDrive.ion(be),AmphibiousSupport.isWaterproof(be),submerged(core,pos),true));
   }
  }
  var list=List.copyOf(out);CACHE.put(core,new Cached(now,list));return list;
 }
 public static boolean available(WalkerCoreBlockEntity c,Engine e){return allowed(c,e)&&(!e.wet()||e.sealed()||e.electric())&&(e.electric()?ElectricDrive.stored(c)>0:Fuels.accepts(Fuels.selected(c)));}
 public static boolean lift(Engine e){return !e.hull()||JetOrientation.direction(e.entity().getBlockState())==net.minecraft.core.Direction.DOWN;}
 public static int active(WalkerCoreBlockEntity c){int n=0;for(var e:engines(c))if(lift(e)&&available(c,e))n++;return n;}
 public static boolean canFly(WalkerCoreBlockEntity c){return !c.isCalcifer() && engines(c).stream().anyMatch(Propulsion::lift);}
 public static boolean hasSupply(WalkerCoreBlockEntity c){return active(c)>0;}
 public static double scale(WalkerCoreBlockEntity c){double sum=0;int count=0;var profile=Fuels.profile(Fuels.selected(c));
  for(var e:engines(c))if(lift(e)&&available(c,e)){sum+=(e.electric()?1.5:(profile==null?1:profile.height()))*(e.sealed()?.5:1);count++;}
  return count==0?1:sum/count;
 }
 public static boolean waterSurface(WalkerCoreBlockEntity c){for(var e:engines(c))if(lift(e)&&(e.sealed()||e.electric())&&available(c,e))return true;return false;}
 public static boolean burn(WalkerCoreBlockEntity c,double amount){int electric=0,fluid=0;for(var e:engines(c))if(lift(e)&&available(c,e)){if(e.electric())electric++;else fluid++;}
  int n=electric+fluid;if(n==0)return false;
  if(burnSplit(c,amount,electric,n))return true;

  if(electric>0&&fluid>0){if(burnSplit(c,amount,0,fluid)){exclude(c,1);return true;}if(burnSplit(c,amount,electric,electric)){exclude(c,2);return true;}}
  return false;
 }

 public static boolean burnSplit(WalkerCoreBlockEntity c,double amount,int electric,int total){
  if(total<=0||electric<0||electric>total||!Double.isFinite(amount)||amount<0)return false;
  double fe=amount*electric/total,fluid=amount*(total-electric)/total;
  boolean canFE=electric==0||ElectricDrive.consume(c,fe,true),canFluid=electric==total||WalkerFuel.canBurnFluid(c,fluid);
  if(!canFE||!canFluid)return false;
  if(electric<total&&!WalkerFuel.burnFluid(c,fluid))return false;
  return electric==0||ElectricDrive.consume(c,fe,false);
 }
 public static void sync(WalkerCoreBlockEntity c){var level=c.getLevel();if(level==null||level.isClientSide)return;
  if(active(c)>0&&!c.jetsStopping)NOTIFIED.remove(c);
  var p=Fuels.profile(Fuels.selected(c));int color=FuelColors.code(p==null?Fuels.LAVA.color():p.color());
  for(var e:engines(c)){var pos=e.entity().getBlockPos();var state=level.getBlockState(pos);if(!(state.getBlock() instanceof JetFootBlock))continue;
   boolean lit=available(c,e)&&((lift(e)&&c.flying&&!c.jetsStopping)||DirectionalBoost.firing(c,pos));var next=state.setValue(JetFootBlock.LIT,lit);
   if(next.hasProperty(FuelColors.FLAME))next=next.setValue(FuelColors.FLAME,e.electric()?10:color);
   if(!state.equals(next))level.setBlock(pos,next,2);
  }
 }
}
