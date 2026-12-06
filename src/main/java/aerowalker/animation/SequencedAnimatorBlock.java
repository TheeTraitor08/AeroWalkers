package aerowalker.animation;
import aerowalker.ControlsMod;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.block.state.BlockState;
public final class SequencedAnimatorBlock extends Block implements EntityBlock {
 public SequencedAnimatorBlock(Properties p){super(p);}
 @Override public BlockEntity newBlockEntity(BlockPos p,BlockState s){return new SequencedAnimatorEntity(p,s);}
 @Override public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level l,BlockState s,BlockEntityType<T> t){return !l.isClientSide&&t==ControlsMod.ANIMATOR_BE.get()?(level,pos,state,be)->((SequencedAnimatorEntity)be).tick():null;}
 @Override public void setPlacedBy(Level level,BlockPos pos,BlockState state,LivingEntity placer,ItemStack stack){super.setPlacedBy(level,pos,state,placer,stack);if(!level.isClientSide&&level.getBlockEntity(pos) instanceof SequencedAnimatorEntity e){e.links(SequencedAnimatorItem.links(stack));var data=stack.getOrDefault(net.minecraft.core.component.DataComponents.CUSTOM_DATA,net.minecraft.world.item.component.CustomData.EMPTY).copyTag();int[] program=data.getIntArray(SequencedAnimatorEntity.DATA);if(program.length>0)e.setProgram(AnimationProgram.readProgram(program));}}
}
