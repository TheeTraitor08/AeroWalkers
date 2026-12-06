package aerowalker;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import aerowalker.engine.content.WalkerCoreBlockEntity;
import aerowalker.engine.walker.WalkerFuel;

public final class Fuels {
 public record Profile(double height,double consumption,int color){}
 public static final Profile LAVA=new Profile(1,1,0xff9b28);
 public static final Profile URANIUM=new Profile(1.6,1.2,0x57ff35);
 public static boolean uranium(FluidStack stack){if(stack.isEmpty())return false;var id=BuiltInRegistries.FLUID.getKey(stack.getFluid());if(id==null||!id.getNamespace().equals("createnuclear"))return false;String path=id.getPath();var bucket=BuiltInRegistries.ITEM.getKey(stack.getFluid().getBucket());if(bucket!=null&&bucket.getNamespace().equals("createnuclear")&&(bucket.getPath().equals("uranium_bucket")||bucket.getPath().equals("liquid_uranium_bucket")))return true;return path.equals("uranium")||path.equals("liquid_uranium")||path.equals("flowing_uranium")||path.equals("flowing_liquid_uranium")||path.equals("uranium_fluid")||path.equals("flowing_uranium_fluid");}
 public static Profile profile(FluidStack stack){
  if(stack.isEmpty())return null;
  if(stack.is(Fluids.LAVA))return LAVA;
  if(uranium(stack))return URANIUM;
  var id=BuiltInRegistries.FLUID.getKey(stack.getFluid());
  return switch(id.getPath().replaceFirst("^flowing_", "")){
   case "diesel", "diesel_fuel", "diesel_oil", "fuel" -> new Profile(1.5,.75,0xffbb53);
   case "biodiesel" -> new Profile(1.25,.85,0xffd36b);
   case "gasoline", "petrol", "naphtha" -> new Profile(1.75,1.25,0x69b8ff);
   case "ethanol", "bioethanol", "methanol", "alcohol" -> new Profile(1.1,1.1,0x8ab9ff);
   case "plant_oil", "plantoil", "seed_oil", "creosote", "vegetable_oil" -> new Profile(.75,1.4,0xffd75b);
   case "kerosene", "kerosene_fuel", "jet_fuel", "aviation_fuel" -> new Profile(1.75,.8,0x98c9ff);
   case "crude_oil", "crudeoil", "oil", "heavy_oil" -> new Profile(.8,1.5,0xe78c40);
   case "liquid_hydrogen", "hydrogen" -> new Profile(1.9,.7,0xc1ddff);
   case "liquid_methane", "methane", "natural_gas", "lpg", "propane" -> new Profile(1.6,.9,0x6197ff);
   default -> null;
  };
 }
 public static boolean accepts(FluidStack stack){return profile(stack)!=null;}
 public static FluidStack externalFuel(IFluidHandler h){
  if(h!=null)for(int i=0;i<h.getTanks();i++){var s=h.getFluidInTank(i);if(accepts(s)){var available=h.drain(s.copyWithAmount(Integer.MAX_VALUE),IFluidHandler.FluidAction.SIMULATE);if(!available.isEmpty())return available;}}
  return FluidStack.EMPTY;
 }
 public static FluidStack selected(WalkerCoreBlockEntity c){var s=c.lavaTank.getFluid();return accepts(s)?s:FluidStack.EMPTY;}
 public static Profile current(WalkerCoreBlockEntity c){if(ElectricDrive.mode(c)==1)return new Profile(1.5,1,0x87cfff);var p=profile(selected(c));return p==null?LAVA:p;}
}
