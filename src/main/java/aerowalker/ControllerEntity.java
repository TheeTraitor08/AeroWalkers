package aerowalker;
import dev.ryanhcode.sable.api.block.BlockEntitySubLevelActor;
import net.minecraft.core.*;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
public final class ControllerEntity extends BlockEntity implements BlockEntitySubLevelActor {
 public ControllerEntity(BlockPos p,BlockState s){super(ControlsMod.CE.get(),p,s);}
 public int signal(Direction d){return level==null?0:level.getSignal(worldPosition.relative(d),d);}
 public Direction facing(){return getBlockState().getValue(BlockStateProperties.HORIZONTAL_FACING);}
 public double throttle(){return (signal(facing())-signal(facing().getOpposite()))/15.0;}
 public double steer(){return (signal(facing().getCounterClockWise())-signal(facing().getClockWise()))/15.0;}
 public int height(){return signal(Direction.UP);}
}
