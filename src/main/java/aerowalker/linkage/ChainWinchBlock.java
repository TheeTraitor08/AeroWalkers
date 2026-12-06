package aerowalker.linkage;

import aerowalker.paint.PaintState;
import com.mojang.serialization.MapCodec;
import com.simibubi.create.content.kinetics.base.DirectionalKineticBlock;
import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import com.simibubi.create.foundation.block.IBE;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Direction.Axis;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.BlockHitResult;

public final class ChainWinchBlock extends DirectionalKineticBlock implements IBE<ChainWinchBlock.Winch> {
   private static final MapCodec<ChainWinchBlock> CODEC = simpleCodec(ChainWinchBlock::new);

   public ChainWinchBlock(BlockBehaviour.Properties properties) {
      super(properties);
   }

   protected MapCodec<ChainWinchBlock> codec() {
      return CODEC;
   }

   public Class<Winch> getBlockEntityClass() {
      return Winch.class;
   }

   public BlockEntityType<? extends Winch> getBlockEntityType() {
      return (BlockEntityType)ConvoyModule.CHAIN_WINCH_ENTITY.get();
   }

   public BlockState getStateForPlacement(BlockPlaceContext context) {
      return (BlockState)this.defaultBlockState().setValue(FACING, context.getClickedFace());
   }

   public Direction.Axis getRotationAxis(BlockState state) {
      return ((Direction)state.getValue(FACING)).getAxis() == Axis.Y ? Axis.Z : Axis.Y;
   }

   public boolean hasShaftTowards(LevelReader level, BlockPos pos, BlockState state, Direction face) {
      return face.getAxis() == this.getRotationAxis(state);
   }

   protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
      if (stack.is(Items.CHAIN)) {
         return ConvoyCouplerBlock.useChain(level, pos, player, hand);
      } else {
         return stack.isEmpty() ? ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION : ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION;
      }
   }

   protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
      if (level instanceof ServerLevel server) {
         player.displayClientMessage(Convoys.get(server).attachmentStatus(pos), true);
      }

      return InteractionResult.sidedSuccess(level.isClientSide);
   }

   public InteractionResult onWrenched(BlockState var1, UseOnContext var2) {
      return FlexibleChain.wrench(var1, var2);
   }

   public InteractionResult onSneakWrenched(BlockState var1, UseOnContext var2) {
      return super.onSneakWrenched(var1, var2);
   }

   public void onRemove(BlockState state, Level level, BlockPos pos, BlockState replacement, boolean moving) {
      ConvoyCouplerBlock.unlinkOnRemoval(state, level, pos, replacement);
      super.onRemove(state, level, pos, replacement, moving);
   }

   protected void createBlockStateDefinition(StateDefinition.Builder var1) {
      super.createBlockStateDefinition(var1);
      PaintState.add(var1);
   }

   public static final class Winch extends KineticBlockEntity {
      public Winch(BlockPos pos, BlockState state) {
         super((BlockEntityType)ConvoyModule.CHAIN_WINCH_ENTITY.get(), pos, state);
      }

      public void tick() {
         super.tick();
         Level var2 = this.level;
         if (var2 instanceof ServerLevel server) {
            if (this.getSpeed() != 0.0F) {
               Convoys.get(server).reel(this.worldPosition, this.getSpeed());
            }
         }

      }
   }

   @Override protected net.minecraft.world.phys.shapes.VoxelShape getShape(BlockState state,net.minecraft.world.level.BlockGetter level,BlockPos pos,net.minecraft.world.phys.shapes.CollisionContext context) {
      return aerowalker.CouplingShapes.shape(true,state.getValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.FACING));
   }
}
