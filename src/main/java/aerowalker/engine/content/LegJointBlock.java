package aerowalker.engine.content;
import net.minecraft.server.level.ServerPlayer;
import aerowalker.legs.StandaloneLimb;


import aerowalker.engine.ModContent;
import aerowalker.engine.walker.BuiltLegAssembler;
import aerowalker.paint.PaintState;
import com.simibubi.create.content.equipment.wrench.IWrenchable;
import com.simibubi.create.foundation.block.IBE;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.DirectionalBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.phys.BlockHitResult;
import org.jetbrains.annotations.Nullable;

public class LegJointBlock extends Block implements IBE<LegJointBlockEntity>, IWrenchable {
   public static final EnumProperty<Direction> FACING;
   private final boolean swivel;

   public LegJointBlock(boolean swivel, BlockBehaviour.Properties properties) {
      super(properties);
      this.swivel = swivel;
      this.registerDefaultState((BlockState)((BlockState)this.stateDefinition.any()).setValue(FACING, Direction.DOWN));
   }

   public boolean isSwivel() {
      return this.swivel;
   }

   protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
      builder.add(new Property[]{FACING});
      PaintState.add(builder);
   }

   protected RenderShape getRenderShape(BlockState state) {
      return RenderShape.ENTITYBLOCK_ANIMATED;
   }

   public Class<LegJointBlockEntity> getBlockEntityClass() {
      return LegJointBlockEntity.class;
   }

   public BlockEntityType<? extends LegJointBlockEntity> getBlockEntityType() {
      return (BlockEntityType)ModContent.LEG_JOINT_BE.get();
   }

   protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moving) {
      IBE.onRemove(state, level, pos, newState);
   }

   protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {

  if(!player.isShiftKeyDown()&&player.getMainHandItem().isEmpty()&&level.getBlockEntity(pos) instanceof LegJointBlockEntity joint){
  if(level.isClientSide){return InteractionResult.SUCCESS;}
  if(player instanceof ServerPlayer sp){
  if(StandaloneLimb.isStandalone(joint)){StandaloneLimb.disassemble(sp,joint);return InteractionResult.CONSUME;}
  else if(StandaloneLimb.canStart(joint)){StandaloneLimb.tryAssemble(sp,joint,true);return InteractionResult.CONSUME;}
  else if(joint.child()==null&&dev.ryanhcode.sable.Sable.HELPER.getContaining(level,pos)!=null&&aerowalker.legs.NativeHoneyGlue.hasLimb(level,pos,pos.relative(state.getValue(LegJointBlock.FACING)))&&sp.mayBuild()&&level.mayInteract(sp,pos)){
   aerowalker.engine.walker.BuiltLegAssembler.markEdited();
   sp.displayClientMessage(net.minecraft.network.chat.Component.literal("Walker limb edit queued."),true);
   return InteractionResult.CONSUME;
  }
 }}

      if (!player.isShiftKeyDown()) {
         return InteractionResult.PASS;
      } else if (level.isClientSide) {
         return InteractionResult.SUCCESS;
      } else {
         BlockEntity var7 = level.getBlockEntity(pos);
         if (var7 instanceof LegJointBlockEntity) {
            LegJointBlockEntity joint = (LegJointBlockEntity)var7;
            Direction var9 = (Direction)state.getValue(FACING);
            Direction side = joint.locked() != null ? null : (this.swivel ? var9.getOpposite() : (joint.mount() != null ? joint.mount() : mountSide(level, pos, var9)));
            joint.setLocked(side);
            BuiltLegAssembler.markEdited();
            player.displayClientMessage(side == null ? Component.translatable("aerowalker.joint.unlocked") : Component.translatable("aerowalker.joint.locked", new Object[]{Component.translatable("aerowalker.side." + side.getName())}), true);
            level.playSound((Player)null, pos, side == null ? SoundEvents.IRON_TRAPDOOR_OPEN : SoundEvents.IRON_TRAPDOOR_CLOSE, SoundSource.BLOCKS, 0.6F, 1.4F);
            return InteractionResult.CONSUME;
         } else {
            return InteractionResult.PASS;
         }
      }
   }

   public static Direction mountSide(BlockGetter level, BlockPos pos, Direction towardsChild) {
      for(Direction d : Direction.values()) {
         if (d != towardsChild) {
            BlockState n = level.getBlockState(pos.relative(d));
            if (n.getBlock() instanceof LegJointBlock && n.getValue(FACING) == d.getOpposite()) {
               return d;
            }
         }
      }

      Direction back = towardsChild.getOpposite();
      if (!level.getBlockState(pos.relative(back)).isAir()) {
         return back;
      } else {
         for(Direction d : Direction.values()) {
            if (d != towardsChild && d != back && !level.getBlockState(pos.relative(d)).isAir()) {
               return d;
            }
         }

         return back;
      }
   }

   public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
      return (BlockState)this.defaultBlockState().setValue(FACING, aerowalker.legs.JointPlacement.facing(this,context));
   }

   static {
      FACING = DirectionalBlock.FACING;
   }

 @Override public void setPlacedBy(Level level,BlockPos pos,BlockState state,net.minecraft.world.entity.LivingEntity placer,net.minecraft.world.item.ItemStack stack){
  super.setPlacedBy(level,pos,state,placer,stack);
  if(level.isClientSide||!(level.getBlockEntity(pos) instanceof LegJointBlockEntity joint))return;
  var facing=state.getValue(LegJointBlock.FACING);var support=facing.getOpposite();
  if(level.getBlockState(pos.relative(support)).isAir())support=LegJointBlock.mountSide(level,pos,facing);
  if(support!=null&&support!=facing&&!level.getBlockState(pos.relative(support)).isAir())joint.setLocked(support);
  if(aerowalker.legs.HingeOrientation.hinge(joint)&&placer instanceof Player p){
   var axle=p.getDirection().getClockWise();
   if(support!=null&&support.getAxis()!=facing.getAxis()){
    var cross=net.minecraft.world.phys.Vec3.atLowerCornerOf(support.getNormal()).cross(net.minecraft.world.phys.Vec3.atLowerCornerOf(facing.getNormal()));
    axle=net.minecraft.core.Direction.getNearest(cross.x,cross.y,cross.z);
   }else if(axle.getAxis()==facing.getAxis())axle=aerowalker.legs.HingeOrientation.defaultAxle(facing);
   aerowalker.legs.HingeOrientation.save(joint,axle);
  }
 }
 @Override public InteractionResult onSneakWrenched(BlockState state,net.minecraft.world.item.context.UseOnContext ctx){
  if(ctx.getLevel().getBlockEntity(ctx.getClickedPos()) instanceof LegJointBlockEntity joint&&joint.child()!=null)return InteractionResult.PASS;
  return com.simibubi.create.content.equipment.wrench.IWrenchable.super.onSneakWrenched(state,ctx);
 }
 @Override public InteractionResult onWrenched(BlockState state,net.minecraft.world.item.context.UseOnContext context){
  var level=context.getLevel();var pos=context.getClickedPos();var player=context.getPlayer();
  if(!(level.getBlockEntity(pos) instanceof LegJointBlockEntity joint)||joint.child()!=null)return InteractionResult.PASS;
  if(player==null||!player.mayBuild()||!level.mayInteract(player,pos))return InteractionResult.PASS;
  var facing=state.getValue(LegJointBlock.FACING);var clicked=context.getClickedFace();var axis=clicked.getAxis();var next=facing;

  if(aerowalker.legs.HingeOrientation.hinge(joint)&&facing.getAxis()==axis&&(joint.locked()==null||joint.locked().getAxis()==axis)){
   if(!level.isClientSide){aerowalker.legs.HingeOrientation.quarterTurn(joint,clicked);com.simibubi.create.content.equipment.wrench.IWrenchable.playRotateSound(level,pos);aerowalker.engine.walker.BuiltLegAssembler.markEdited();}
   return InteractionResult.SUCCESS;
  }
  if(facing.getAxis()!=axis)next=facing.getClockWise(axis);
  else if(axis==net.minecraft.core.Direction.Axis.Y)next=player.getDirection();
  else next=net.minecraft.core.Direction.UP;
  var lock=joint.locked();if(next==lock&&next.getAxis()!=axis)next=next.getClockWise(axis);
  if(next==lock||next==facing)return InteractionResult.PASS;
  if(!level.isClientSide){level.setBlock(pos,state.setValue(LegJointBlock.FACING,next),3);if(level.getBlockEntity(pos) instanceof LegJointBlockEntity updated){if(lock!=null&&lock!=next&&!level.getBlockState(pos.relative(lock)).isAir())updated.setLocked(lock);else updated.setLocked(null);aerowalker.legs.HingeOrientation.clear(updated);}com.simibubi.create.content.equipment.wrench.IWrenchable.playRotateSound(level,pos);aerowalker.engine.walker.BuiltLegAssembler.markEdited();}
  return InteractionResult.SUCCESS;
 }

}
