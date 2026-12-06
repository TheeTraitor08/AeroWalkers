package aerowalker;
import aerowalker.engine.content.*;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.neoforged.neoforge.energy.IEnergyStorage;

public final class ElectricDrive {
 public static final int CAPACITY=200000, INPUT=4000, FE_PER_MB=200;
 public static final String STORED="aerowalker_fe";
 public static final BooleanProperty MOUNT_ION=BooleanProperty.create("ion");
 public static int stored(WalkerCoreBlockEntity c){return Math.max(0,Math.min(CAPACITY,c.getPersistentData().getInt(STORED)));}
 public static void set(WalkerCoreBlockEntity c,int n){c.getPersistentData().putInt(STORED,Math.max(0,Math.min(CAPACITY,n)));c.setChanged();}
 public static IEnergyStorage storage(WalkerCoreBlockEntity c,Direction side){
  if(c.isCalcifer()||side==c.getBlockState().getValue(WalkerCoreBlock.FACING))return null;
  return new IEnergyStorage(){
   public int receiveEnergy(int max,boolean simulate){int take=Math.max(0,Math.min(Math.min(INPUT,max),CAPACITY-stored(c)));if(!simulate&&take>0)set(c,stored(c)+take);return take;}
   public int extractEnergy(int max,boolean simulate){return 0;}
   public int getEnergyStored(){return stored(c);}public int getMaxEnergyStored(){return CAPACITY;}public boolean canExtract(){return false;}public boolean canReceive(){return true;}
  };
 }
 public static boolean ion(BlockEntity be){if(be==null)return false;var s=be.getLevel()==null?be.getBlockState():be.getLevel().getBlockState(be.getBlockPos());return s.getBlock() instanceof IonJetBlock||(s.hasProperty(MOUNT_ION)&&s.getValue(MOUNT_ION));}
 public static int mode(WalkerCoreBlockEntity c){boolean ion=false,fluid=false;for(var e:Propulsion.engines(c)){if(e.electric())ion=true;else fluid=true;}return ion?(fluid?2:1):0;}
 public static int cost(double equivalent){return Math.max(0,(int)Math.ceil(equivalent*FE_PER_MB));}
 public static boolean consume(WalkerCoreBlockEntity c,double amount,boolean simulate){int due=cost(amount);int stored=stored(c);if(stored<due)return false;if(!simulate&&due>0)set(c,stored-due);return true;}
}
