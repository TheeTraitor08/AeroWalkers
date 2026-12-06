package aerowalker.legs;
import aerowalker.engine.content.WalkerCoreBlockEntity;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;

public final class BallastTank implements IFluidHandler {
 public static final int CAPACITY=4000, MINIMUM=250;
 public static final String KEY="AerowalkerBallastWater";
 private final WalkerCoreBlockEntity core;private final IFluidHandler fuel;
 public BallastTank(WalkerCoreBlockEntity c,IFluidHandler f){core=c;fuel=f;}
 public static int amount(WalkerCoreBlockEntity c){return Math.max(0,Math.min(CAPACITY,c.getPersistentData().getInt(KEY)));}
 private void set(int n){core.getPersistentData().putInt(KEY,Math.max(0,Math.min(CAPACITY,n)));core.setChanged();core.sendData();}
 public int getTanks(){return fuel.getTanks()+1;}
 public FluidStack getFluidInTank(int t){return t==0?new FluidStack(Fluids.WATER,amount(core)):fuel.getFluidInTank(t-1);}
 public int getTankCapacity(int t){return t==0?CAPACITY:fuel.getTankCapacity(t-1);}
 public boolean isFluidValid(int t,FluidStack stack){return t==0?stack.is(Fluids.WATER):fuel.isFluidValid(t-1,stack);}
 public int fill(FluidStack stack,FluidAction action){if(!stack.is(Fluids.WATER))return fuel.fill(stack,action);int take=Math.max(0,Math.min(stack.getAmount(),CAPACITY-amount(core)));if(take>0&&action.execute())set(amount(core)+take);return take;}
 public FluidStack drain(FluidStack stack,FluidAction action){if(!stack.is(Fluids.WATER))return fuel.drain(stack,action);return water(stack.getAmount(),action);}
 public FluidStack drain(int max,FluidAction action){if(amount(core)>0)return water(max,action);return fuel.drain(max,action);}
 private FluidStack water(int max,FluidAction action){int take=Math.max(0,Math.min(max,amount(core)));if(take==0)return FluidStack.EMPTY;if(action.execute())set(amount(core)-take);return new FluidStack(Fluids.WATER,take);}
}
