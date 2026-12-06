package aerowalker;
import com.simibubi.create.content.kinetics.base.RotatedPillarKineticBlock;
import com.simibubi.create.foundation.block.IBE;
import net.minecraft.core.*;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
public final class StabilizerBlock extends RotatedPillarKineticBlock implements IBE<StabilizerEntity> {
 @Override protected net.minecraft.world.InteractionResult useWithoutItem(BlockState s,net.minecraft.world.level.Level l,BlockPos p,net.minecraft.world.entity.player.Player player,net.minecraft.world.phys.BlockHitResult hit){
  if(!player.isShiftKeyDown()||getRotationAxis(s)==Direction.Axis.Y)return super.useWithoutItem(s,l,p,player,hit);
  if(!l.isClientSide&&l.getBlockEntity(p) instanceof StabilizerEntity e){e.toggleRedstone();player.displayClientMessage(net.minecraft.network.chat.Component.literal("Stabilizer redstone tilt: "+(e.redstoneEnabled()?"ON":"OFF")),true);}
  return net.minecraft.world.InteractionResult.sidedSuccess(l.isClientSide);
 }
 @Override protected void createBlockStateDefinition(net.minecraft.world.level.block.state.StateDefinition.Builder<net.minecraft.world.level.block.Block,BlockState> b){super.createBlockStateDefinition(b);aerowalker.paint.PaintState.add(b);}
 public StabilizerBlock(Properties p){super(p);}
 @Override public Direction.Axis getRotationAxis(BlockState s){return s.getValue(AXIS);}
 @Override public boolean hasShaftTowards(LevelReader l,BlockPos p,BlockState s,Direction d){return d.getAxis()==getRotationAxis(s);}
 @Override public Class<StabilizerEntity> getBlockEntityClass(){return StabilizerEntity.class;}
 @Override public BlockEntityType<? extends StabilizerEntity> getBlockEntityType(){return ControlsMod.SE.get();}
}
