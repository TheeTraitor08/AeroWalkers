package aerowalker.client;
import aerowalker.paint.*;
import net.minecraft.world.level.block.entity.BlockEntity;
public final class PaintRender {
 private static final ThreadLocal<Integer> CURRENT=ThreadLocal.withInitial(()->0xffffff);
 public static void begin(BlockEntity be){var state=be.getBlockState();var level=be.getLevel();if(level!=null){var live=level.getBlockState(be.getBlockPos());if(live.getBlock()==state.getBlock()&&live.hasProperty(PaintState.COLOR))state=live;}CURRENT.set(PaintState.color(state));}
 public static void end(){CURRENT.remove();}
 public static float r(){return (CURRENT.get()>>16&255)/255f;}
 public static float g(){return (CURRENT.get()>>8&255)/255f;}
 public static float b(){return (CURRENT.get()&255)/255f;}
}
