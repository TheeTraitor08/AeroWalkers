package aerowalker.engine.content;

import aerowalker.paint.PaintState;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

public class PilotControlsBlock extends SimpleFacingBlock implements EntityBlock {
   public static Consumer<BlockPos> clientStartPiloting = (pos) -> {
   };

   public PilotControlsBlock(BlockBehaviour.Properties properties) {
      super(properties);
   }

   protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
      if (player.isShiftKeyDown()) {
         if (!level.isClientSide && player instanceof ServerPlayer) {
            ServerPlayer sp = (ServerPlayer)player;
            BlockEntity var8 = level.getBlockEntity(pos);
            if (var8 instanceof PilotControlsBlockEntity) {
               PilotControlsBlockEntity be = (PilotControlsBlockEntity)var8;
               sp.openMenu(be, (buf) -> buf.writeBlockPos(pos));
            }
         }

         return InteractionResult.sidedSuccess(level.isClientSide);
      } else {
         if (level.isClientSide) {
            clientStartPiloting.accept(pos);
         }

         return InteractionResult.sidedSuccess(level.isClientSide);
      }
   }

   protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
      return BlockShapes.get("pilot_controls", 0, (BlockShapes.yOf((Direction)state.getValue(FACING)) + 180) % 360);
   }

   protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
      return Shapes.block();
   }

   public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
      return new PilotControlsBlockEntity(pos, state);
   }

   protected void createBlockStateDefinition(StateDefinition.Builder var1) {
      super.createBlockStateDefinition(var1);
      PaintState.add(var1);
   }
}
