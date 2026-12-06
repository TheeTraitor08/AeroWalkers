package aerowalker.legs;
import aerowalker.engine.content.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;

public final class LimbTuningItem extends Item {
 public LimbTuningItem(Properties p){super(p);}
 @Override public InteractionResult useOn(UseOnContext ctx){
  var level=ctx.getLevel();var be=level.getBlockEntity(ctx.getClickedPos());var player=ctx.getPlayer();
  if(player==null||!TuningPackets.target(be))return InteractionResult.PASS;
  if(level.isClientSide)return InteractionResult.SUCCESS;
  if(player instanceof ServerPlayer sp&&TuningPackets.allowed(sp,ctx.getClickedPos())){TuningPackets.open(sp,be);return InteractionResult.CONSUME;}
  return InteractionResult.FAIL;
 }
}
