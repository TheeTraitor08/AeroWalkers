package aerowalker.engine.content;
import aerowalker.ElectricDrive;
import aerowalker.ControlsMod;


import aerowalker.engine.ModContent;
import aerowalker.paint.PaintState;
import com.simibubi.create.content.equipment.wrench.IWrenchable;
import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Direction.Axis;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;
import org.joml.Vector3f;

public class JetMountBlock extends Block implements EntityBlock, IWrenchable {
   public static final DirectionProperty FACING;
   public static final BooleanProperty ALONG_Z;
   public static final EnumProperty<Shape> SHAPE;
   public static final int MAX_PLATFORM = 3;

   public JetMountBlock(BlockBehaviour.Properties properties) {
      super(properties);
      this.registerDefaultState((BlockState)((BlockState)((BlockState)((BlockState)this.stateDefinition.any()).setValue(FACING, Direction.SOUTH)).setValue(ALONG_Z, false)).setValue(SHAPE, JetMountBlock.Shape.SINGLE));
   }

   protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
      builder.add(new Property[]{FACING, ALONG_Z, SHAPE});
      PaintState.add(builder);

      builder.add(ElectricDrive.MOUNT_ION);
   }

   public static int rotX(BlockState state) {
      short var10000;
      switch ((Direction)state.getValue(FACING)) {
         case UP -> var10000 = 90;
         case DOWN -> var10000 = 270;
         default -> var10000 = 0;
      }

      return var10000;
   }

   public static int rotY(BlockState state) {
      int var10000;
      switch ((Direction)state.getValue(FACING)) {
         case UP:
         case DOWN:
            var10000 = (Boolean)state.getValue(ALONG_Z) ? 90 : 0;
            break;
         case WEST:
            var10000 = 90;
            break;
         case NORTH:
            var10000 = 180;
            break;
         case EAST:
            var10000 = 270;
            break;
         default:
            var10000 = 0;
      }

      return var10000;
   }

   public static Vector3f turn(BlockState state, Vector3f p) {
      return (new Quaternionf()).rotateY((float)Math.toRadians((double)(-rotY(state)))).rotateX((float)Math.toRadians((double)(-rotX(state)))).transform(p);
   }

   public static Direction right(BlockState state) {
      Vector3f r = turn(state, new Vector3f(1.0F, 0.0F, 0.0F));
      return Direction.getNearest(r.x, r.y, r.z);
   }

   public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
      Direction facing = context.getClickedFace();
      boolean alongZ = facing.getAxis().isVertical() && context.getHorizontalDirection().getAxis() == Axis.X;
      BlockState state = (BlockState)((BlockState)this.defaultBlockState().setValue(FACING, facing)).setValue(ALONG_Z, alongZ);
      return (BlockState)state.setValue(SHAPE, shapeAt(context.getLevel(), context.getClickedPos(), state));
   }

   protected BlockState updateShape(BlockState state, Direction dir, BlockState neighbour, LevelAccessor level, BlockPos pos, BlockPos neighbourPos) {
      return (BlockState)state.setValue(SHAPE, shapeAt(level, pos, state));
   }

   private static Shape shapeAt(BlockGetter level, BlockPos pos, BlockState state) {
      Direction right = right(state);
      int left = 0;

      int rightCount;
      for(rightCount = 0; left < 64 && joins(level.getBlockState(pos.relative(right, -(left + 1))), state); ++left) {
      }

      while(rightCount < 64 && joins(level.getBlockState(pos.relative(right, rightCount + 1)), state)) {
         ++rightCount;
      }

      int total = left + 1 + rightCount;
      int start = left / 3 * 3;
      int size = Math.min(3, total - start);
      int at = left - start;
      if (size == 1) {
         return JetMountBlock.Shape.SINGLE;
      } else {
         return at == 0 ? JetMountBlock.Shape.LEFT : (at == size - 1 ? JetMountBlock.Shape.RIGHT : JetMountBlock.Shape.MIDDLE);
      }
   }

   private static boolean joins(BlockState other, BlockState state) {
      return other.getBlock() instanceof JetMountBlock && other.getValue(FACING) == state.getValue(FACING) && other.getValue(ALONG_Z) == state.getValue(ALONG_Z);
   }

   protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
      Vector3f a = turn(state, new Vector3f(-0.5F, -0.25F, -0.5F));
      Vector3f b = turn(state, new Vector3f(0.5F, 0.25F, -0.3125F));
      return Shapes.box((double)Math.min(a.x, b.x) + (double)0.5F, (double)Math.min(a.y, b.y) + (double)0.5F, (double)Math.min(a.z, b.z) + (double)0.5F, (double)Math.max(a.x, b.x) + (double)0.5F, (double)Math.max(a.y, b.y) + (double)0.5F, (double)Math.max(a.z, b.z) + (double)0.5F);
   }

   protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {

  if(stack.is(ControlsMod.ION_ITEM.get())){
  if(!(level.getBlockEntity(pos) instanceof JetMountBlockEntity mount)||mount.attachment()!=JetMountBlockEntity.Attachment.NONE){return ItemInteractionResult.FAIL;}
  if(!level.isClientSide){level.setBlock(pos,state.setValue(ElectricDrive.MOUNT_ION,true),3);mount.setAttachment(JetMountBlockEntity.Attachment.JET);if(!player.getAbilities().instabuild)stack.shrink(1);}
  return ItemInteractionResult.sidedSuccess(level.isClientSide);}


      JetMountBlockEntity.Attachment put = stack.is((Item)ModContent.JET_FOOT_ITEM.get()) ? JetMountBlockEntity.Attachment.JET : (stack.is((Item)ModContent.CLIMBING_FOOT_ITEM.get()) ? JetMountBlockEntity.Attachment.SPIKE : null);
      if (put == null) {
         return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
      } else {
         BlockEntity var10 = level.getBlockEntity(pos);
         if (var10 instanceof JetMountBlockEntity) {
            JetMountBlockEntity mount = (JetMountBlockEntity)var10;
            if (mount.attachment() == JetMountBlockEntity.Attachment.NONE) {
               if (!level.isClientSide) {
                  mount.setAttachment(put);
                  if (!player.getAbilities().instabuild) {
                     stack.shrink(1);
                  }

                  level.playSound((Player)null, pos, SoundEvents.NETHERITE_BLOCK_PLACE, SoundSource.BLOCKS, 1.0F, 0.9F);
               }

               return ItemInteractionResult.sidedSuccess(level.isClientSide);
            }
         }

         return ItemInteractionResult.FAIL;
      }
   }

   protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
      if (player.isShiftKeyDown()) {
         BlockEntity var7 = level.getBlockEntity(pos);
         if (var7 instanceof JetMountBlockEntity) {
            JetMountBlockEntity mount = (JetMountBlockEntity)var7;
            if (mount.attachment() != JetMountBlockEntity.Attachment.NONE) {
               if (!level.isClientSide) {
                  ItemStack back = attachmentItem(mount);
                  mount.setAttachment(JetMountBlockEntity.Attachment.NONE);
                  if (!player.getInventory().add(back)) {
                     Block.popResource(level, pos, back);
                  }

                  level.playSound((Player)null, pos, SoundEvents.NETHERITE_BLOCK_BREAK, SoundSource.BLOCKS, 1.0F, 1.1F);
                  player.displayClientMessage(Component.translatable("aerowalker.jet_mount.removed"), true);
               }

               return InteractionResult.sidedSuccess(level.isClientSide);
            }
         }
      }

      return InteractionResult.PASS;
   }

   private static ItemStack attachmentItem(JetMountBlockEntity mount) {
      if(mount.hasEngine()&&ElectricDrive.ion(mount))return new ItemStack(ControlsMod.ION_ITEM.get());

      ItemStack var10000;
      switch (mount.attachment()) {
         case JET -> var10000 = new ItemStack((ItemLike)ModContent.JET_FOOT_ITEM.get());
         case SPIKE -> var10000 = new ItemStack((ItemLike)ModContent.CLIMBING_FOOT_ITEM.get());
         case NONE -> var10000 = ItemStack.EMPTY;
         default -> throw new MatchException((String)null, (Throwable)null);
      }

      return var10000;
   }

   public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
      if (!level.isClientSide && !player.getAbilities().instabuild) {
         BlockEntity var6 = level.getBlockEntity(pos);
         if (var6 instanceof JetMountBlockEntity) {
            JetMountBlockEntity mount = (JetMountBlockEntity)var6;
            if (mount.attachment() != JetMountBlockEntity.Attachment.NONE) {
               Block.popResource(level, pos, attachmentItem(mount));
            }
         }
      }

      return super.playerWillDestroy(level, pos, state, player);
   }

   public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
      return new JetMountBlockEntity(pos, state);
   }

   public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
      return !level.isClientSide ? null : (lvl, pos, st, be) -> {
         if (be instanceof JetMountBlockEntity mount) {
            mount.clientTick();
         }

      };
   }

   public static Vec3 enginePoint(BlockPos pos, BlockState state, JetMountBlockEntity mount, Vector3f modelPoint) {
      Vector3f p = mount.engineTransform(state).transformPosition(new Vector3f(modelPoint));
      return Vec3.atLowerCornerOf(pos).add((double)p.x, (double)p.y, (double)p.z);
   }

   static {
      FACING = BlockStateProperties.FACING;
      ALONG_Z = BooleanProperty.create("along_z");
      SHAPE = EnumProperty.create("shape", Shape.class);
   }

   public static enum Shape implements StringRepresentable {
      SINGLE,
      LEFT,
      MIDDLE,
      RIGHT;

      public String getSerializedName() {
         return this.name().toLowerCase(Locale.ROOT);
      }
   }
}
