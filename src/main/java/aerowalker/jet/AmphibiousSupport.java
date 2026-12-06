package aerowalker.jet;
import aerowalker.WaterJetBlock;
import net.minecraft.world.level.block.entity.BlockEntity;

public class AmphibiousSupport {
 public static final ThreadLocal<Boolean> FLIGHT_PROBE=new ThreadLocal<>();
 public AmphibiousSupport(){}
 public static boolean isWaterproof(BlockEntity be){return be!=null&&be.getBlockState().getBlock() instanceof WaterJetBlock;}
}
