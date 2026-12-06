package aerowalker.legs;
import aerowalker.engine.content.LegJointBlock;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;

public final class JointPlacement {
 public static Direction facing(LegJointBlock joint,BlockPlaceContext c){
  if(c.getPlayer()==null||c.getPlayer().isShiftKeyDown()||joint instanceof DynamicOffsetterBlock)return c.getClickedFace();
  return c.getNearestLookingDirection().getOpposite();
 }
}
