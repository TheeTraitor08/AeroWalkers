package aerowalker.paint;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.item.DyeItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.InteractionResult;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
public final class PaintState {
 public static final IntegerProperty COLOR=IntegerProperty.create("paint",0,Palette.SIZE-1);
 public static void add(StateDefinition.Builder<Block,BlockState> b){b.add(COLOR);}
 public static int index(BlockState state){return state!=null&&state.hasProperty(COLOR)?state.getValue(COLOR):0;}
 public static boolean allowed(BlockState state){if(state==null)return false;String path=net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath();return !java.util.Set.of("transformer","coal_generator","sequenced_animator","redstone_walker_controller","fe_connector").contains(path);}
 public static int color(BlockState state){return allowed(state)?Palette.rgb(index(state)):0xffffff;}
 public static void use(PlayerInteractEvent.RightClickBlock event){var stack=event.getItemStack();if(!(stack.getItem() instanceof DyeItem)&&!(stack.getItem() instanceof PaintScraper))return;var level=event.getLevel();var pos=event.getPos();var state=level.getBlockState(pos);if(!state.hasProperty(COLOR)||!allowed(state))return;var p=event.getEntity();if(!p.mayBuild()||!level.mayInteract(p,pos))return;event.setCanceled(true);event.setCancellationResult(InteractionResult.SUCCESS);if(!level.isClientSide){int old=index(state),next=stack.getItem() instanceof DyeItem dye?Palette.mix(old,dye.getDyeColor().getId()):0;if(old!=next&&level.setBlock(pos,state.setValue(COLOR,next),3)&&stack.getItem() instanceof DyeItem&&!p.getAbilities().instabuild)stack.shrink(1);}}
}
