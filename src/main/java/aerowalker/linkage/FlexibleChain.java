package aerowalker.linkage;
import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import com.simibubi.create.content.equipment.wrench.IWrenchable;
import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import org.joml.Vector3d;

public final class FlexibleChain {
 private FlexibleChain(){}
 public static Direction actualFacing(Object mounted){
  var m=(Convoys.Mounted)mounted;
  return m.hull().getLevel().getBlockState(m.pos()).getValue(BlockStateProperties.FACING);
 }
 public static void tension(Object first,Object second,Object link){   }
 public static InteractionResult wrench(BlockState state,UseOnContext ctx){
  var level=ctx.getLevel();var pos=ctx.getClickedPos();var axis=ctx.getClickedFace().getAxis();
  var direction=state.getValue(BlockStateProperties.FACING);
  if(direction.getAxis()==axis)return InteractionResult.SUCCESS;
  var next=state.setValue(BlockStateProperties.FACING,direction.getClockWise(axis));
  if(!next.canSurvive(level,pos))return InteractionResult.PASS;

  if(!level.isClientSide){KineticBlockEntity.switchToBlockState(level,pos,next);if(level.getBlockState(pos)!=state)IWrenchable.playRotateSound(level,pos);}
  return InteractionResult.sidedSuccess(level.isClientSide);
 }
}
