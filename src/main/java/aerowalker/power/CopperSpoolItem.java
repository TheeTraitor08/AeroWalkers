package aerowalker.power;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

public final class CopperSpoolItem extends Item {
 public CopperSpoolItem(Properties p){super(p);}
 @Override public boolean isFoil(ItemStack stack){return stack.getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY).copyTag().hasUUID("Selected")||super.isFoil(stack);}
 @Override public void inventoryTick(ItemStack stack,Level level,net.minecraft.world.entity.Entity entity,int slot,boolean selected){
  if(!level.isClientSide&&entity instanceof Player player&&!selected&&player.getOffhandItem()!=stack)clear(stack);
 }
 @Override public net.minecraft.world.InteractionResultHolder<ItemStack> use(Level level,Player player,net.minecraft.world.InteractionHand hand){
  ItemStack stack=player.getItemInHand(hand);if(stack.getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY).copyTag().hasUUID("Selected")){if(!level.isClientSide)clear(stack);return net.minecraft.world.InteractionResultHolder.sidedSuccess(stack,level.isClientSide);}return super.use(level,player,hand);
 }
 private static void clear(ItemStack stack){var tag=stack.getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY).copyTag();if(tag.hasUUID("Selected")){tag.remove("Selected");tag.remove("Dimension");stack.set(DataComponents.CUSTOM_DATA,CustomData.of(tag));}}

 public static void onUse(PlayerInteractEvent.RightClickBlock e){if(e.getItemStack().getItem() instanceof CopperSpoolItem spool&&e.getLevel().getBlockEntity(e.getPos()) instanceof PowerNodeEntity n&&n.kind()==PowerNodeBlock.Kind.CONNECTOR){e.setCanceled(true);e.setCancellationResult(spool.connect(e.getLevel(),e.getPos(),e.getEntity(),e.getItemStack()));}}
 @Override public InteractionResult useOn(UseOnContext ctx){return connect(ctx.getLevel(),ctx.getClickedPos(),ctx.getPlayer(),ctx.getItemInHand());}
 public InteractionResult connect(Level l,BlockPos pos,Player player,ItemStack stack){if(player==null||!(l.getBlockEntity(pos) instanceof PowerNodeEntity node)||node.kind()!=PowerNodeBlock.Kind.CONNECTOR)return InteractionResult.PASS;
  if(l.isClientSide)return InteractionResult.SUCCESS;if(!player.mayBuild()||!l.mayInteract(player,pos))return InteractionResult.FAIL;
  var tag=stack.getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY).copyTag();String dim=l.dimension().location().toString();node.ensureId();
  if(player.isShiftKeyDown()){if(!tag.hasUUID("Selected"))node.unlinkAll();tag.remove("Selected");tag.remove("Dimension");player.displayClientMessage(Component.literal("Selection cleared"),true);}
  else if(!tag.hasUUID("Selected")||!dim.equals(tag.getString("Dimension"))){tag.putUUID("Selected",node.id());tag.putString("Dimension",dim);player.displayClientMessage(Component.literal("Connector selected. Right-click another connector."),true);}
  else {var source=PowerNodeEntity.find(l,tag.getUUID("Selected"));if(source==null||source==node){tag.remove("Selected");tag.remove("Dimension");stack.set(DataComponents.CUSTOM_DATA,CustomData.of(tag));player.displayClientMessage(Component.literal("Selection cleared. Select a source again."),true);return InteractionResult.CONSUME;}
   if(!l.mayInteract(player,source.getBlockPos())||source.worldTerminal().distanceToSqr(node.worldTerminal())>PowerNodeEntity.WIRE_RANGE*PowerNodeEntity.WIRE_RANGE){player.displayClientMessage(Component.literal("Invalid destination (maximum 12 blocks)."),true);return InteractionResult.FAIL;}
   if(source.links().contains(node.id())||node.links().contains(source.id())){tag.remove("Selected");tag.remove("Dimension");stack.set(DataComponents.CUSTOM_DATA,CustomData.of(tag));return InteractionResult.CONSUME;}
   source.link(node.id());node.link(source.id());tag.remove("Selected");tag.remove("Dimension");player.displayClientMessage(Component.literal("FE wire connected"),true);stack.set(DataComponents.CUSTOM_DATA,CustomData.EMPTY);if(!player.getAbilities().instabuild)stack.shrink(1);return InteractionResult.CONSUME;}
  stack.set(DataComponents.CUSTOM_DATA,CustomData.of(tag));return InteractionResult.CONSUME;
 }
}
