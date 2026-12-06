package aerowalker.engine.content;
import aerowalker.engine.ModContent;
import aerowalker.engine.WalkerAdvancements;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.*;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
public final class CalciferCoreBlock extends WalkerCoreBlock {
 public CalciferCoreBlock(Properties properties){super(properties);}
 @Override public boolean hasShaftTowards(LevelReader world,BlockPos pos,BlockState state,Direction face){return false;}
 @Override protected VoxelShape getShape(BlockState state,BlockGetter world,BlockPos pos,CollisionContext ctx){return box(0,0,0,16,7,16);}
 @Override protected VoxelShape getCollisionShape(BlockState state,BlockGetter world,BlockPos pos,CollisionContext ctx){return getShape(state,world,pos,ctx);}
 public static void feed(PlayerInteractEvent.RightClickBlock event){
  var level=event.getLevel();var pos=event.getPos();var player=event.getEntity();var stack=event.getItemStack();var state=level.getBlockState(pos);
  if(event.getHand()!=InteractionHand.MAIN_HAND||!stack.is(Items.EGG)||!state.is(Blocks.CAMPFIRE)||!state.getValue(CampfireBlock.LIT))return;
  if(!player.mayBuild()||!level.mayInteract(player,pos))return;
  event.setCanceled(true);event.setCancellationResult(InteractionResult.sidedSuccess(level.isClientSide));
  if(level.isClientSide)return;

  if(level.getBlockEntity(pos) instanceof net.minecraft.world.level.block.entity.CampfireBlockEntity fire && fire.getItems().stream().anyMatch(item->!item.isEmpty()))return;
  if(!level.setBlock(pos,ModContent.CALCIFER.get().defaultBlockState().setValue(FACING,state.getValue(CampfireBlock.FACING)),3))return;
  if(!player.getAbilities().instabuild)stack.shrink(1);
  level.playSound(null,pos,SoundEvents.BLAZE_SHOOT,SoundSource.BLOCKS,1f,1.15f);
  if(player instanceof ServerPlayer server)WalkerAdvancements.award(server,"calcifer");
 }
}
