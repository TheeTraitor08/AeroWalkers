package aerowalker.paint;
import net.minecraft.world.item.*;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ClickAction;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.entity.SlotAccess;
import net.minecraft.world.level.Level;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.component.BlockItemStateProperties;
import java.util.HashMap;
import java.util.Map;
public final class PaintScraper extends Item {
 public PaintScraper(Properties p){super(p);}
 @Override public boolean hasCraftingRemainingItem(ItemStack stack){return true;}
 @Override public ItemStack getCraftingRemainingItem(ItemStack stack){return stack.copyWithCount(1);}
 private static boolean painted(ItemStack stack){if(!(stack.getItem() instanceof BlockItem item)||!item.getBlock().defaultBlockState().hasProperty(PaintState.COLOR))return false;var s=stack.get(DataComponents.BLOCK_STATE);return s!=null&&!s.properties().getOrDefault("paint","0").equals("0");}
 private static boolean strip(ItemStack stack){if(!painted(stack))return false;var state=stack.get(DataComponents.BLOCK_STATE);var props=new HashMap<String,String>(state.properties());props.remove("paint");if(props.isEmpty())stack.remove(DataComponents.BLOCK_STATE);else stack.set(DataComponents.BLOCK_STATE,new BlockItemStateProperties(Map.copyOf(props)));return true;}
 @Override public InteractionResultHolder<ItemStack> use(Level level,Player player,InteractionHand hand){var tool=player.getItemInHand(hand);var other=player.getItemInHand(hand==InteractionHand.MAIN_HAND?InteractionHand.OFF_HAND:InteractionHand.MAIN_HAND);if(!painted(other))return InteractionResultHolder.pass(tool);if(!level.isClientSide)strip(other);return InteractionResultHolder.sidedSuccess(tool,level.isClientSide);}
 @Override public boolean overrideStackedOnOther(ItemStack tool,Slot slot,ClickAction action,Player player){if(action!=ClickAction.SECONDARY||!slot.mayPickup(player)||!slot.mayPlace(slot.getItem()))return false;if(!strip(slot.getItem()))return false;slot.setChanged();return true;}
 @Override public boolean overrideOtherStackedOnMe(ItemStack tool,ItemStack other,Slot slot,ClickAction action,Player player,SlotAccess access){return action==ClickAction.SECONDARY&&slot.mayPickup(player)&&strip(other);}
}
