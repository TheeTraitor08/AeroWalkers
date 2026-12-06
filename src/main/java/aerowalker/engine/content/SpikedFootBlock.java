package aerowalker.engine.content;

import aerowalker.paint.PaintState;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.Property;

public class SpikedFootBlock extends LegFootBlock {
   public static final BooleanProperty ARMED = BooleanProperty.create("armed");

   public SpikedFootBlock(BlockBehaviour.Properties properties) {
      super(properties, LegFootBlock.Kind.CLIMB);
      this.registerDefaultState((BlockState)((BlockState)this.stateDefinition.any()).setValue(ARMED, false));
   }

   protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
      builder.add(new Property[]{ARMED});
      PaintState.add(builder);
   }
}
