package aerowalker.power;
import aerowalker.ControlsMod;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.block.state.properties.*;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.*;

public final class PowerNodeBlock extends Block implements EntityBlock {
 public enum Kind { GENERATOR, TRANSFORMER, CONNECTOR }
 public static final DirectionProperty FACING=BlockStateProperties.FACING;
 public static final BooleanProperty LIT=BlockStateProperties.LIT;
 public final Kind kind;
 public PowerNodeBlock(Kind kind,Properties p){super(p);this.kind=kind;registerDefaultState(defaultBlockState().setValue(FACING,Direction.UP).setValue(LIT,false));}
 @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> b){b.add(FACING,LIT);}
 @Override public BlockState getStateForPlacement(BlockPlaceContext c){var state=defaultBlockState().setValue(FACING,kind==Kind.CONNECTOR?c.getClickedFace():kind==Kind.GENERATOR?c.getHorizontalDirection().getOpposite():Direction.UP);return canSurvive(state,c.getLevel(),c.getClickedPos())?state:null;}
 @Override protected VoxelShape getShape(BlockState s,BlockGetter l,BlockPos p,CollisionContext c){if(kind!=Kind.CONNECTOR)return Shapes.block();return switch(s.getValue(FACING)){case UP->box(6,0,6,10,7,10);case DOWN->box(6,9,6,10,16,10);case NORTH->box(6,6,9,10,10,16);case SOUTH->box(6,6,0,10,10,7);case EAST->box(0,6,6,7,10,10);case WEST->box(9,6,6,16,10,10);};}
 @Override protected boolean canSurvive(BlockState state,LevelReader level,BlockPos pos){if(kind!=Kind.CONNECTOR)return true;BlockPos support=pos.relative(state.getValue(FACING).getOpposite());return !level.getBlockState(support).isAir()&&!(level.getBlockState(support).getBlock() instanceof PowerNodeBlock node&&node.kind==Kind.CONNECTOR);}
 @Override protected BlockState updateShape(BlockState state,Direction dir,BlockState neighbor,LevelAccessor level,BlockPos pos,BlockPos neighborPos){if(kind==Kind.CONNECTOR&&dir==state.getValue(FACING).getOpposite()&&!canSurvive(state,level,pos))return Blocks.AIR.defaultBlockState();return super.updateShape(state,dir,neighbor,level,pos,neighborPos);}
 @Override public BlockEntity newBlockEntity(BlockPos p,BlockState s){return new PowerNodeEntity(p,s);}
 @Override public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level l,BlockState s,BlockEntityType<T> t){return t==ControlsMod.POWER_BE.get()?(level,pos,state,be)->((PowerNodeEntity)be).tick():null;}

 public static void onFuelUse(net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.RightClickBlock event){
  var l=event.getLevel();var pos=event.getPos();var stack=event.getItemStack();var player=event.getEntity();
  if(!(l.getBlockState(pos).getBlock() instanceof PowerNodeBlock b)||b.kind!=Kind.GENERATOR)return;
  if(event.getHand()!=InteractionHand.MAIN_HAND||stack.getItem() instanceof com.simibubi.create.content.equipment.wrench.WrenchItem)return;
  if(stack.isEmpty()){
   event.setCanceled(true);event.setCancellationResult(InteractionResult.sidedSuccess(l.isClientSide));
   if(!l.isClientSide&&l.getBlockEntity(pos) instanceof PowerNodeEntity e&&e.canUse(player)&&player.mayBuild()&&l.mayInteract(player,pos)){
    ItemStack collected=e.takeStored(player.isShiftKeyDown());if(collected.isEmpty()&&player.isShiftKeyDown())collected=e.takeStored(false);
    if(!collected.isEmpty())player.getInventory().placeItemBackInInventory(collected);
   }return;
  }
  if(PowerNodeEntity.fuelTicks(stack)<=0)return;
  event.setCanceled(true);event.setCancellationResult(l.isClientSide?InteractionResult.SUCCESS:InteractionResult.CONSUME);
  if(!l.isClientSide&&l.getBlockEntity(pos) instanceof PowerNodeEntity e&&e.canUse(player)&&player.mayBuild()&&l.mayInteract(player,pos)){
   int n=e.insertFuel(stack,player.isShiftKeyDown()?stack.getCount():1);
   if(n>0&&!player.getAbilities().instabuild)stack.shrink(n);
   if(n==0)player.displayClientMessage(Component.literal("Fuel queue full or contains a different fuel."),true);
  }
 }
 @Override protected ItemInteractionResult useItemOn(ItemStack stack,BlockState s,Level l,BlockPos pos,Player player,InteractionHand hand,BlockHitResult hit){
  if(stack.getItem() instanceof com.simibubi.create.content.equipment.wrench.WrenchItem)return ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION;
  if(kind==Kind.CONNECTOR&&stack.getItem() instanceof CopperSpoolItem spool){spool.connect(l,pos,player,stack);return ItemInteractionResult.sidedSuccess(l.isClientSide);}
  return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
 }
 @Override protected InteractionResult useWithoutItem(BlockState s,Level l,BlockPos p,Player player,BlockHitResult hit){
  if(!l.isClientSide&&l.getBlockEntity(p) instanceof PowerNodeEntity e){if(kind==Kind.GENERATOR){if(e.canUse(player)&&player.mayBuild()&&l.mayInteract(player,p)){
     ItemStack collected=e.takeStored(player.isShiftKeyDown());if(!collected.isEmpty())player.getInventory().placeItemBackInInventory(collected);
    }}
   else if(kind==Kind.CONNECTOR){player.displayClientMessage(Component.literal("FE Connector: "+e.links().size()+" wire(s)"),true);}}
  return InteractionResult.sidedSuccess(l.isClientSide);
 }
 @Override protected void onRemove(BlockState state,Level l,BlockPos pos,BlockState next,boolean moving){if(kind==Kind.CONNECTOR&&!state.is(next.getBlock())&&!moving&&!l.isClientSide&&l.getBlockEntity(pos) instanceof PowerNodeEntity connector)connector.unlinkAll();if(kind==Kind.GENERATOR&&!state.is(next.getBlock())&&!moving&&!l.isClientSide&&l.getBlockEntity(pos) instanceof PowerNodeEntity e){net.minecraft.world.Containers.dropItemStack(l,pos.getX()+.5,pos.getY()+.5,pos.getZ()+.5,e.queuedFuel());net.minecraft.world.Containers.dropItemStack(l,pos.getX()+.5,pos.getY()+.5,pos.getZ()+.5,e.byproducts());}super.onRemove(state,l,pos,next,moving);}
}
