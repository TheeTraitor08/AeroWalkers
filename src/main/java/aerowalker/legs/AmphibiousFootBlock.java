package aerowalker.legs;
import aerowalker.engine.content.LegFootBlock;
import aerowalker.engine.content.SpikedFootBlock;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.block.state.*;

public final class AmphibiousFootBlock extends LegFootBlock {
 public AmphibiousFootBlock(Properties p){super(p,Kind.NORMAL);registerDefaultState(defaultBlockState().setValue(SpikedFootBlock.ARMED,false));}

 @Override @SuppressWarnings({"rawtypes","unchecked"})
 protected void createBlockStateDefinition(StateDefinition.Builder b){super.createBlockStateDefinition(b);b.add(SpikedFootBlock.ARMED);}
 @Override public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level l,BlockState s,BlockEntityType<T> t){return super.getTicker(l,s,t);}
}
