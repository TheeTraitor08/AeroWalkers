package aerowalker.legs;

import dev.simulated_team.simulated.content.entities.honey_glue.HoneyGlueEntity;
import dev.simulated_team.simulated.service.SimConfigService;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.AABB;
import java.util.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import aerowalker.engine.content.LegJointBlock;
import aerowalker.engine.WalkersConfig;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.state.BlockState;
import aerowalker.engine.content.LegJointBlockEntity;
import aerowalker.engine.content.LegFootBlock;
import aerowalker.engine.walker.WalkerAssembler;
import net.minecraft.core.Direction;

public final class NativeHoneyGlue {
 private NativeHoneyGlue(){}
 public record Transfer(HoneyGlueEntity entity,AABB bounds){}


 public record Move(HoneyGlueEntity entity,AABB original,AABB destination,AABB remainder){}
 public static List<Move> captureMoves(ServerLevel level,Set<BlockPos> cells){
  if(cells.isEmpty())return List.of();
  var box=dev.ryanhcode.sable.companion.math.BoundingBox3i.from(cells).toAABB();
  var found=level.getEntitiesOfClass(HoneyGlueEntity.class,box.inflate(range()),HoneyGlueEntity::isAlive);
  List<Move> result=new ArrayList<>();
  for(var g:found){
   if(g.blockMin==null||g.blockMax==null)continue;
   AABB original=g.getBoundingBox(), moved=null, remaining=null;
   for(var p:cells)if(g.contains(p))moved=include(moved,p);
   if(moved==null)continue;


   boolean complete=true;
   for(var p:BlockPos.betweenClosed(g.blockMin,g.blockMax)){
    if(!g.contains(p)||cells.contains(p))continue;
    if(!level.hasChunkAt(p)){complete=false;break;}
    if(!level.getBlockState(p).isAir())remaining=include(remaining,p);
   }
   if(!complete){result.add(new Move(g,original,clip(moved,original),original));continue;}
   result.add(new Move(g,original,remaining==null?original:clip(moved,original),remaining==null?null:clip(remaining,original)));
  }
  return result;
 }
 private static AABB include(AABB bounds,BlockPos p){var block=new AABB(p);return bounds==null?block:bounds.minmax(block);}
 private static AABB clip(AABB a,AABB b){return new AABB(Math.max(a.minX,b.minX),Math.max(a.minY,b.minY),Math.max(a.minZ,b.minZ),Math.min(a.maxX,b.maxX),Math.min(a.maxY,b.maxY),Math.min(a.maxZ,b.maxZ));}
 public static void transferMoves(ServerLevel level,List<Move> captured,BlockPos offset){
  if(offset.equals(BlockPos.ZERO))return;
  for(var t:captured){
   AABB destination=t.destination.move(Vec3.atLowerCornerOf(offset));
   if(!ensure(level,destination))continue;
   if(t.entity.isAlive()&&same(t.entity.getBoundingBox(),t.original)){
    if(t.remainder==null)t.entity.discard();
    else if(!same(t.remainder,t.original))t.entity.setBoundsAndSync(t.remainder);
   }
  }
 }
 private static int range(){return Math.max(1,SimConfigService.INSTANCE.server().assembly.honeyGlueRange.get());}
 private static boolean ensure(ServerLevel level,AABB bounds){
  if(level.getEntitiesOfClass(HoneyGlueEntity.class,bounds.inflate(1),e->e.isAlive()&&same(e.getBoundingBox(),bounds)).size()>0)return true;
  var replacement=new HoneyGlueEntity(level,bounds);if(!level.addFreshEntity(replacement))return false;replacement.setBoundsAndSync(bounds);return true;
 }
 private static boolean same(AABB a,AABB b){return Math.abs(a.minX-b.minX)+Math.abs(a.minY-b.minY)+Math.abs(a.minZ-b.minZ)+Math.abs(a.maxX-b.maxX)+Math.abs(a.maxY-b.maxY)+Math.abs(a.maxZ-b.maxZ)<.001;}

 public static Set<BlockPos> movingTree(ServerLevel level,BlockPos root,BlockPos seed,BlockPos support){
  Set<BlockPos> seen=new LinkedHashSet<>();ArrayDeque<BlockPos> queue=new ArrayDeque<>();
  var parent=dev.ryanhcode.sable.Sable.HELPER.getContaining(level,root);
  int maxBlocks=WalkersConfig.maxBlocks();
  Map<BlockPos,List<HoneyGlueEntity>> cache=new HashMap<>();
  if(!level.hasChunkAt(seed)||!WalkerAssembler.canAssembleState(level.getBlockState(seed),!regions(level,seed).isEmpty()))return seen;
  queue.add(seed);seen.add(seed);
  while(!queue.isEmpty()){

   BlockPos a=queue.removeFirst();var sa=level.getBlockState(a);var ra=cache.computeIfAbsent(a,k->regions(level,k));
   for(Direction d:Direction.values()){
    BlockPos b=a.relative(d);if(b.equals(root)||b.equals(support)||seen.contains(b)||!level.hasChunkAt(b)||dev.ryanhcode.sable.Sable.HELPER.getContaining(level,b)!=parent)continue;
    var sb=level.getBlockState(b);if(!WalkerAssembler.canAssembleState(sb, !cache.computeIfAbsent(b,k->regions(level,k)).isEmpty()))continue;
    if(level.getBlockEntity(b) instanceof aerowalker.engine.content.WalkerCoreBlockEntity)continue;
    var rb=cache.computeIfAbsent(b,k->regions(level,k));
    boolean glued=ra.stream().anyMatch(g->!g.contains(support)&&rb.contains(g));
    boolean link=false;
    {

     if(sa.getBlock() instanceof LegJointBlock j)link=d==sa.getValue(LegJointBlock.FACING);
     if(sb.getBlock() instanceof LegJointBlock j){var facing=sb.getValue(LegJointBlock.FACING);var mount=level.getBlockEntity(b) instanceof LegJointBlockEntity be&&be.locked()!=null?be.locked():LegJointBlock.mountSide(level,b,facing);link|=d.getOpposite()==(mount==null?facing.getOpposite():mount);}
     if(sb.getBlock() instanceof LegFootBlock&&d==Direction.DOWN)link=true;
    }
    if(glued||link){if(seen.size()>=maxBlocks)return Set.of();seen.add(b);queue.addLast(b);}
   }
  }return seen;
 }

 public static List<Transfer> touching(ServerLevel level,Set<BlockPos> cells){
  if(cells.isEmpty())return List.of();
  var box=dev.ryanhcode.sable.companion.math.BoundingBox3i.from(cells).toAABB();
  return level.getEntitiesOfClass(HoneyGlueEntity.class,box.inflate(range()),g->g.isAlive()&&cells.stream().anyMatch(g::contains)).stream().map(g->new Transfer(g,g.getBoundingBox())).toList();
 }
 public static ListTag remember(List<Transfer> glue,BlockPos origin){ListTag out=new ListTag();for(var t:glue){var b=t.bounds.move(-origin.getX(),-origin.getY(),-origin.getZ());CompoundTag n=new CompoundTag();n.putDouble("x0",b.minX);n.putDouble("y0",b.minY);n.putDouble("z0",b.minZ);n.putDouble("x1",b.maxX);n.putDouble("y1",b.maxY);n.putDouble("z1",b.maxZ);out.add(n);}return out;}
 public static void restore(ServerLevel level,ListTag list,BlockPos origin){for(int i=0;i<list.size();i++){var n=list.getCompound(i);var b=new AABB(n.getDouble("x0"),n.getDouble("y0"),n.getDouble("z0"),n.getDouble("x1"),n.getDouble("y1"),n.getDouble("z1")).move(origin.getX(),origin.getY(),origin.getZ());ensure(level,b);}}
 public static List<HoneyGlueEntity> regions(Level level,BlockPos pos){

  int range=Math.max(1,SimConfigService.INSTANCE.server().assembly.honeyGlueRange.get());
  return level.getEntitiesOfClass(HoneyGlueEntity.class,new AABB(pos).inflate(range),e->e.isAlive()&&e.contains(pos));
 }
 public static List<HoneyGlueEntity> limbRegions(Level level,BlockPos joint,BlockPos seed){return regions(level,seed).stream().filter(e->!e.contains(joint)).toList();}
 public static boolean hasLimb(Level level,BlockPos joint,BlockPos seed){return !regions(level,seed).isEmpty();}
 public static Set<UUID> membership(Level level,BlockPos pos){Set<UUID> ids=new HashSet<>();for(var e:regions(level,pos))ids.add(e.getUUID());return ids;}

 public static boolean assemblyJoin(Level level,BlockPos a,Direction d,BlockPos b,Set<UUID> ra,Set<UUID> rb){
  return safeAssemblyJoin(level,a,d,b,ra,rb,false);
 }
 public static boolean nativePart(BlockState state){return BuiltInRegistries.BLOCK.getKey(state.getBlock()).getNamespace().equals("aerowalker");}
 private static boolean mountedOn(Level level,BlockPos pos,BlockState state,Direction side){
  if(!(state.getBlock() instanceof LegJointBlock))return false;
  Direction facing=state.getValue(LegJointBlock.FACING);
  if(side==facing)return false;
  Direction mount=null;
  if(level.getBlockEntity(pos) instanceof LegJointBlockEntity joint)mount=joint.mount();
  if(mount==null||mount==facing)mount=LegJointBlock.mountSide(level,pos,facing);
  return mount==side;
 }
 public static boolean safeAssemblyJoin(Level level,BlockPos a,Direction d,BlockPos b,Set<UUID> ra,Set<UUID> rb,boolean strict){
  if(!Collections.disjoint(ra,rb))return true;
  var sa=level.getBlockState(a);var sb=level.getBlockState(b);
  boolean footA=sa.getBlock() instanceof LegFootBlock,footB=sb.getBlock() instanceof LegFootBlock;
  boolean belowFoot=footA&&!footB&&d==Direction.DOWN||footB&&!footA&&d==Direction.UP;
  boolean aboveFoot=footA&&!footB&&d==Direction.UP||footB&&!footA&&d==Direction.DOWN;
  return AssemblyAttachmentPolicy.permitsWithMode(strict,false,nativePart(sa),nativePart(sb),!ra.isEmpty(),!rb.isEmpty(),
    sa.getBlock() instanceof LegJointBlock,sb.getBlock() instanceof LegJointBlock,
    mountedOn(level,a,sa,d),mountedOn(level,b,sb,d.getOpposite()),belowFoot,aboveFoot);
 }
 public static boolean compatible(Set<UUID> a,Set<UUID> b){return a.isEmpty()&&b.isEmpty()||!Collections.disjoint(a,b);}
 public static boolean joins(Level level,BlockPos a,BlockPos b){return compatible(membership(level,a),membership(level,b));}
}
