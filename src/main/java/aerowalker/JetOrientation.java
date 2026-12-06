package aerowalker;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.Vec3;
public final class JetOrientation {
 public static final DirectionProperty NOZZLE=DirectionProperty.create("nozzle");
 public static Direction direction(BlockState s){return s.getOptionalValue(NOZZLE).orElse(Direction.DOWN);}
 public static Vec3 vector(BlockState s){return Vec3.atLowerCornerOf(direction(s).getNormal());}
 public static org.joml.Quaterniond rotation(Direction d){
  int x=switch(d){case DOWN->0;case UP->180;default->270;};
  int y=switch(d){case EAST->90;case SOUTH->180;case WEST->270;default->0;};
  return new org.joml.Quaterniond().rotateY(Math.toRadians(-y)).rotateX(Math.toRadians(-x));
 }
}
