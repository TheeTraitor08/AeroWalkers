package aerowalker.legs;

import aerowalker.engine.content.WalkerCoreBlockEntity;
import aerowalker.engine.content.LegJointBlockEntity;
import aerowalker.engine.core.LegGait;
import aerowalker.engine.walker.LegRuntime;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.entity.BlockEntity;

public final class LegSettings {
 public static final String KEY="AerowalkerLegSettings";
 public record Gait(boolean physical,double stride,double lift,double cycle,String style) {}
 public record Limits(double min,double max) {}
 public static Gait get(WalkerCoreBlockEntity core){
  var t=core.getPersistentData().getCompound(KEY);
  String style=GaitLaw.style(GaitLaw.styleIndex(t.getString("style")));
  return new Gait(false,factor(t,"stride"),factor(t,"lift"),factor(t,"cycle"),style);
 }
 private static double factor(CompoundTag t,String key){return t.contains(key)?bounded(t.getDouble(key),.5,1.5,1):1;}
 public static double bounded(double v,double min,double max,double fallback){return Double.isFinite(v)?Math.max(min,Math.min(max,v)):fallback;}
 public static Limits limits(BlockEntity be){
  if(OffsetterSettings.isOffsetter(be)){double a=OffsetterSettings.angle(be);return new Limits(a,a);}
  if(!(be instanceof LegJointBlockEntity))return new Limits(-Math.PI+.02,Math.PI-.02);
  var t=be.getPersistentData().getCompound(KEY);
  double bound=be.getBlockState().getBlock() instanceof aerowalker.engine.content.LegJointBlock joint&&joint.isSwivel()?175:120;
  double lo=Math.toRadians(t.contains("min")?bounded(t.getDouble("min"),-175,175,-bound):-bound);
  double hi=Math.toRadians(t.contains("max")?bounded(t.getDouble("max"),-175,175,bound):bound);
  return new Limits(Math.min(lo,hi),Math.max(lo,hi));
 }
 public static boolean customLimits(BlockEntity be){return OffsetterSettings.isOffsetter(be)||be instanceof LegJointBlockEntity&&be.getPersistentData().getCompound(KEY).contains("min");}
 public static void save(WalkerCoreBlockEntity core,Gait g){
  var t=core.getPersistentData().getCompound(KEY).copy();t.putBoolean("physical",false);t.putDouble("stride",g.stride());t.putDouble("lift",g.lift());t.putDouble("cycle",g.cycle());t.putString("style",g.style());core.getPersistentData().put(KEY,t);core.setChanged();core.sendData();
 }
 public static boolean nativeAttached(WalkerCoreBlockEntity c){return c.getPersistentData().getBoolean("AerowalkerNativeAttached");}
 public static void nativeAttached(WalkerCoreBlockEntity c,boolean value){c.getPersistentData().putBoolean("AerowalkerNativeAttached",value);c.setChanged();}
 public static int directionIndex(WalkerCoreBlockEntity c){return Math.max(0,Math.min(4,c.getPersistentData().getCompound(KEY).getInt("forward")));}
 public static net.minecraft.core.Direction forward(WalkerCoreBlockEntity c){return switch(directionIndex(c)){case 1->net.minecraft.core.Direction.NORTH;case 2->net.minecraft.core.Direction.EAST;case 3->net.minecraft.core.Direction.SOUTH;case 4->net.minecraft.core.Direction.WEST;default->c.getBlockState().getValue(aerowalker.engine.content.WalkerCoreBlock.FACING);};}
 public static void direction(WalkerCoreBlockEntity c,int dir){var t=c.getPersistentData().getCompound(KEY);t.putInt("forward",Math.max(0,Math.min(4,dir)));c.getPersistentData().put(KEY,t);c.setChanged();c.sendData();}
 public static void saveLimits(LegJointBlockEntity joint,double lo,double hi){
  var t=joint.getPersistentData().getCompound(KEY).copy();t.putDouble("min",lo);t.putDouble("max",hi);joint.getPersistentData().put(KEY,t);joint.setChanged();joint.sendData();
 }
 public static int armSpeed(WalkerCoreBlockEntity core){var t=core.getPersistentData().getCompound(KEY);return t.contains("armSpeed")?Math.max(25,Math.min(400,t.getInt("armSpeed"))):100;}
 public static void armSpeed(WalkerCoreBlockEntity core,int speed){var t=core.getPersistentData().getCompound(KEY).copy();t.putInt("armSpeed",Math.max(25,Math.min(400,speed)));core.getPersistentData().put(KEY,t);core.setChanged();core.sendData();}
 public static double jointSpeed(BlockEntity be){return be==null?1:factor(be.getPersistentData().getCompound(KEY),"motorSpeed");}
 public static double jointResponse(BlockEntity be){return be==null?1:factor(be.getPersistentData().getCompound(KEY),"motorResponse");}
 public static void saveMotor(LegJointBlockEntity be,double speed,double response){var t=be.getPersistentData().getCompound(KEY).copy();t.putDouble("motorSpeed",bounded(speed,.5,1.5,1));t.putDouble("motorResponse",bounded(response,.5,1.5,1));be.getPersistentData().put(KEY,t);be.setChanged();be.sendData();}
 public static ContactSuspension.Tuning suspension(WalkerCoreBlockEntity c){
  var t=c.getPersistentData().getCompound(KEY);
  return new ContactSuspension.Tuning(percent(t,"suspension",50),percent(t,"damping",50),percent(t,"weightTransfer",0),percent(t,"landingAbsorption",0),true);
 }
 private static int percent(CompoundTag t,String key,int min){return t.contains(key)?Math.max(min,Math.min(150,t.getInt(key))):100;}
 public static void suspension(WalkerCoreBlockEntity c,ContactSuspension.Tuning v){
  if(v==null||!v.valid())return;var t=c.getPersistentData().getCompound(KEY).copy();t.putInt("suspension",v.stiffness());t.putInt("damping",v.damping());t.putInt("weightTransfer",v.transfer());t.putInt("landingAbsorption",v.landing());t.putBoolean("contactDrive",true);c.getPersistentData().put(KEY,t);c.setChanged();c.sendData();
 }
 private static final ThreadLocal<Gait> CURRENT=new ThreadLocal<>();
 public static void enter(WalkerCoreBlockEntity c){CURRENT.set(get(c));}
 public static void leave(){CURRENT.remove();}
 public static Gait current(){return CURRENT.get();}
 public static LegGait tune(LegGait g,LegRuntime leg){
  Gait s=current();if(s==null||leg.arm)return g;

  return NativeGaitPolicy.tune(g,leg.biped(),s.stride(),s.lift(),s.cycle(),s.style());
 }
}
