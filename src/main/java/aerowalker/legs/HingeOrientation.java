package aerowalker.legs;

import aerowalker.engine.content.LegJointBlock;
import aerowalker.engine.content.LegJointBlockEntity;
import aerowalker.engine.content.WalkerCoreBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

public final class HingeOrientation {
 private static final String KEY="AerowalkerHingeAxle";
 private HingeOrientation(){}
 public static boolean hinge(LegJointBlockEntity j){return j.getBlockState().getBlock() instanceof LegJointBlock b&&!b.isSwivel();}
 public static Direction explicit(LegJointBlockEntity j){if(!hinge(j))return null;var tag=j.getPersistentData();if(!tag.contains(KEY))return null;var d=Direction.byName(tag.getString(KEY));var face=j.getBlockState().getValue(LegJointBlock.FACING);return d!=null&&d.getAxis()!=face.getAxis()?d:null;}
 public static Direction defaultAxle(Direction facing){return facing.getAxis()==Direction.Axis.X?Direction.SOUTH:Direction.EAST;}
 public static void save(LegJointBlockEntity j,Direction d){if(!hinge(j)||d==null||d.getAxis()==j.getBlockState().getValue(LegJointBlock.FACING).getAxis())return;j.getPersistentData().putString(KEY,d.getName());j.setChanged();j.sendData();}
 public static void clear(LegJointBlockEntity j){j.getPersistentData().remove(KEY);j.setChanged();j.sendData();}
 public static void quarterTurn(LegJointBlockEntity j,Direction face){var facing=j.getBlockState().getValue(LegJointBlock.FACING);Direction axle=explicit(j);if(axle==null){var a=j.axis();if(a!=null&&a.lengthSquared()>.5f){var best=Direction.getNearest(a.x,a.y,a.z);if(best.getAxis()!=facing.getAxis())axle=best;}}if(axle==null)axle=defaultAxle(facing);save(j,face.getAxisDirection()==Direction.AxisDirection.POSITIVE?axle.getClockWise(facing.getAxis()):axle.getClockWise(facing.getAxis()).getClockWise(facing.getAxis()).getClockWise(facing.getAxis()));}
 public static Vec3 assemblyAxis(Level level,Vec3 plot,Vec3 fallback){if(level.getBlockEntity(BlockPos.containing(plot)) instanceof LegJointBlockEntity j){if(OffsetterSettings.isOffsetter(j))return OffsetterSettings.axis(j);var axis=explicit(j);if(axis!=null)return Vec3.atLowerCornerOf(axis.getNormal());}return fallback;}
 public static Vector3f displayAxis(LegJointBlockEntity j,Vector3f fallback){var d=explicit(j);return d!=null&&j.child()==null?new Vector3f(d.getStepX(),d.getStepY(),d.getStepZ()):fallback;}
 public static Direction heading(Direction fallback,Level level,BlockPos pos){return level.getBlockEntity(pos) instanceof WalkerCoreBlockEntity c?LegSettings.forward(c):fallback;}
 public static Direction heading(Direction fallback,WalkerCoreBlockEntity core){return LegSettings.forward(core);}
}
