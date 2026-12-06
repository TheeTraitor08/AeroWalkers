package aerowalker.engine.walker;
import aerowalker.Fuels;
import aerowalker.ElectricDrive;
import aerowalker.engine.content.WalkerCoreBlock;
import aerowalker.engine.content.WalkerCoreBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;

public final class WalkerFuel {
 public static final double HOVER_BURN=5, SPEED_BURN=2;
 public static final int JUMP_BURN=100;
 private WalkerFuel(){}
 private static Direction back(WalkerCoreBlockEntity c){return c.getBlockState().getValue(WalkerCoreBlock.FACING).getOpposite();}
 public static BlockPos tankPos(WalkerCoreBlockEntity c){return c.getBlockPos().relative(back(c));}
 public static IFluidHandler tank(WalkerCoreBlockEntity c){return null; }
 public static int lava(WalkerCoreBlockEntity c){long internal=Fuels.accepts(c.lavaTank.getFluid())?c.lavaTank.getFluidAmount():0;return (int)Math.min(Integer.MAX_VALUE,internal);}
 public static boolean hasLava(WalkerCoreBlockEntity c){return aerowalker.Propulsion.hasSupply(c);}
 public static boolean burn(WalkerCoreBlockEntity c,double amount){return aerowalker.Propulsion.burn(c,amount);}
 public static boolean canBurnFluid(WalkerCoreBlockEntity c,double amount){
  var selected=Fuels.selected(c);var profile=Fuels.profile(selected);if(profile==null)return false;
  int due=(int)(c.fuelOwed+Math.max(0,amount)*profile.consumption());if(due<=0)return true;
  var handler=tank(c);int internal=c.lavaTank.drain(selected.copyWithAmount(due),FluidAction.SIMULATE).getAmount();
  int external=handler==null||due<=internal?0:handler.drain(selected.copyWithAmount(due-internal),FluidAction.SIMULATE).getAmount();return internal+external>=due;
 }
 public static boolean burnFluid(WalkerCoreBlockEntity c,double amount){
  var selected=Fuels.selected(c); var profile=Fuels.profile(selected); if(profile==null)return false;
  if(!canBurnFluid(c,amount))return false;
  c.fuelOwed+=Math.max(0,amount)*profile.consumption();int due=(int)c.fuelOwed;if(due<=0)return true;
  var handler=tank(c);int internal=c.lavaTank.drain(selected.copyWithAmount(due),FluidAction.SIMULATE).getAmount();
  int external=handler==null||due<=internal?0:handler.drain(selected.copyWithAmount(due-internal),FluidAction.SIMULATE).getAmount();
  if(internal+external<due)return false;
  int used=c.lavaTank.drain(selected.copyWithAmount(due),FluidAction.EXECUTE).getAmount();
  if(used<due&&handler!=null)used+=handler.drain(selected.copyWithAmount(due-used),FluidAction.EXECUTE).getAmount();
  c.fuelOwed=Math.max(0,c.fuelOwed-used);c.lavaBurnt+=used;return used>=due;
 }
 static boolean burnFlying(WalkerCoreBlockEntity c,double speed,double thrust){return burn(c,(5*thrust+2*speed)*.05);}
}
