package aerowalker.legs;
import aerowalker.engine.content.WalkerCoreBlockEntity;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import net.minecraft.server.level.ServerLevel;

public final class PhysicalLegs {
 private PhysicalLegs(){}
 public static boolean isManaged(net.minecraft.world.level.Level level,dev.ryanhcode.sable.sublevel.SubLevel part){
  if(aerowalker.engine.walker.WalkerTracker.coreOf(part)!=null)return true;
  if(!(level instanceof ServerLevel server))return false;
  var container=SubLevelContainer.getContainer(server);if(container==null)return false;
  for(var sub:container.getAllSubLevels())for(var actor:sub.getPlot().getBlockEntityActors())if(actor instanceof WalkerCoreBlockEntity core){
   if(sub==part||core.legs.stream().anyMatch(l->l.built.segments.contains(part.getUniqueId())))return true;
  }
  return false;
 }
}
