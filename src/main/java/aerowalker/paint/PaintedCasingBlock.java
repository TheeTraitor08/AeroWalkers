package aerowalker.paint;
import com.simibubi.create.content.decoration.encasing.CasingBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.*;
public final class PaintedCasingBlock extends CasingBlock {
 public PaintedCasingBlock(BlockBehaviour.Properties p){super(p);}
 @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> b){super.createBlockStateDefinition(b);PaintState.add(b);}
}
