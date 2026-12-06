package aerowalker.animation;
import aerowalker.engine.content.LegJointBlockEntity;
import aerowalker.ControlsMod;
import dev.ryanhcode.sable.Sable;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import java.util.UUID;
public final class SequencedAnimatorItem extends BlockItem {
 public SequencedAnimatorItem(Block b,Properties p){super(b,p);}
 public static UUID[] readLinks(CompoundTag t){UUID[] ids=new UUID[4];for(int i=0;i<4;i++)if(t.hasUUID("arm"+i))ids[i]=t.getUUID("arm"+i);return ids;}
 public static CompoundTag writeLinks(UUID[] ids){var t=new CompoundTag();for(int i=0;i<Math.min(4,ids.length);i++)if(ids[i]!=null)t.putUUID("arm"+i,ids[i]);return t;}
 public static UUID[] links(ItemStack s){return readLinks(s.getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY).copyTag().getCompound(SequencedAnimatorEntity.LINKS));}
 public static void onUse(PlayerInteractEvent.RightClickBlock event){
  var stack=event.getItemStack();if(!stack.is(ControlsMod.ANIMATOR_ITEM.get()))return;
  var be=event.getLevel().getBlockEntity(event.getPos());if(!(be instanceof LegJointBlockEntity j)||!ArmAnimations.armJoint(j))return;
  event.setCanceled(true);event.setCancellationResult(InteractionResult.SUCCESS);
  if(!(event.getEntity() instanceof ServerPlayer p)||!p.mayBuild()||!p.level().mayInteract(p,event.getPos())||Sable.HELPER.distanceSquaredWithSubLevels(p.level(),p.position(),Vec3.atCenterOf(event.getPos()))>100)return;
  UUID id=ArmAnimations.id(j,true);UUID[] ids=links(stack);int existing=-1,free=-1;for(int i=0;i<4;i++){if(id.equals(ids[i]))existing=i;if(ids[i]==null&&free<0)free=i;}
  if(existing>=0){if(!p.isShiftKeyDown()){p.displayClientMessage(Component.literal("Already linked as Arm "+(existing+1)+"; sneak-click to unlink"),true);return;}for(int i=existing;i<3;i++)ids[i]=ids[i+1];ids[3]=null;}
  else if(free>=0&&!p.isShiftKeyDown())ids[free]=id;else{p.displayClientMessage(Component.literal("Four links maximum; sneak-click a linked joint to remove it"),true);return;}
  var data=stack.getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY).copyTag();data.put(SequencedAnimatorEntity.LINKS,writeLinks(ids));stack.set(DataComponents.CUSTOM_DATA,CustomData.of(data));
  p.displayClientMessage(Component.literal(existing>=0?"Removed Arm "+(existing+1):"Linked Arm "+(free+1)),true);
 }
}
