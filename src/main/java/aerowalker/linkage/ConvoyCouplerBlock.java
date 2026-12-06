package aerowalker.linkage;

import aerowalker.paint.PaintState;
import com.mojang.serialization.MapCodec;
import com.simibubi.create.content.equipment.wrench.IWrenchable;
import dev.ryanhcode.sable.Sable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

public final class ConvoyCouplerBlock extends Block implements IWrenchable {
   private static final MapCodec<ConvoyCouplerBlock> CHAIN = simpleCodec((props) -> new ConvoyCouplerBlock(props, true));
   private static final MapCodec<ConvoyCouplerBlock> RADIO = simpleCodec((props) -> new ConvoyCouplerBlock(props, false));
   static final DirectionProperty FACING;
   private final boolean physical;

   public ConvoyCouplerBlock(BlockBehaviour.Properties properties, boolean physical) {
      super(properties);
      this.physical = physical;
      this.registerDefaultState((BlockState)((BlockState)this.stateDefinition.any()).setValue(FACING, Direction.UP));
   }

   protected MapCodec<ConvoyCouplerBlock> codec() {
      return this.physical ? CHAIN : RADIO;
   }

   protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
      builder.add(new Property[]{FACING});
      PaintState.add(builder);
   }

   public BlockState getStateForPlacement(BlockPlaceContext context) {
      return (BlockState)this.defaultBlockState().setValue(FACING, context.getClickedFace());
   }

   protected BlockState rotate(BlockState state, Rotation rotation) {
      return (BlockState)state.setValue(FACING, rotation.rotate((Direction)state.getValue(FACING)));
   }

   protected BlockState mirror(BlockState state, Mirror mirror) {
      return (BlockState)state.setValue(FACING, mirror.mirror((Direction)state.getValue(FACING)));
   }

   protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
      return aerowalker.CouplingShapes.shape(false,state.getValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.FACING));
   }

   boolean physical() {
      return this.physical;
   }

   public static Vec3 visualAnchor(BlockPos pos, BlockState state) {
      double offset = state.is((Block)ConvoyModule.CHAIN_WINCH.get()) ? 0.44 : (state.is((Block)ConvoyModule.CHAIN_CONNECTOR.get()) ? 0.22 : 0.07);
      return Vec3.atCenterOf(pos).relative((Direction)state.getValue(FACING), offset);
   }

   public InteractionResult onWrenched(BlockState var1, UseOnContext var2) {
      return FlexibleChain.wrench(var1, var2);
   }

   public InteractionResult onSneakWrenched(BlockState var1, UseOnContext var2) {
      return IWrenchable.super.onSneakWrenched(var1, var2);
   }

   private InteractionResult wrench(UseOnContext context, boolean unlink) {
      if (this.physical) {
         return winchWrench(context, unlink);
      } else if (context.getPlayer() == null) {
         return InteractionResult.PASS;
      } else {
         Level var4 = context.getLevel();
         if (var4 instanceof ServerLevel) {
            ServerLevel server = (ServerLevel)var4;
            Component result = Convoys.get(server).wirelessWrench(server, context.getPlayer(), context.getClickedPos(), context.getHand(), unlink);
            context.getPlayer().displayClientMessage(result, true);
         }

         return InteractionResult.sidedSuccess(context.getLevel().isClientSide);
      }
   }

   protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
      if (this.physical && stack.is(Items.CHAIN)) {
         return useChain(level, pos, player, hand);
      } else if (stack.isEmpty()) {
         return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
      } else if (!this.physical && stack.is(Items.STICK)) {
         if (level instanceof ServerLevel) {
            ServerLevel server = (ServerLevel)level;
            player.displayClientMessage(Convoys.get(server).adjustGap(pos, 1), true);
         }

         return ItemInteractionResult.sidedSuccess(level.isClientSide);
      } else {
         return ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION;
      }
   }

   protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
      if (level instanceof ServerLevel server) {
         Convoys convoys = Convoys.get(server);
         Component result = this.physical ? convoys.attachmentStatus(pos) : (player.isShiftKeyDown() ? convoys.adjustGap(pos, -1) : convoys.status(pos));
         player.displayClientMessage(result, true);
      }

      return InteractionResult.sidedSuccess(level.isClientSide);
   }

   static ItemInteractionResult useChain(Level level, BlockPos pos, Player player, InteractionHand hand) {
      if (level instanceof ServerLevel server) {
         player.displayClientMessage(Convoys.get(server).chain(server, player, pos, hand), true);
      }

      return ItemInteractionResult.sidedSuccess(level.isClientSide);
   }

   static InteractionResult winchWrench(UseOnContext context, boolean unlink) {
      Level var3 = context.getLevel();
      if (var3 instanceof ServerLevel level) {
         if (context.getPlayer() != null) {
            Convoys convoys = Convoys.get(level);
            context.getPlayer().displayClientMessage(unlink ? convoys.release(level, context.getPlayer(), context.getClickedPos()) : convoys.attachmentStatus(context.getClickedPos()), true);
         }
      }

      return InteractionResult.sidedSuccess(context.getLevel().isClientSide);
   }

   protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState replacement, boolean moving) {
      unlinkOnRemoval(state, level, pos, replacement);
      super.onRemove(state, level, pos, replacement, moving);
   }

   static void unlinkOnRemoval(BlockState state, Level level, BlockPos pos, BlockState replacement) {
      if (level instanceof ServerLevel server) {
         if (!replacement.is(state.getBlock()) && Sable.HELPER.getContaining(server, pos) != null) {
            Convoys.get(server).onMountRemoved(server, pos);
         }
      }

   }

   static {
      FACING = BlockStateProperties.FACING;
   }
}
