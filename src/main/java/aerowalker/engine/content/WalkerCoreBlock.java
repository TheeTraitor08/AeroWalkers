package aerowalker.engine.content;
import net.minecraft.world.level.block.Block;


import aerowalker.engine.ModContent;
import aerowalker.engine.walker.WalkerAssemblyShow;
import aerowalker.engine.walker.WalkerFold;
import aerowalker.paint.PaintState;
import com.simibubi.create.content.kinetics.base.HorizontalKineticBlock;
import com.simibubi.create.foundation.block.IBE;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.SubLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

public class WalkerCoreBlock extends HorizontalKineticBlock implements IBE<WalkerCoreBlockEntity> {
   public static final EnumProperty<Direction> FACING;

   public WalkerCoreBlock(BlockBehaviour.Properties properties) {
      super(properties);
   }

   public BlockState getStateForPlacement(BlockPlaceContext context) {
      return (BlockState)this.defaultBlockState().setValue(FACING, context.getHorizontalDirection());
   }

   public boolean hasShaftTowards(LevelReader world, BlockPos pos, BlockState state, Direction face) {
      return face == state.getValue(FACING);
   }

   public Direction.Axis getRotationAxis(BlockState state) {
      return ((Direction)state.getValue(FACING)).getAxis();
   }

   protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {

  if(level.getBlockEntity(pos) instanceof WalkerCoreBlockEntity c && !c.isCalcifer()){
  boolean fill=stack.is(net.minecraft.world.item.Items.WATER_BUCKET),drain=stack.is(net.minecraft.world.item.Items.BUCKET)&&aerowalker.legs.BallastTank.amount(c)>=1000;if(fill||drain){
  if(!level.isClientSide){var tank=new aerowalker.legs.BallastTank(c,c.lavaTank);var action=net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction.EXECUTE;var water=new net.neoforged.neoforge.fluids.FluidStack(net.minecraft.world.level.material.Fluids.WATER,1000);if(fill&&aerowalker.legs.BallastTank.amount(c)<=aerowalker.legs.BallastTank.CAPACITY-1000){tank.fill(water,action);player.setItemInHand(hand,net.minecraft.world.item.ItemUtils.createFilledResult(stack,player,new ItemStack(net.minecraft.world.item.Items.BUCKET)));}else if(drain){tank.drain(water,action);player.setItemInHand(hand,net.minecraft.world.item.ItemUtils.createFilledResult(stack,player,new ItemStack(net.minecraft.world.item.Items.WATER_BUCKET)));}}
  return ItemInteractionResult.sidedSuccess(level.isClientSide);}}


      Item var9 = stack.getItem();
      if (var9 instanceof WalkerLink.Linkable linkable) {
         if (!level.isClientSide) {
            BlockEntity var10 = level.getBlockEntity(pos);
            if (var10 instanceof WalkerCoreBlockEntity) {
               WalkerCoreBlockEntity core = (WalkerCoreBlockEntity)var10;
               linkable.link(stack, core.walkerId());
               WalkerLink.markCalcifer(stack,core.isCalcifer());
               player.displayClientMessage(core.isCalcifer()?Component.translatable("aerowalker.link.calcifer"):linkable.linkedMessage(), true);
               level.playSound((Player)null, pos, SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 0.4F, 1.6F);
            }
         }

         return ItemInteractionResult.sidedSuccess(level.isClientSide);
      } else {
         return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
      }
   }

   protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {

  if(level.getBlockEntity(pos) instanceof WalkerCoreBlockEntity c){
   if(c.isAssembled())return InteractionResult.sidedSuccess(level.isClientSide);
   else if(level instanceof net.minecraft.server.level.ServerLevel server&&player instanceof net.minecraft.server.level.ServerPlayer sp&&!player.isShiftKeyDown()&&!aerowalker.engine.walker.WalkerAssemblyShow.pending(server,pos)&&aerowalker.legs.StandaloneLimb.requestCoreAssembly(sp,c,server))return InteractionResult.CONSUME;
  }


      if (level.isClientSide) {
         return InteractionResult.SUCCESS;
      } else {
         BlockEntity var7 = level.getBlockEntity(pos);
         if (var7 instanceof WalkerCoreBlockEntity) {
            WalkerCoreBlockEntity core = (WalkerCoreBlockEntity)var7;
            if (Sable.HELPER.getContaining(level, pos) == null) {
               ServerLevel var10000 = (ServerLevel)level;
               ServerPlayer var10002;
               if (player instanceof ServerPlayer) {
                  ServerPlayer sp = (ServerPlayer)player;
                  var10002 = sp;
               } else {
                  var10002 = null;
               }

               Component problem = WalkerAssemblyShow.begin(var10000, pos, var10002);
               if (problem != null) {
                  player.displayClientMessage(problem, false);
               }

               return InteractionResult.CONSUME;
            } else {
               if (core.isAssembled()) {
                  return InteractionResult.CONSUME;
               } else {
                  SubLevel var8 = Sable.HELPER.getContaining(level, pos);
                  if (var8 instanceof ServerSubLevel) {
                     ServerSubLevel hull = (ServerSubLevel)var8;
                     if (WalkerFold.splitNow(core, (ServerLevel)level, hull)) {
                        player.displayClientMessage(Component.translatable("aerowalker.assembly.split", new Object[]{core.legs.stream().filter((l) -> !l.arm).count()}), false);
                        return InteractionResult.CONSUME;
                     }
                  }

                  player.displayClientMessage(Component.translatable("aerowalker.assembly.already"), true);
               }

               return InteractionResult.CONSUME;
            }
         } else {
            return InteractionResult.PASS;
         }
      }
   }

   protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
      int i=switch(state.getValue(FACING)){case EAST->1;case SOUTH->2;case WEST->3;default->0;}; return AW_SHAPES[i];
   }

   protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
      return getShape(state,level,pos,context);
   }

   public Class<WalkerCoreBlockEntity> getBlockEntityClass() {
      return WalkerCoreBlockEntity.class;
   }

   public BlockEntityType<? extends WalkerCoreBlockEntity> getBlockEntityType() {
      return (BlockEntityType)ModContent.WALKER_CORE_BE.get();
   }

   static {
      FACING = SimpleFacingBlock.FACING;
   }

   protected void createBlockStateDefinition(StateDefinition.Builder var1) {
      super.createBlockStateDefinition(var1);
      PaintState.add(var1);
   }

 private static final double[][] AW_BOXES={{1,0,1,15,2,15},{2,2,3,14,14,15},{1,14,2,15,16,15},{3,3,1,5,13,3},{11,3,1,13,13,3},{5,3,1,11,5,3},{5,11,1,11,13,3},{5,5,2,11,6,3},{5,10,2,11,11,3},{5,6,2,6,10,3},{10,6,2,11,10,3}};
 private static final VoxelShape[] AW_SHAPES=new VoxelShape[4];
 static {for(int i=0;i<4;i++){VoxelShape s=Shapes.empty();for(double[] b:AW_BOXES){double x=b[0],y=b[1],z=b[2],X=b[3],Y=b[4],Z=b[5];for(int k=0;k<i;k++){double a=16-Z,A=16-z;z=x;Z=X;x=a;X=A;}s=Shapes.or(s,Block.box(x,y,z,X,Y,Z));}AW_SHAPES[i]=s.optimize();}}

}
