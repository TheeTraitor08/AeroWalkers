package aerowalker.engine.content;
import aerowalker.JetOrientation;
import aerowalker.FuelColors;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.Mirror;


import aerowalker.paint.PaintState;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.Property;

public class JetFootBlock extends LegFootBlock {
   public static final BooleanProperty LIT;

   public JetFootBlock(BlockBehaviour.Properties properties) {
      super(properties, LegFootBlock.Kind.JET);
      this.registerDefaultState((BlockState)((BlockState)this.stateDefinition.any()).setValue(LIT, false));

      registerDefaultState(defaultBlockState().setValue(JetOrientation.NOZZLE,Direction.DOWN));
   }

   protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
      builder.add(new Property[]{LIT,FuelColors.FLAME,JetOrientation.NOZZLE});
      PaintState.add(builder);
   }

   static {
      LIT = BlockStateProperties.LIT;
   }

 @Override public BlockState getStateForPlacement(BlockPlaceContext context){return defaultBlockState().setValue(JetOrientation.NOZZLE,context.getClickedFace());}
 @Override public BlockState getRotatedBlockState(BlockState state,Direction face){return state.setValue(JetOrientation.NOZZLE,aw$rotate(JetOrientation.direction(state),face.getAxis()));}
 private static Direction aw$rotate(Direction d,Direction.Axis a){
  if(d.getAxis()==a)return d;
  return switch(a){
   case Y -> d.getClockWise();
   case X -> switch(d){case NORTH -> Direction.DOWN;case DOWN -> Direction.SOUTH;case SOUTH -> Direction.UP;default -> Direction.NORTH;};
   case Z -> switch(d){case EAST -> Direction.DOWN;case DOWN -> Direction.WEST;case WEST -> Direction.UP;default -> Direction.EAST;};
  };
 }
 @Override protected net.minecraft.world.phys.shapes.VoxelShape getShape(BlockState state,net.minecraft.world.level.BlockGetter level,net.minecraft.core.BlockPos pos,net.minecraft.world.phys.shapes.CollisionContext ctx){
  var original=super.getShape(state,level,pos,ctx);var dir=JetOrientation.direction(state);if(dir==Direction.DOWN)return original;
  var q=JetOrientation.rotation(dir);
  var out=net.minecraft.world.phys.shapes.Shapes.empty();for(var b:original.toAabbs()){
   double x=2,y=2,z=2,X=-1,Y=-1,Z=-1;
   for(double a:new double[]{b.minX,b.maxX})for(double d:new double[]{b.minY,b.maxY})for(double e:new double[]{b.minZ,b.maxZ}){var v=q.transform(new org.joml.Vector3d(a-.5,d-.5,e-.5)).add(.5,.5,.5);x=Math.min(x,v.x);y=Math.min(y,v.y);z=Math.min(z,v.z);X=Math.max(X,v.x);Y=Math.max(Y,v.y);Z=Math.max(Z,v.z);}
   out=net.minecraft.world.phys.shapes.Shapes.or(out,net.minecraft.world.phys.shapes.Shapes.box(x,y,z,X,Y,Z));}
  return out;
 }
 @Override public BlockState rotate(BlockState state,Rotation r){return state.setValue(JetOrientation.NOZZLE,r.rotate(JetOrientation.direction(state)));}
 @Override public BlockState mirror(BlockState state,Mirror m){return state.setValue(JetOrientation.NOZZLE,m.mirror(JetOrientation.direction(state)));}

}
