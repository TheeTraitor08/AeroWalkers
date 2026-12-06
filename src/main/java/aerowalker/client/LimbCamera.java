package aerowalker.client;
import aerowalker.engine.content.WalkerCoreBlockEntity;
import aerowalker.engine.client.PilotInput;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.mixinterface.clip_overwrite.ClipContextExtension;
import net.minecraft.client.Minecraft;
import net.minecraft.world.level.ClipContext;
import java.util.*;

public final class LimbCamera {
 public static ClipContext configure(ClipContext ctx){
  if(!aerowalker.engine.WalkersClientConfig.ignoreOwnLimbs())return ctx;var mc=Minecraft.getInstance();if(mc.player==null||mc.level==null||mc.options.getCameraType().isFirstPerson())return ctx;
  WalkerCoreBlockEntity core=null;var active=PilotInput.activeCore();if(active!=null&&mc.level.getBlockEntity(active) instanceof WalkerCoreBlockEntity c)core=c;
  if(core==null){var hull=Sable.HELPER.getTrackingOrVehicleSubLevel(mc.player);if(hull!=null)for(var actor:hull.getPlot().getBlockEntityActors())if(actor instanceof WalkerCoreBlockEntity c){core=c;break;}}
  if(core==null)return ctx;
  Set<UUID> ids=new HashSet<>();for(var leg:core.legs)ids.addAll(leg.built.segments);if(ids.isEmpty())return ctx;
  var ext=(ClipContextExtension)(Object)ctx;var existing=ext.sable$getSubLevelIgnoring();ext.sable$setSubLevelIgnoring(s->ids.contains(s.getUniqueId())||(existing!=null&&existing.test(s)));return ctx;
 }
}
