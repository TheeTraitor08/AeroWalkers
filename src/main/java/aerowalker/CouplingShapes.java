package aerowalker;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.shapes.*;
public final class CouplingShapes {
 private static final double[][] WINCH={{4,0,0,12,3,16},{4,4,13,12,12,15},{4,4,1,12,12,3},{12,2,0,14,14,3},{2,2,0,4,14,3},{4,12,0,12,14,3},{4,2,0,12,4,3},{12,2,13,14,14,16},{4,12,13,12,14,16},{2,2,13,4,14,16},{4,2,13,12,4,16},{6,6,0,10,10,16},{3,3,3,13,13,13},{4,13,4,5.5,15,12},{10.5,13,4,12,15,12},{5.5,13,4,10.5,15,5.5},{5.5,13,10.5,10.5,15,12}};
 private static final double[][] CONNECTOR={{2,0,2,14,1,14},{10,0,3,13,3,13},{3,0,3,6,3,13},{3,3,6,6,11.5,10},{6,9.5,6,10,11.5,10},{10,3,6,13,11.5,10}};
 public static VoxelShape shape(boolean winch,Direction facing){ VoxelShape out=Shapes.empty(); for(double[] b:winch?WINCH:CONNECTOR){double[] a=point(b[0],b[1],b[2],facing),c=point(b[3],b[4],b[5],facing);out=Shapes.or(out,Block.box(Math.min(a[0],c[0]),Math.min(a[1],c[1]),Math.min(a[2],c[2]),Math.max(a[0],c[0]),Math.max(a[1],c[1]),Math.max(a[2],c[2])));}return out.optimize(); }
 private static double[] point(double x,double y,double z,Direction f){return switch(f){case UP->new double[]{x,y,z};case DOWN->new double[]{x,16-y,16-z};case NORTH->new double[]{x,z,16-y};case SOUTH->new double[]{16-x,z,y};case EAST->new double[]{y,z,x};case WEST->new double[]{16-y,z,16-x};};}
}
