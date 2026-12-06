package aerowalker;
import aerowalker.engine.content.*;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.neoforged.neoforge.capabilities.Capabilities;

public final class CorePorts {
 public static final String KEY="aerowalker_ports";
 public static int mask(WalkerCoreBlockEntity c){return c.isCalcifer()?0:c.getPersistentData().getInt(KEY);}
 public static int type(WalkerCoreBlockEntity c,Direction d){return (mask(c)>>(d.ordinal()*2))&3;}
 public static boolean refresh(WalkerCoreBlockEntity c){var l=c.getLevel();if(c.isCalcifer()||l==null||l.isClientSide)return false;int next=0;var front=c.getBlockState().getValue(WalkerCoreBlock.FACING);
  for(var d:Direction.values()){if(d==front)continue;var pos=c.getBlockPos().relative(d);if(!l.hasChunkAt(pos))continue;var state=l.getBlockState(pos);if(state.isAir())continue;String path=BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath();
   int type=l.getCapability(Capabilities.FluidHandler.BLOCK,pos,d.getOpposite())!=null||path.contains("fluid_pipe")?1:l.getCapability(Capabilities.EnergyStorage.BLOCK,pos,d.getOpposite())!=null||path.contains("energy_cable")||path.contains("energy_connector")||path.equals("fe_connector")?2:0;
   next|=type<<(d.ordinal()*2);
  }
  if(next==mask(c))return false;c.getPersistentData().putInt(KEY,next);return true;
 }
}
