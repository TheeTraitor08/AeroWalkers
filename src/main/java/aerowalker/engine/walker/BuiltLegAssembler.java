package aerowalker.engine.walker;

import aerowalker.engine.WalkerEngine;
import aerowalker.engine.WalkersConfig;
import aerowalker.legs.NativeHoneyGlue;
import aerowalker.engine.content.LegFootBlock;
import aerowalker.engine.content.LegJointBlock;
import aerowalker.engine.content.LegJointBlockEntity;
import aerowalker.engine.content.LimbMode;
import aerowalker.engine.content.WalkerCoreBlock;
import aerowalker.engine.content.WalkerCoreBlockEntity;
import aerowalker.legs.HingeOrientation;
import aerowalker.legs.JointClassification;
import aerowalker.legs.OffsetterSettings;
import dev.ryanhcode.sable.api.SubLevelAssemblyHelper;
import dev.ryanhcode.sable.api.sublevel.ServerSubLevelContainer;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.companion.math.BoundingBox3i;
import dev.ryanhcode.sable.companion.math.BoundingBox3ic;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.SubLevel;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.core.Direction.Axis;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;

public final class BuiltLegAssembler {
   private static final AtomicInteger EDITS = new AtomicInteger();

   private BuiltLegAssembler() {
   }

   public static void markEdited() {
      EDITS.incrementAndGet();
   }

   public static int edits() {
      return EDITS.get();
   }

   private static boolean lockedOut(View view, BlockPos from, BlockState fs, Direction d, BlockPos to, BlockState ts) {
      if (fs.getBlock() instanceof LegJointBlock) {
         Direction lock = view.lock(from);
         if (lock != null && d != lock && d != fs.getValue(LegJointBlock.FACING)) {
            return true;
         }
      }

      if (!(ts.getBlock() instanceof LegJointBlock)) {
         return false;
      } else {
         Direction lock = view.lock(to);
         return lock != null && d.getOpposite() != lock && d.getOpposite() != ts.getValue(LegJointBlock.FACING);
      }
   }

   private static @Nullable Plan analyse(View view, BlockPos corePos, Direction facing) {
      try {
         return analyseBounded(view, corePos, facing, new AssemblyBudget(WalkersConfig.maxBlocks(), WalkersConfig.maxLimbs(), WalkersConfig.maxJoints()));
      } catch (AssemblyBudget.Rejected e) {
         return new Plan(Set.of(), List.of(), e.getMessage());
      }
   }

   private static Plan analyseBounded(View view, BlockPos corePos, Direction facing, AssemblyBudget budget) {
      Set<BlockPos> hull = gather(view, corePos, Set.of(), budget);
      if (hull == null) {
         return null;
      } else {
         Set<BlockPos> used = new HashSet<>(hull);
         List<ChainInfo> chains = new ArrayList<>();

         List<BlockPos> rootJoints = roots(view, hull);
         for(BlockPos root : rootJoints) {
            boolean shared=false;
            for(ChainInfo existing:chains){
               JointInfo first=existing.joints.getFirst();
               if(existing.segments.getFirst().contains(root.relative(view.state(root).getValue(LegJointBlock.FACING)))&&parallel(view,first.pos,root)){shared=true;break;}
            }
            if(shared)continue;
            budget.limbs(chains.size()+1);
            ChainInfo chain = walkChain(view, root, used, budget);
            if (chain == null) throw new AssemblyBudget.Rejected("A limb shares blocks with another limb or has no moving segment. Separate the limbs with Honey Glue.");
            chains.add(chain);
         }

          
         for(ChainInfo chain:chains)for(JointInfo joint:chain.joints){
            Set<BlockPos> parent=joint.parentSet<0?hull:chain.segments.get(joint.parentSet);
            Set<BlockPos> child=chain.segments.get(joint.childSet);
            Axis row=null;
            for(BlockPos cell:parent)if(parallel(view,joint.pos,cell)&&child.contains(cell.relative(joint.facing))){
               Axis axis=cell.getX()!=joint.pos.getX()?Axis.X:cell.getY()!=joint.pos.getY()?Axis.Y:Axis.Z;
               if(row!=null&&row!=axis)throw new AssemblyBudget.Rejected("Reinforcing hinges must form one shared axle, not a two-axis grid.");
               row=axis;
            }
         }
         Vec3 fwd = Vec3.atLowerCornerOf(facing.getNormal());
         Vec3 right = Vec3.atLowerCornerOf(facing.getClockWise().getNormal());
         double cx = (double)0.0F;
         double cz = (double)0.0F;

         for(ChainInfo c : chains) {
            cx += (double)((JointInfo)c.joints.get(0)).pos.getX() + (double)0.5F;
            cz += (double)((JointInfo)c.joints.get(0)).pos.getZ() + (double)0.5F;
         }

         cx /= (double)Math.max(1, chains.size());
         cz /= (double)Math.max(1, chains.size());
         boolean anyFooted = chains.stream().anyMatch(ChainInfo::footed);
         List<Planned> planned = new ArrayList<>();

         for(ChainInfo c : chains) {
            boolean arm = c.armed || !c.footed && anyFooted;
            JointInfo root = (JointInfo)c.joints.get(0);
            boolean swivel = c.joints.stream().anyMatch(JointInfo::swivel);
            Vec3 builtReach = new Vec3(c.foot.x - ((double)root.pos.getX() + (double)0.5F), (double)0.0F, c.foot.z - ((double)root.pos.getZ() + (double)0.5F));
            boolean hanging = builtReach.lengthSqr() <= (double)0.25F && root.facing == Direction.DOWN;
            Vec3 out;
            if (swivel && hanging) {
               out = fwd;
            } else if (builtReach.lengthSqr() > (double)0.25F) {
               out = builtReach.normalize();
            } else if (root.facing.getAxis().isHorizontal()) {
               out = Vec3.atLowerCornerOf(root.facing.getNormal());
            } else {
               out = new Vec3((double)root.pos.getX() + (double)0.5F - cx, (double)0.0F, (double)root.pos.getZ() + (double)0.5F - cz);
               out = out.lengthSqr() < 0.09 ? right : out.normalize();
            }

            for(JointInfo j : c.joints) {
               if (j.swivel && j.facing.getAxis() == Axis.Y) {
                  double turn = j.offset * (double)j.facing.getStepY();
                  out = new Vec3(out.x * Math.cos(turn) + out.z * Math.sin(turn), (double)0.0F, -out.x * Math.sin(turn) + out.z * Math.cos(turn));
                  break;
               }
            }

            Vec3 plane = !arm && (swivel || root.facing != Direction.DOWN) ? out : fwd;
            Vec3 axis = (new Vec3((double)0.0F, (double)1.0F, (double)0.0F)).cross(plane).normalize();
            double dx = (double)root.pos.getX() + (double)0.5F - cx;
            double dz = (double)root.pos.getZ() + (double)0.5F - cz;
            planned.add(new Planned(c, axis, Math.atan2(-plane.z, plane.x), dx * fwd.x + dz * fwd.z, dx * right.x + dz * right.z, swivel));
         }

         planned.sort(Comparator.comparingDouble((p) -> -p.along));
         return new Plan(hull, planned, null);
      }
   }

   private static List<BlockPos> roots(View view, Set<BlockPos> body) {
      List<BlockPos> out = new ArrayList<>();

      for(BlockPos p : body) {
         BlockState s = view.state(p);
         if (JointClassification.isLimbBlock(s.getBlock())) {
            BlockPos child = p.relative((Direction)s.getValue(LegJointBlock.FACING));
            if (!body.contains(child) && view.assemblable(child, view.state(child))) {
               view.checkLimbStart(child);
               out.add(p);
            }
         }
      }

      out.sort(Comparator.comparingInt((BlockPos p)->view.priority(p)).thenComparingLong(BlockPos::asLong));
      return out;
   }

   private static boolean parallel(View view,BlockPos a,BlockPos b){
      var x=view.state(a);var y=view.state(b);
      if(a.equals(b)||x.getBlock().getClass()!=LegJointBlock.class||y.getBlock().getClass()!=LegJointBlock.class||((LegJointBlock)x.getBlock()).isSwivel()||((LegJointBlock)y.getBlock()).isSwivel())return false;
      Direction face=x.getValue(LegJointBlock.FACING);
      if(face!=y.getValue(LegJointBlock.FACING)||view.offset(a)!=view.offset(b)||view.mode(a)!=view.mode(b)||view.mode(a)==LimbMode.ARM)return false;
      int dx=b.getX()-a.getX(),dy=b.getY()-a.getY(),dz=b.getZ()-a.getZ();
      if((dx==0?0:1)+(dy==0?0:1)+(dz==0?0:1)!=1)return false;
      Axis axle=dx!=0?Axis.X:dy!=0?Axis.Y:Axis.Z;
      return axle!=face.getAxis()&&(view.axle(a)==null||view.axle(a).getAxis()==axle)&&(view.axle(b)==null||view.axle(b).getAxis()==axle);
   }

   private static @Nullable ChainInfo walkChain(View view, BlockPos rootJoint, Set<BlockPos> used, AssemblyBudget budget) {
      List<JointInfo> joints = new ArrayList<>();
      List<Set<BlockPos>> segments = new ArrayList<>();
      BlockPos joint = rootJoint;

      BlockPos next;
      for(int parentSet = -1; joint != null; joint = next) {
         budget.joints(joints.size() + 1);
         BlockState js = view.state(joint);
         Direction facing = (Direction)js.getValue(LegJointBlock.FACING);
         Set<BlockPos> seg = gather(view, joint.relative(facing), used, budget);
         if (seg == null || seg.isEmpty()) {
            throw new AssemblyBudget.Rejected("A joint has no independent moving segment. Check the hinge/Offsetter direction and glue boundaries.");
         }

         used.addAll(seg);
         segments.add(seg);
         boolean swivel = ((LegJointBlock)js.getBlock()).isSwivel() && !(js.getBlock() instanceof aerowalker.legs.DynamicFootBlock);
         joints.add(new JointInfo(joint, facing, swivel, Math.toRadians((double)view.offset(joint)), parentSet, segments.size() - 1, view.lock(joint)));
         parentSet = segments.size() - 1;
         List<BlockPos> exits = new ArrayList<>();

         for(BlockPos p : seg) {
            BlockState s = view.state(p);
            if (JointClassification.isChainJoint(s.getBlock())) {
               BlockPos child = p.relative((Direction)s.getValue(LegJointBlock.FACING));
               if (view.assemblable(child, view.state(child)) && (seg.contains(child) || used.contains(child))) {
                  throw new AssemblyBudget.Rejected("Honey Glue bypasses a joint moving face. Keep rigid segments separate.");
               }
               if (!seg.contains(child) && !used.contains(child) && view.assemblable(child, view.state(child))) {
                  view.checkLimbStart(child);
                  exits.add(p);
               }
            }
         }

         exits.sort(Comparator.comparingInt((BlockPos p)->view.priority(p)).thenComparingLong(BlockPos::asLong));
         if (exits.size() == 1) {
            next = exits.get(0);
            continue;
         }
         next = null;
         Set<BlockPos> nextTree = Set.of();
         double bestScore = Double.NEGATIVE_INFINITY;

         for(BlockPos p : exits) {
            Set<BlockPos> tree = gatherAll(view, p.relative((Direction)view.state(p).getValue(LegJointBlock.FACING)), used, budget);
            boolean foot = false;
            int minY = Integer.MAX_VALUE;

            for(BlockPos t : tree) {
               foot |= view.state(t).getBlock() instanceof LegFootBlock || view.state(t).getBlock() instanceof aerowalker.legs.DynamicFootBlock;
               minY = Math.min(minY, t.getY());
            }

            double score = (foot ? (double)1000000.0F : (double)0.0F) - (double)minY;
            if (score > bestScore) {
               bestScore = score;
               next = p;
               nextTree = tree;
            }
         }

         for(BlockPos p : exits) {
            if (!p.equals(next)) {
               if(next!=null&&parallel(view,next,p)&&nextTree.contains(p.relative(view.state(p).getValue(LegJointBlock.FACING))))continue;
               Set<BlockPos> exclude = new HashSet<>(used);
               exclude.addAll(nextTree);
               Set<BlockPos> branch = gatherAll(view, p.relative((Direction)view.state(p).getValue(LegJointBlock.FACING)), exclude, budget);
               seg.addAll(branch);
               used.addAll(branch);
            }
         }
      }

      if (segments.isEmpty()) {
         return null;
      } else {
         Set<BlockPos> last = (Set)segments.get(segments.size() - 1);
         LegFootBlock.Kind kind = null;
         BlockPos functionalFoot=null;

         for(BlockPos p : last) {
            Block var29 = view.state(p).getBlock();
            if (var29 instanceof LegFootBlock) {
               LegFootBlock f = (LegFootBlock)var29;
               if(kind==null||f.kind==LegFootBlock.Kind.JET&&kind!=LegFootBlock.Kind.JET||f.kind==kind&&p.asLong()<functionalFoot.asLong()){kind=f.kind;functionalFoot=p;}
            }
         }

         boolean adaptive = view.state(joints.getLast().pos).getBlock() instanceof aerowalker.legs.DynamicFootBlock;
         if (joints.stream().limit(joints.size()-1L).anyMatch(j -> view.state(j.pos).getBlock() instanceof aerowalker.legs.DynamicFootBlock)) throw new AssemblyBudget.Rejected("Dynamic Foot must be the last joint in a limb.");
         Vec3 contact = adaptive ? bottomCentre(last) : footContact(view, last);
         List<Vec3> samples = adaptive ? soleSamples(last, contact) : List.of();
         return new ChainInfo(joints, segments, contact, kind != null || adaptive, joints.stream().anyMatch((j) -> view.mode(j.pos) == LimbMode.ARM), kind != null ? kind : LegFootBlock.Kind.NORMAL, samples, functionalFoot);
      }
   }

   private static Vec3 footContact(View view, Set<BlockPos> seg) {
      for(BlockPos p : seg) {
         if (view.state(p).getBlock() instanceof LegFootBlock) {
            return new Vec3((double)p.getX() + (double)0.5F, (double)p.getY(), (double)p.getZ() + (double)0.5F);
         }
      }

      return bottomCentre(seg);
   }

   private static Vec3 bottomCentre(Set<BlockPos> seg) {
      int minY = Integer.MAX_VALUE;

      for(BlockPos p : seg) {
         minY = Math.min(minY, p.getY());
      }

      double x = (double)0.0F;
      double z = (double)0.0F;
      int n = 0;

      for(BlockPos p : seg) {
         if (p.getY() == minY) {
            x += (double)p.getX() + (double)0.5F;
            z += (double)p.getZ() + (double)0.5F;
            ++n;
         }
      }

      return new Vec3(x / (double)n, (double)minY, z / (double)n);
   }

   private static List<Vec3> soleSamples(Set<BlockPos> seg, Vec3 centre) {
      var cells = seg.stream().filter(p -> p.getY() == (int)centre.y).sorted(Comparator.comparingInt((BlockPos p) -> p.getX()).thenComparingInt(p -> p.getZ())).toList();
      var selected = new java.util.LinkedHashSet<BlockPos>();
      for(int sx:new int[]{-1,1})for(int sz:new int[]{-1,1}) cells.stream().max(Comparator.comparingDouble((BlockPos p)->(double)sx*p.getX()+sz*p.getZ())).ifPresent(selected::add);
      int n=Math.min(25,cells.size());
      for(int i=0;i<n&&selected.size()<25;i++)selected.add(cells.get(n==1?0:(int)((long)i*(cells.size()-1)/(n-1))));
      var result=new ArrayList<Vec3>(selected.size());
      for(var p:selected)result.add(new Vec3(p.getX()+.5-centre.x,p.getY()-centre.y,p.getZ()+.5-centre.z));
      return List.copyOf(result);
   }

   private static @Nullable Set<BlockPos> gather(View view, BlockPos origin, Set<BlockPos> exclude, AssemblyBudget budget) {
      if (!exclude.contains(origin) && view.assemblable(origin, view.state(origin))) {
         Set<BlockPos> out = new HashSet<>();
         ArrayDeque<BlockPos> queue = new ArrayDeque<>();
         if (!exclude.isEmpty() && view.state(origin).getBlock() instanceof WalkerCoreBlock)
            throw new AssemblyBudget.Rejected("Another Walker Core is attached to the selected structure.");
         budget.block(exclude.size(), 1);
         out.add(origin);
         queue.add(origin);

         while(!queue.isEmpty()) {
            BlockPos from = (BlockPos)queue.poll();
            BlockState fromState = view.state(from);

            for(Direction d : Direction.values()) {
               BlockPos to = from.relative(d);
               if (!out.contains(to) && !exclude.contains(to)) {
                  BlockState toState = view.state(to);
                  if (view.assemblable(to, toState) && (!(fromState.getBlock() instanceof LegJointBlock) || fromState.getValue(LegJointBlock.FACING) != d) && (!(toState.getBlock() instanceof LegJointBlock) || toState.getValue(LegJointBlock.FACING) != d.getOpposite()) && !lockedOut(view, from, fromState, d, to, toState) && view.joins(from, d, to)) {
                     if (toState.getBlock() instanceof WalkerCoreBlock)
                        throw new AssemblyBudget.Rejected("Another Walker Core is attached to the selected structure.");
                     budget.block(exclude.size(), out.size() + 1);
                     out.add(to);
                     queue.add(to);
                  }
               }
            }
         }

         return out;
      } else {
         return Set.of();
      }
   }

   private static Set<BlockPos> gatherAll(View view, BlockPos origin, Set<BlockPos> exclude, AssemblyBudget budget) {
      Set<BlockPos> out = new HashSet<>();
      if (!exclude.contains(origin) && view.assemblable(origin, view.state(origin))) {
         ArrayDeque<BlockPos> queue = new ArrayDeque<>();
         if (!exclude.isEmpty() && view.state(origin).getBlock() instanceof WalkerCoreBlock)
            throw new AssemblyBudget.Rejected("Another Walker Core is attached to the selected structure.");
         budget.block(exclude.size(), 1);
         out.add(origin);
         queue.add(origin);

         while(!queue.isEmpty()) {
            BlockPos from = (BlockPos)queue.poll();

            for(Direction d : Direction.values()) {
               BlockPos to = from.relative(d);
               if (!out.contains(to) && !exclude.contains(to) && view.assemblable(to, view.state(to)) && !lockedOut(view, from, view.state(from), d, to, view.state(to)) && (view.joins(from, d, to) || view.state(from).getBlock() instanceof LegJointBlock && view.state(from).getValue(LegJointBlock.FACING) == d)) {
                  if (view.state(from).getBlock() instanceof LegJointBlock && view.state(from).getValue(LegJointBlock.FACING) == d) view.checkLimbStart(to);
                  if (view.state(to).getBlock() instanceof WalkerCoreBlock)
                     throw new AssemblyBudget.Rejected("Another Walker Core is attached to the selected structure.");
                  budget.block(exclude.size(), out.size() + 1);
                  out.add(to);
                  queue.add(to);
               }
            }
         }

         return out;
      } else {
         return out;
      }
   }

   public static Set<BlockPos> chassisSelection(ServerLevel level, BlockPos corePos) {
      try {
         return gather(worldView(level), corePos, Set.of(), new AssemblyBudget(WalkersConfig.maxBlocks(), WalkersConfig.maxLimbs(), WalkersConfig.maxJoints()));
      } catch (AssemblyBudget.Rejected e) {
         return Set.of();
      }
   }

   private static View worldView(final ServerLevel level) {
      return new View() {
         private final Map<BlockPos, Set<UUID>> glue = new HashMap<>();
         private final boolean safe = WalkersConfig.safeAttachments();
         private Set<UUID> regions(BlockPos p) { return glue.computeIfAbsent(p.immutable(), k -> NativeHoneyGlue.membership(level, k)); }

         public BlockState state(BlockPos pos) {
            if (level.isOutsideBuildHeight(pos)) return Blocks.AIR.defaultBlockState();
            if (!level.hasChunkAt(pos)) throw new AssemblyBudget.Rejected("Assembly reaches an unloaded chunk. Load the entire structure first.");
            return level.getBlockState(pos);
         }

         public boolean assemblable(BlockPos pos, BlockState state) {
            return WalkerAssembler.canAssembleState(state)
                  || WalkerAssembler.canAssembleState(state, true) && !regions(pos).isEmpty();
         }

         public boolean joins(BlockPos from, Direction d, BlockPos to) {
            return NativeHoneyGlue.safeAssemblyJoin(level, from, d, to, regions(from), regions(to), safe);
         }

         public void checkLimbStart(BlockPos pos) {
            if (safe && !NativeHoneyGlue.nativePart(state(pos)) && regions(pos).isEmpty())
               throw new AssemblyBudget.Rejected("Glue the ordinary blocks on the moving side of each joint, or disable Safe Attachments.");
         }

         public @Nullable Direction axle(BlockPos pos) {return level.getBlockEntity(pos) instanceof LegJointBlockEntity j?HingeOrientation.explicit(j):null;}

         public int offset(BlockPos pos) {
            BlockEntity var3 = level.getBlockEntity(pos);
            int var10000;
            if (var3 instanceof LegJointBlockEntity j) {
               var10000 = j.restOffset();
            } else {
               var10000 = 0;
            }

            return var10000;
         }

         public LimbMode mode(BlockPos pos) {
            BlockEntity var3 = level.getBlockEntity(pos);
            LimbMode var10000;
            if (var3 instanceof LegJointBlockEntity j) {
               var10000 = j.limbMode();
            } else {
               var10000 = LimbMode.LEG;
            }

            return var10000;
         }

         public @Nullable Direction lock(BlockPos pos) {
            BlockEntity var3 = level.getBlockEntity(pos);
            Direction var10000;
            if (var3 instanceof LegJointBlockEntity j) {
               var10000 = j.locked();
            } else {
               var10000 = null;
            }

            return var10000;
         }
      };
   }

   private static @Nullable Component problem(@Nullable Plan plan) {
      if (plan == null) {
         return Component.translatable("aerowalker.assembly.failed", new Object[]{Component.literal("too many blocks")});
      } else if (plan.failure != null) {
         return Component.translatable("aerowalker.assembly.failed", Component.literal(plan.failure));
      } else {
         if (plan.walkingLegs() != 0L) return null;
         if (!plan.legs.isEmpty()) return Component.translatable("aerowalker.assembly.failed", Component.literal("All " + plan.legs.size() + " detected limbs are configured as arms. At least one walking leg is required."));
         return Component.translatable("aerowalker.assembly.too_few_legs", 0).append(Component.literal(" [Hull: " + plan.hull.size() + " blocks; no moving-side joints found.]"));
      }
   }

   public static Preview preview(ServerLevel level, BlockPos corePos) {
      BlockState coreState = level.getBlockState(corePos);
      if (!coreState.hasProperty(WalkerCoreBlock.FACING)) {
         return new Preview(Component.translatable("aerowalker.assembly.failed", new Object[]{Component.literal("no Walker Core at " + corePos.toShortString())}), List.of());
      } else {
         Plan plan = analyse(worldView(level), corePos, HingeOrientation.heading((Direction)coreState.getValue(WalkerCoreBlock.FACING), level, corePos));
         Component problem = problem(plan);
         if (problem == null && plan != null) {
            List<Set<BlockPos>> parts = new ArrayList<>();
            parts.add(plan.hull);

            for(Planned p : plan.legs) {
               for(Set<BlockPos> seg : p.chain.segments) if(!seg.isEmpty())parts.add(seg);
            }

            return new Preview((Component)null, parts);
         } else {
            return new Preview(problem, List.of());
         }
      }
   }

   public static Component assemble(ServerLevel level, BlockPos corePos) {
      if(aerowalker.legs.StandaloneLimb.containsStandalone(level,corePos))return Component.literal("Independently simulated limbs are still present. Use the Walker Core with an empty hand to prepare them safely.");

      BlockState coreState = level.getBlockState(corePos);
      if (!coreState.hasProperty(WalkerCoreBlock.FACING)) {
         return Component.translatable("aerowalker.assembly.failed", new Object[]{Component.literal("no Walker Core at " + corePos.toShortString())});
      } else {
         Plan plan = analyse(worldView(level), corePos, HingeOrientation.heading((Direction)coreState.getValue(WalkerCoreBlock.FACING), level, corePos));
         Component problem = problem(plan);
         if (problem != null) {
            return problem;
         } else {
            List<TerrainProbe.Ground> initialGround = new ArrayList<>();
            for(Planned p:plan.legs){
               var hit=TerrainProbe.down(level,p.chain.foot.add(0,-.01,0),4,(SubLevel)null);
               initialGround.add(hit!=null&&TerrainProbe.standable(hit)&&!plan.isArm(p)?hit:null);
            }
            ServerSubLevel hull = splitWithGlue(level, corePos, plan.hull, bounds(plan.hull));
            Vec3 hullOff = offsetOf(hull, Vec3.atCenterOf(corePos), (SubLevel)null, Vec3.ZERO);
            List<List<ServerSubLevel>> segs = new ArrayList<>();
            List<List<Vec3>> offs = new ArrayList<>();

            for(Planned p : plan.legs) {
               List<ServerSubLevel> s = new ArrayList<>();
               List<Vec3> o = new ArrayList<>();

               for(Set<BlockPos> seg : p.chain.segments) {
                  BlockPos anchor = (BlockPos)seg.iterator().next();
                  ServerSubLevel sub = splitWithGlue(level, anchor, seg, bounds(seg));
                  s.add(sub);
                  o.add(offsetOf(sub, Vec3.atCenterOf(anchor), (SubLevel)null, Vec3.ZERO));
               }

               segs.add(s);
               offs.add(o);
            }

            List<LegRuntime> legs = buildLegs(level, plan, hull, hullOff, segs, offs, Vec3.atLowerCornerOf(corePos));

            for(int i=0;i<legs.size();i++) {
               LegRuntime leg=legs.get(i);
               var hit=initialGround.get(i);
               leg.anchor=hit==null?plan.legs.get(i).chain.foot:hit.point();
               leg.grounded=hit!=null;
               if(hit!=null)leg.friction=hit.friction();
            }

            BlockPos corePlot = BlockPos.containing(Vec3.atCenterOf(corePos).subtract(hullOff));
            BlockEntity var28 = level.getBlockEntity(corePlot);
            if (var28 instanceof WalkerCoreBlockEntity) {
               WalkerCoreBlockEntity core = (WalkerCoreBlockEntity)var28;
               core.setLegs(legs);
               BuiltLegDriver.ensureContactFilters(core, level);
               LegAnchorLinks.prepare(core);
               BuiltLegDriver.updateActualFeet(core,level);
               for(LegRuntime leg:legs){
                  if(leg.arm||leg.actualFoot==null)continue;
                  var hit=aerowalker.legs.GroundProbe.plannedContact(core,hull,leg,leg.actualFoot,.40,4);
                  if(hit!=null&&TerrainProbe.standable(hit)){
                     leg.anchor=hit.point();leg.friction=hit.friction();leg.grounded=true;
                  }
               }
               core.structureSignature = BuiltLegDriver.signature(core, level, hull);
            }

            int total = plan.hull.size();

            for(Planned p : plan.legs) {
               for(Set<BlockPos> s : p.chain.segments) {
                  total += s.size();
               }
            }

            return Component.translatable("aerowalker.assembly.success", new Object[]{legs.stream().filter((l) -> !l.arm).count(), total});
         }
      }
   }

   private static Vec3 unturned(Vec3 axis, List<JointInfo> joints, int upTo) {
      for(int i = upTo - 1; i >= 0; --i) {
         JointInfo s = (JointInfo)joints.get(i);
         if (s.swivel && s.offset != (double)0.0F) {
            Vec3 k = Vec3.atLowerCornerOf(s.facing.getNormal());
            double c = Math.cos(-s.offset);
            double sn = Math.sin(-s.offset);
            axis = axis.scale(c).add(k.cross(axis).scale(sn)).add(k.scale(k.dot(axis) * ((double)1.0F - c)));
         }
      }

      return axis.normalize();
   }

   private static List<LegRuntime> buildLegs(ServerLevel level, Plan plan, ServerSubLevel hull, Vec3 hullOff, List<List<ServerSubLevel>> segs, List<List<Vec3>> offs, Vec3 coreCorner) {
      List<LegRuntime> legs = new ArrayList<>();
      List<Double> leftAlong = new ArrayList<>();
      List<Double> rightAlong = new ArrayList<>();

      for(Planned p : plan.legs) {
         (p.across < (double)0.0F ? leftAlong : rightAlong).add(p.along);
      }

      for(int li = 0; li < plan.legs.size(); ++li) {
         Planned p = (Planned)plan.legs.get(li);
         List<ServerSubLevel> s = (List)segs.get(li);
         List<Vec3> o = (List)offs.get(li);
         List<BuiltLeg.Joint> joints = new ArrayList<>();
         double[][] pivots = new double[p.chain.joints.size()][];
         double[][] axes = new double[p.chain.joints.size()][];
         double[] offsets = new double[p.chain.joints.size()];

         for(int ji = 0; ji < p.chain.joints.size(); ++ji) {
            JointInfo j = (JointInfo)p.chain.joints.get(ji);
            Vec3 centre = Vec3.atCenterOf(j.pos);
            Vec3 axis = j.swivel ? Vec3.atLowerCornerOf(j.facing.getNormal()) : unturned(p.hingeAxis, p.chain.joints, ji);
            ServerSubLevel parent = j.parentSet < 0 ? hull : (ServerSubLevel)s.get(j.parentSet);
            Vec3 parentOff = j.parentSet < 0 ? hullOff : (Vec3)o.get(j.parentSet);
            ServerSubLevel child = (ServerSubLevel)s.get(j.childSet);
            Vec3 parentPlot = centre.subtract(parentOff);
            axis = HingeOrientation.assemblyAxis(level, parentPlot, axis);
            Set<BlockPos> parentCells=j.parentSet<0?plan.hull:p.chain.segments.get(j.parentSet);
            Set<BlockPos> childCells=p.chain.segments.get(j.childSet);
            BlockEntity primary=level.getBlockEntity(BlockPos.containing(parentPlot));
            if(!plan.isArm(p)&&primary instanceof LegJointBlockEntity hinge&&hinge.getBlockState().getBlock().getClass()==LegJointBlock.class&&!j.swivel){
                
               var aliases=new ArrayList<BlockPos>();Vec3 row=null;
               Direction face=hinge.getBlockState().getValue(LegJointBlock.FACING);
               Direction explicit=HingeOrientation.explicit(hinge);
               for(BlockPos cell:parentCells){
                  if(cell.equals(j.pos)||!childCells.contains(cell.relative(face)))continue;
                  Vec3 d=Vec3.atLowerCornerOf(cell.subtract(j.pos));
                  if((d.x==0?0:1)+(d.y==0?0:1)+(d.z==0?0:1)!=1)continue;
                  var dir=Direction.getNearest(d.x,d.y,d.z);if(dir.getAxis()==face.getAxis()||explicit!=null&&explicit.getAxis()!=dir.getAxis())continue;
                  var aliasPos=BlockPos.containing(Vec3.atCenterOf(cell).subtract(parentOff));
                  if(!(level.getBlockEntity(aliasPos) instanceof LegJointBlockEntity extra)||extra.getBlockState().getBlock()!=hinge.getBlockState().getBlock()||extra.getBlockState().getValue(LegJointBlock.FACING)!=face||extra.restOffset()!=hinge.restOffset()||extra.limbMode()!=hinge.limbMode())continue;
                  var axle=HingeOrientation.explicit(extra);if(axle!=null&&axle.getAxis()!=dir.getAxis())continue;
                  Vec3 line=Vec3.atLowerCornerOf(dir.getNormal());if(row!=null&&Math.abs(row.dot(line))<.99)continue;
                  row=line;aliases.add(aliasPos);
               }
               if(row!=null){if(row.dot(axis)<0)row=row.scale(-1);axis=row;
                  for(BlockPos pos:aliases)if(level.getBlockEntity(pos) instanceof LegJointBlockEntity extra){extra.setChild(child.getUniqueId(),axis,extra.mount());extra.setInArm(false);}
               }
            }
            joints.add(new BuiltLeg.Joint(parent.getUniqueId(), child.getUniqueId(), parentPlot, centre.subtract((Vec3)o.get(j.childSet)), axis, j.swivel));
            BlockEntity var27 = level.getBlockEntity(BlockPos.containing(parentPlot));
            if (var27 instanceof LegJointBlockEntity jbe) {
               jbe.setChild(child.getUniqueId(), axis, mountOf(plan, p, ji, jbe.mount()));
               jbe.setInArm(plan.isArm(p));
            }

            offsets[ji] = j.offset;
            Vec3 rel = centre.subtract(coreCorner);
            pivots[ji] = new double[]{rel.x, rel.y, rel.z};
            axes[ji] = new double[]{axis.x, axis.y, axis.z};
         }

         Vec3 footRel = p.chain.foot.subtract(coreCorner);
         List<UUID> ids = new ArrayList<>();

         for(ServerSubLevel sub : s) {
            ids.add(sub.getUniqueId());
         }

         BuiltLeg built = OffsetterSettings.build(joints, ids, pivots, axes, new double[]{footRel.x, footRel.y, footRel.z}, p.swivel, p.hingeAxis, offsets, level);
         built.footPlot = p.chain.foot.subtract((Vec3)o.get(o.size() - 1));
         built.footKind = p.chain.footKind;
         if(p.chain.functionalFoot!=null)built.functionalFootPlot=Vec3.atCenterOf(p.chain.functionalFoot).subtract((Vec3)o.get(o.size()-1));
         built.soleSamples = p.chain.soleSamples;
         if (built.dynamicFoot()) { int end=built.angles.length-1; built.chain.lockJoint(end,0); built.chain.refreshLegLimits(built.restOffsets); built.angles[end]=0; }
         built.segmentOffsets = new Vec3[ids.size()];

         for(int si = 0; si < ids.size(); ++si) {
            built.segmentOffsets[si] = ((Vec3)o.get(si)).subtract(coreCorner);
         }

         int side = p.across < (double)0.0F ? -1 : 1;
         boolean arm = plan.isArm(p);

         System.arraycopy(built.restOffsets, 0, built.angles, 0, built.angles.length);

         legs.add(new LegRuntime(built, p.baseYaw, (side < 0 ? leftAlong : rightAlong).indexOf(p.along), side, arm));
      }

      return legs;
   }

   private static Direction mountOf(Plan plan, Planned p, int ji, @Nullable Direction previous) {
      JointInfo j = (JointInfo)p.chain.joints.get(ji);
      Set<BlockPos> parent = j.parentSet < 0 ? plan.hull : (Set)p.chain.segments.get(j.parentSet);
      BlockPos prev = ji > 0 ? ((JointInfo)p.chain.joints.get(ji - 1)).pos : null;
      if (j.locked != null) {
         return j.locked;
      } else if (previous == null || previous == j.facing || !parent.contains(j.pos.relative(previous)) && !j.pos.relative(previous).equals(prev)) {
         if (prev != null) {
            for(Direction d : Direction.values()) {
               if (d != j.facing && j.pos.relative(d).equals(prev)) {
                  return d;
               }
            }
         }

         Direction back = j.facing.getOpposite();
         if (parent.contains(j.pos.relative(back))) {
            return back;
         } else {
            for(Direction d : Direction.values()) {
               if (d != j.facing && parent.contains(j.pos.relative(d))) {
                  return d;
               }
            }

            return back;
         }
      } else {
         return previous;
      }
   }

   private static Vec3 offsetOf(SubLevel body, Vec3 ref, @Nullable SubLevel from, Vec3 fromOff) {
      Vec3 world = from == null ? ref : from.logicalPose().transformPosition(ref.subtract(fromOff));
      Vec3 off = ref.subtract(body.logicalPose().transformPositionInverse(world));
      return new Vec3((double)Math.round(off.x), (double)Math.round(off.y), (double)Math.round(off.z));
   }

   public static boolean rescan(WalkerCoreBlockEntity be, final ServerLevel level, ServerSubLevel hullSub) {
      ServerSubLevelContainer container = SubLevelContainer.getContainer(level);
      if (container == null) {
         return false;
      } else {
         BlockPos corePlot = be.getBlockPos();
         Vec3 coreCorner = Vec3.atLowerCornerOf(corePlot);
         List<ServerSubLevel> bodies = new ArrayList<>();
         List<BlockPos> bodyOffs = new ArrayList<>();
         Map<UUID, Integer> bodyIndex = new HashMap<>();
         bodies.add(hullSub);
         bodyOffs.add(BlockPos.ZERO);
         bodyIndex.put(hullSub.getUniqueId(), 0);

         for(LegRuntime leg : be.legs) {
            for(int k = 0; k < leg.built.segments.size() && k < leg.built.segmentOffsets.length; ++k) {
               UUID id = (UUID)leg.built.segments.get(k);
               if (!bodyIndex.containsKey(id)) {
                  SubLevel var14 = container.getSubLevel(id);
                  if (var14 instanceof ServerSubLevel) {
                     ServerSubLevel sub = (ServerSubLevel)var14;
                     if (!sub.isRemoved()) {
                        Vec3 off = leg.built.segmentOffsets[k].add(coreCorner);
                        bodyIndex.put(id, bodies.size());
                        bodies.add(sub);
                        bodyOffs.add(BlockPos.containing((double)Math.round(off.x), (double)Math.round(off.y), (double)Math.round(off.z)));
                     }
                  }
               }
            }
         }

         final Map<BlockPos, Source> rest = new LinkedHashMap<>();
         Set<Integer> populated = new HashSet<>();

         for(ServerSubLevel body : bodies) {
            BoundingBox3ic box = body.getPlot().getBoundingBox();
            if (box.minX() > box.maxX() || box.minY() > box.maxY() || box.minZ() > box.maxZ()) {
               if (body == hullSub) return false;
               continue;
            }
            if (!level.isLoaded(new BlockPos(box.minX(), box.minY(), box.minZ())) || !level.isLoaded(new BlockPos(box.maxX(), box.maxY(), box.maxZ())) || !level.isLoaded(new BlockPos((box.minX() + box.maxX()) / 2, box.minY(), (box.minZ() + box.maxZ()) / 2))) {
               return false;
            }
         }

         int totalRead = 0;
         int maxBlocks = WalkersConfig.maxBlocks();
         for(int b = 0; b < bodies.size(); ++b) {
            BoundingBox3ic box = ((ServerSubLevel)bodies.get(b)).getPlot().getBoundingBox();
            BlockPos off = (BlockPos)bodyOffs.get(b);
            BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
            int read = 0;

            for(int x = box.minX(); x <= box.maxX(); ++x) {
               for(int y = box.minY(); y <= box.maxY(); ++y) {
                  for(int z = box.minZ(); z <= box.maxZ(); ++z) {
                     BlockState state = level.getBlockState(m.set(x, y, z));
                     if (!state.isAir()) {
                        BlockPos plot = m.immutable();
                        if (rest.putIfAbsent(plot.offset(off), new Source(b, plot, state)) != null) return false;
                        if (++totalRead > maxBlocks) return false;
                        ++read;
                     }
                  }
               }
            }

            if (read == 0 && b == 0) return false;
            if (read > 0) populated.add(b);
         }

         Direction facing = HingeOrientation.heading((Direction)be.getBlockState().getValue(WalkerCoreBlock.FACING), be);
         var primaryPlots=new HashSet<BlockPos>();
         for(var limb:be.legs)for(var joint:limb.built.joints)primaryPlots.add(BlockPos.containing(joint.parentPlot));
         Plan plan = analyse(new View() {
            public int priority(BlockPos pos){Source src=rest.get(pos);return src!=null&&primaryPlots.contains(src.plot)?0:1;}
            public BlockState state(BlockPos pos) {
               Source s = (Source)rest.get(pos);
               return s != null ? s.state : Blocks.AIR.defaultBlockState();
            }

            public boolean assemblable(BlockPos pos, BlockState state) {
               return WalkerAssembler.canCarry(state);
            }

            public @Nullable Direction axle(BlockPos pos) {Source s=rest.get(pos);return s!=null&&level.getBlockEntity(s.plot) instanceof LegJointBlockEntity j?HingeOrientation.explicit(j):null;}

            public int offset(BlockPos pos) {
               Source s = (Source)rest.get(pos);
               int var10000;
               if (s != null) {
                  BlockEntity var4 = level.getBlockEntity(s.plot);
                  if (var4 instanceof LegJointBlockEntity) {
                     LegJointBlockEntity j = (LegJointBlockEntity)var4;
                     var10000 = j.restOffset();
                     return var10000;
                  }
               }

               var10000 = 0;
               return var10000;
            }

            public LimbMode mode(BlockPos pos) {
               Source s = (Source)rest.get(pos);
               LimbMode var10000;
               if (s != null) {
                  BlockEntity var4 = level.getBlockEntity(s.plot);
                  if (var4 instanceof LegJointBlockEntity) {
                     LegJointBlockEntity j = (LegJointBlockEntity)var4;
                     var10000 = j.limbMode();
                     return var10000;
                  }
               }

               var10000 = LimbMode.LEG;
               return var10000;
            }

            public @Nullable Direction lock(BlockPos pos) {
               Source s = (Source)rest.get(pos);
               Direction var10000;
               if (s != null) {
                  BlockEntity var4 = level.getBlockEntity(s.plot);
                  if (var4 instanceof LegJointBlockEntity) {
                     LegJointBlockEntity j = (LegJointBlockEntity)var4;
                     var10000 = j.locked();
                     return var10000;
                  }
               }

               var10000 = null;
               return var10000;
            }

            public boolean joins(BlockPos from, Direction d, BlockPos to) {
               Source a = (Source)rest.get(from);
               Source b = (Source)rest.get(to);
               return a != null && b != null && a.body == b.body;
            }
         }, corePlot, facing);
         if (plan == null || plan.failure != null) {
            return keepExisting(be, level, hullSub);
         } else {
            int segCount = plan.legs.stream().mapToInt(p -> p.chain.segments.size()).sum();
            int[] chosen = new int[segCount];
            java.util.Arrays.fill(chosen, -1);
            Set<Integer> taken = new HashSet<>();
            Map<BlockPos, Integer> oldLinks = new HashMap<>();
            for (LegRuntime leg : be.legs) for (BuiltLeg.Joint j : leg.built.joints) {
               Integer index = bodyIndex.get(j.child);
               if (index != null) oldLinks.put(BlockPos.containing(j.parentPlot), index);
            }
            Map<BlockPos, Integer> role = new HashMap<>();
            for (BlockPos p : plan.hull) {

               if (rest.get(p).body != 0) return keepExisting(be, level, hullSub);
               role.put(p, -1);
            }
            int g = 0;
            boolean unchanged = true;
            for (Planned p : plan.legs) {
               int first = g;
               for (int k = 0; k < p.chain.segments.size(); k++, g++) {
                  Set<BlockPos> seg = p.chain.segments.get(k);
                  JointInfo joint = p.chain.joints.get(k);
                  Source parent = rest.get(joint.pos);
                  if (parent == null || seg.isEmpty()) return keepExisting(be, level, hullSub);
                  int source = rest.get(seg.iterator().next()).body;
                  for (BlockPos pos : seg) {

                     if (rest.get(pos).body != source || role.put(pos, g) != null)
                        return keepExisting(be, level, hullSub);
                  }
                  Integer old = oldLinks.get(parent.plot);
                  int parentBody = joint.parentSet < 0 ? 0 : chosen[first + joint.parentSet];
                  int decision = LiveLimbLayout.choose(source, parent.body, parentBody, old, taken);
                  if (decision == LiveLimbLayout.REJECT) return keepExisting(be, level, hullSub);
                  chosen[g] = decision;
                  if (decision < 0) unchanged = false;
               }
            }

            if (!role.keySet().equals(rest.keySet())) return keepExisting(be, level, hullSub);
            if (!LiveLimbLayout.covers(populated, taken)) return keepExisting(be, level, hullSub);

            if (!unchanged) {
               List<Set<BlockPos>> groups = new ArrayList<>();
               for (Planned p : plan.legs) groups.addAll(p.chain.segments);

               for (int i = groups.size() - 1; i >= 0; i--) {
                  if (chosen[i] >= 0) continue;
                  Set<BlockPos> seg = groups.get(i);
                  int home = rest.get(seg.iterator().next()).body;
                  BlockPos homeOff = bodyOffs.get(home);
                  Set<BlockPos> plots = new HashSet<>();
                  for (BlockPos pos : seg) plots.add(rest.get(pos).plot);
                  BlockPos anchor = plots.stream().min(Comparator.comparingLong(BlockPos::asLong)).orElseThrow();
                  ServerSubLevel sub = splitWithGlue(level, anchor, plots, bounds(plots));
                  Vec3 off = offsetOf(sub, Vec3.atCenterOf(anchor.offset(homeOff)), bodies.get(home), Vec3.atLowerCornerOf(homeOff));
                  chosen[i] = bodies.size();
                  bodies.add(sub);
                  bodyOffs.add(BlockPos.containing(off.x, off.y, off.z));
               }
            }

            for(ServerSubLevel body : bodies) {
               WalkerCargo.dropEmptied(body);
            }

            List<List<ServerSubLevel>> segs = new ArrayList<>();
            List<List<Vec3>> offs = new ArrayList<>();
            g = 0;

            for(Planned p : plan.legs) {
               List<ServerSubLevel> s = new ArrayList<>();
               List<Vec3> o = new ArrayList<>();

               for(int k = 0; k < p.chain.segments.size(); ++k) {
                  s.add((ServerSubLevel)bodies.get(chosen[g]));
                  o.add(Vec3.atLowerCornerOf((Vec3i)bodyOffs.get(chosen[g])));
                  ++g;
               }

               segs.add(s);
               offs.add(o);
            }

            List<LegRuntime> legs = buildLegs(level, plan, hullSub, Vec3.ZERO, segs, offs, coreCorner);
            Map<BlockPos, LegRuntime> old = new HashMap<>();

            for(LegRuntime leg : be.legs) {
               old.put(BlockPos.containing(coreCorner.add(leg.built.restPivots[0][0], leg.built.restPivots[0][1], leg.built.restPivots[0][2])), leg);
            }

            for(int i = 0; i < legs.size(); ++i) {
               LegRuntime leg = (LegRuntime)legs.get(i);
               LegRuntime prev = (LegRuntime)old.get(((Planned)plan.legs.get(i)).root());
               if (prev != null && prev.configuredArm == leg.configuredArm) {
                  int shared = Math.min(prev.built.angles.length, leg.built.angles.length);
                  for (int k = 0; k < shared; k++) {
                     BuiltLeg.Joint before = prev.built.joints.get(k), after = leg.built.joints.get(k);
                     if (!before.parent.equals(after.parent) || !before.child.equals(after.child) || !before.parentPlot.equals(after.parentPlot)) break;
                     leg.built.angles[k] = prev.built.angles[k];
                  }
                  for (int ji=0; ji<leg.built.angles.length; ji++) if (OffsetterSettings.fixed(leg.built,ji)) leg.built.angles[ji]=leg.built.restOffsets[ji];
                  leg.arm = prev.arm;
                  boolean sameGeometry = prev.built.segments.equals(leg.built.segments)
                     && java.util.Arrays.deepEquals(prev.built.restPivots, leg.built.restPivots)
                     && java.util.Arrays.deepEquals(prev.built.restAxes, leg.built.restAxes)
                     && java.util.Arrays.equals(prev.built.restFoot, leg.built.restFoot);
                  if (!sameGeometry) {
                     leg.state = LegRuntime.State.STANCE;
                     leg.grounded = false;
                     leg.anchor = hullSub.logicalPose().transformPosition(leg.restFootLocal(corePlot));
                     continue;
                  }
                  leg.state = prev.state;
                  leg.grounded = prev.grounded;
                  leg.anchor = prev.anchor;
                  leg.swingFrom = prev.swingFrom;
                  leg.swingTo = prev.swingTo;
                  leg.swingStart = prev.swingStart;
                  leg.swingTicks = prev.swingTicks;
                  leg.swingHeight = prev.swingHeight;
                  leg.friction = prev.friction;
               } else {
                  leg.state = LegRuntime.State.STANCE;
                  leg.grounded = false;
                  leg.anchor = hullSub.logicalPose().transformPosition(leg.restFootLocal(corePlot));
               }
            }

            BuiltLegDriver.releaseForRescan(be);
            be.setLegs(legs);
            for (Source src : rest.values()) {
               if (dev.ryanhcode.sable.Sable.HELPER.getContaining(level,src.plot) == bodies.get(src.body)
                   && level.getBlockEntity(src.plot) instanceof LegJointBlockEntity joint && joint.child() != null
                   && !(container.getSubLevel(joint.child()) instanceof ServerSubLevel child && !child.isRemoved()))
                  joint.setChild(null, null, joint.mount());
            }
            be.jointsReady = BuiltLegDriver.ensureContactFilters(be, level);
            NativeArmDrive.prepare(be,hullSub);
            LegAnchorLinks.prepare(be);
            be.syncToClients();
            long arms = legs.stream().filter((l) -> l.arm).count();
            Logger var10000 = WalkerEngine.LOGGER;
            String var127 = "Walker at {} rebuilt: {} legs{}{}";
            Object[] var10002 = new Object[]{corePlot, (long)legs.size() - arms, arms > 0L ? ", " + arms + " arms" : "", unchanged ? " (same bodies)" : ""};
            return true;
         }
      }
   }

   public static void confirmedBreak(WalkerCoreBlockEntity c,ServerLevel level,ServerSubLevel body,BlockPos broken) {
      var container=SubLevelContainer.getContainer(level);
      if(container==null||!(dev.ryanhcode.sable.Sable.HELPER.getContaining(level,c.getBlockPos()) instanceof ServerSubLevel hull))return;
      WalkerStructure.rebindRoots(c,level,hull);
      c.invalidateGroundSupport();aerowalker.Propulsion.invalidate(c);
      if(!body.isRemoved()&&(body==hull||c.legs.stream().anyMatch(l->l.built.segments.contains(body.getUniqueId()))))splitDisconnected(c,level,body,broken);
      pruneBroken(c,level,hull,body.getUniqueId(),broken);
      boolean liveDynamic=c.legs.stream().anyMatch(l->!l.damaged&&l.built.dynamicFoot()&&l.built.segments.contains(body.getUniqueId()));
      if(!liveDynamic){c.structureSignature=BuiltLegDriver.signature(c,level,hull);c.seenEdits=edits();}
      c.totalMass=BuiltLegDriver.totalMass(c,level,hull);
   }

   private static BlockPos childSeed(ServerLevel level,BuiltLeg.Joint j) {
      var pos=BlockPos.containing(j.parentPlot);
      if(!level.isLoaded(pos))return null;
      var state=level.getBlockState(pos);
      if(!(state.getBlock() instanceof LegJointBlock))return null;
      return BlockPos.containing(j.childPlot).relative(state.getValue(LegJointBlock.FACING));
   }

   private static void splitDisconnected(WalkerCoreBlockEntity c,ServerLevel level,ServerSubLevel body,BlockPos broken) {
      var box=body.getPlot().getBoundingBox();
      long sx=(long)box.maxX()-box.minX()+1,sy=(long)box.maxY()-box.minY()+1,sz=(long)box.maxZ()-box.minZ()+1;
      long budget=WalkersConfig.maxBlocks();
      if(sx<=0||sy<=0||sz<=0||sx>budget||sy>budget||sz>budget||sx*sy>budget*16||sx*sy*sz>budget*16)return;
      Set<BlockPos> cells=new HashSet<>();
      for(int x=box.minX();x<=box.maxX();x++)for(int y=box.minY();y<=box.maxY();y++)for(int z=box.minZ();z<=box.maxZ();z++){
         var p=new BlockPos(x,y,z);if(!level.isLoaded(p))return;
         if(!level.getBlockState(p).isAir()&&dev.ryanhcode.sable.Sable.HELPER.getContaining(level,p)==body){cells.add(p);if(cells.size()>budget)return;}
      }
      if(cells.size()<2)return;
       
       
       
      BlockPos seed=dev.ryanhcode.sable.Sable.HELPER.getContaining(level,c.getBlockPos())==body?c.getBlockPos():null;
      if(seed!=null&&!cells.contains(seed))return;
      if(seed==null){
      BuiltLeg.Joint incoming=null;
      for(var l:c.legs)for(var j:l.built.joints)if(j.child.equals(body.getUniqueId())){
         if(incoming!=null&&!incoming.parent.equals(j.parent))return;
         incoming=j;
      }
      if(incoming==null||!LegAnchorLinks.jointPresent(level,incoming))return;
      var mount=childSeed(level,incoming);
      if(mount!=null&&mount.equals(broken)&&!cells.contains(mount))return;
      if(mount!=null&&cells.contains(mount))seed=mount;
      else {
          
          
         Vec3 pivot=mount!=null?Vec3.atCenterOf(mount):incoming.childPlot;
         seed=DamageTopology.nearest(cells,p->Vec3.atCenterOf(p).distanceToSqr(pivot),Comparator.comparingLong(BlockPos::asLong));
      }
      }
      if(seed==null)return;
      var groups=DamageTopology.components(cells,seed,p->{var adjacent=new ArrayList<BlockPos>(6);for(var d:Direction.values())adjacent.add(p.relative(d));return adjacent;});
      if(groups.size()<2)return;
      Set<BlockPos> keep=groups.getFirst();
      for(var component:groups)if(component!=keep){
         BlockPos anchor=component.stream().min(Comparator.comparingLong(BlockPos::asLong)).orElseThrow();
         if(dev.ryanhcode.sable.Sable.HELPER.getContaining(level,anchor)==body){
            var fragment=splitWithGlue(level,anchor,component,bounds(component));
            if(fragment==null||fragment.isRemoved())continue;
            BlockPos shift=fragment.getPlot().getCenterBlock().subtract(anchor);
            Vec3 delta=Vec3.atLowerCornerOf(shift);

            for(var leg:c.legs){var b=leg.built;
               for(int i=0;i<b.joints.size();i++){
                  var j=b.joints.get(i);
                  if(j.parent.equals(body.getUniqueId())&&component.contains(BlockPos.containing(j.parentPlot))){
                     var moved=new BuiltLeg.Joint(fragment.getUniqueId(),j.child,j.parentPlot.add(delta),j.childPlot,j.axis,j.swivel);
                     b.joints.set(i,moved);
                     if(level.getBlockEntity(BlockPos.containing(moved.parentPlot)) instanceof LegJointBlockEntity joint)
                        joint.setChild(moved.child,moved.axis,joint.mount());
                  }
               }
               if(!b.dynamicFoot()&&!b.segments.isEmpty()&&b.segments.getLast().equals(body.getUniqueId())&&component.contains(b.footBlockPlot())){
                  b.passive=true;leg.damaged=true;leg.grounded=false;
               }
            }
         }
      }
   }

   private static final java.util.Set<WalkerCoreBlockEntity> DAMAGE_QUEUED=java.util.Collections.newSetFromMap(new java.util.WeakHashMap<>());

   private static boolean lostJoint(ServerLevel level,dev.ryanhcode.sable.api.sublevel.ServerSubLevelContainer container,BuiltLeg.Joint j) {
      if(!LegAnchorLinks.jointPresent(level,j))return true;
      var pos=BlockPos.containing(j.parentPlot);
      if(level.isLoaded(pos)&&level.getBlockEntity(pos) instanceof LegJointBlockEntity joint&&joint.child()!=null&&!j.child.equals(joint.child()))return true;
      var body=container.getSubLevel(j.child);
      if(body instanceof ServerSubLevel child && child.isRemoved())return true;
       
       
      var seed=childSeed(level,j);
      if((body==null || body instanceof ServerSubLevel child && ConstraintGuard.empty(child)) && seed!=null && level.isLoaded(seed)) {
         var actual=dev.ryanhcode.sable.Sable.HELPER.getContaining(level,seed);
         return actual!=null&&!j.child.equals(actual.getUniqueId()) || body instanceof ServerSubLevel && level.getBlockState(seed).isAir();
      }
      return false;
   }

   public static void queueDamageCheck(WalkerCoreBlockEntity c,ServerLevel level,ServerSubLevel hull) {
      if(c.legs.isEmpty()||DAMAGE_QUEUED.contains(c))return;
      var container=SubLevelContainer.getContainer(level);if(container==null)return;
      boolean broken=false;
      for(var l:c.legs){var b=l.built;
         UUID parent=hull.getUniqueId();
         for(var j:b.joints){if(!parent.equals(j.parent)||lostJoint(level,container,j)){broken=true;break;}parent=j.child;}
         if(broken)break;
      }
      if(!broken)return;
      DAMAGE_QUEUED.add(c);
      WalkerDeferred.later(()->{
         DAMAGE_QUEUED.remove(c);
         if(!c.isRemoved()&&dev.ryanhcode.sable.Sable.HELPER.getContaining(level,c.getBlockPos()) instanceof ServerSubLevel current){
            WalkerStructure.rebindRoots(c,level,current);
            pruneBroken(c,level,current,null,null);
            c.totalMass=BuiltLegDriver.totalMass(c,level,current);
         }
      });
   }

   private static void pruneBroken(WalkerCoreBlockEntity c,ServerLevel level,ServerSubLevel hull,@Nullable UUID edited,@Nullable BlockPos broken) {
      var container=SubLevelContainer.getContainer(level);if(container==null)return;
      List<LegRuntime> kept=new ArrayList<>(),detached=new ArrayList<>();List<Integer> cuts=new ArrayList<>();List<UUID> roots=new ArrayList<>();
      for(var l:c.legs){var b=l.built;int cut=b.joints.size();boolean gap=false;boolean rootSplit=false;
         for(int i=0;i<b.joints.size();i++){
            var j=b.joints.get(i);
            if(i==0&&!hull.getUniqueId().equals(j.parent)){cut=0;gap=true;rootSplit=true;break;}
            if(i>0&&!b.joints.get(i-1).child.equals(j.parent)){cut=i;gap=true;break;}
            var seed=childSeed(level,j);
            boolean editedChild=edited!=null&&edited.equals(j.child);
            boolean lostSeed=editedChild&&seed!=null&&seed.equals(broken)&&level.isLoaded(seed)&&level.getBlockState(seed).isAir();
            boolean lostBody=editedChild&&(!(container.getSubLevel(j.child) instanceof ServerSubLevel child)||ConstraintGuard.empty(child));
            if(lostJoint(level,container,j)||lostSeed||lostBody){cut=i;break;}
         }
         if(cut==b.joints.size()){
            if(edited!=null&&!l.configuredArm&&!b.dynamicFoot()&&!b.segments.isEmpty()&&edited.equals(b.segments.getLast())&&broken!=null&&broken.equals(b.footBlockPlot())){b.passive=true;l.damaged=true;l.grounded=false;c.setChanged();}
            kept.add(l);continue;
         }
         BuiltLegDriver.releaseFilters(b);detached.add(l);
         var joint=b.joints.get(cut);var pos=BlockPos.containing(joint.parentPlot);
         cuts.add(gap?cut:cut+1);roots.add(rootSplit?joint.child:gap?joint.parent:joint.child);
         if(!gap&&level.isLoaded(pos)&&level.getBlockEntity(pos) instanceof LegJointBlockEntity be&&joint.child.equals(be.child()))be.setChild(null,null,be.mount());
         if(cut>0){
            var prefix=new BuiltLeg(new ArrayList<>(b.joints.subList(0,cut)),new ArrayList<>(b.segments.subList(0,cut)),
               java.util.Arrays.copyOf(b.restPivots,cut),java.util.Arrays.copyOf(b.restAxes,cut),b.restPivots[cut].clone(),
               b.joints.subList(0,cut).stream().anyMatch(j->j.swivel),b.planeNormal,java.util.Arrays.copyOf(b.restOffsets,cut));
            prefix.segmentOffsets=java.util.Arrays.copyOf(b.segmentOffsets,cut);prefix.footPlot=gap?b.joints.get(cut-1).childPlot:joint.parentPlot;prefix.passive=true;
            var fixed=aerowalker.legs.OffsetterSettings.mask(b);aerowalker.legs.OffsetterSettings.restore(prefix,fixed);
            System.arraycopy(b.angles,0,prefix.angles,0,cut);
            kept.add(new LegRuntime(prefix,l.baseYaw,l.order,l.side,l.configuredArm));
         }
      }
      if(detached.isEmpty()){
         LegRuntime.countLegs(c.legs);
         if(edited!=null&&c.legs.stream().anyMatch(l->l.built.passive&&l.built.segments.contains(edited))){
            WalkerSnap.release(c);NativeArmDrive.prepare(c,hull);LegAnchorLinks.prepare(c);
            c.setChanged();c.syncToClients();
         }
         return;
      }
      WalkerSnap.release(c);c.setLegs(kept);c.invalidateGroundSupport();
      for(var h:c.crossFilters)if(h.isValid())h.remove();c.crossFilters.clear();
      NativeArmDrive.prepare(c,hull);LegAnchorLinks.prepare(c);c.jointsReady=BuiltLegDriver.ensureContactFilters(c,level);
      WalkerCargo.update(c,hull);WalkerCargo.updateGrips(c);
      for(int i=0;i<detached.size();i++)WalkerRemnants.storeDetached(level,detached.get(i),roots.get(i),cuts.get(i));
      c.syncToClients();
   }

   private static boolean keepExisting(WalkerCoreBlockEntity be, ServerLevel level, ServerSubLevel hull) {
      pruneBroken(be,level,hull,null,null);
      if (!be.legs.isEmpty()) {
         be.seenEdits = edits();
         be.structureSignature = BuiltLegDriver.signature(be, level, hull);
      }
      return false;
   }

   private static void moveBetween(ServerLevel level, List<BlockPos> plots, BlockPos fromOff, BlockPos toOff) {
      if (!plots.isEmpty()) {
         BlockPos anchor = (BlockPos)plots.get(0);
         BlockPos target = anchor.offset(fromOff).subtract(toOff);
         Set<BlockPos> blocks = new HashSet<>(plots);
         moveWithGlue(level, new SubLevelAssemblyHelper.AssemblyTransform(anchor, target, 0, Rotation.NONE, level), blocks);
      }
   }

   private static BoundingBox3i bounds(Set<BlockPos> blocks) {
      int x0 = Integer.MAX_VALUE;
      int y0 = Integer.MAX_VALUE;
      int z0 = Integer.MAX_VALUE;
      int x1 = Integer.MIN_VALUE;
      int y1 = Integer.MIN_VALUE;
      int z1 = Integer.MIN_VALUE;

      for(BlockPos p : blocks) {
         x0 = Math.min(x0, p.getX());
         y0 = Math.min(y0, p.getY());
         z0 = Math.min(z0, p.getZ());
         x1 = Math.max(x1, p.getX());
         y1 = Math.max(y1, p.getY());
         z1 = Math.max(z1, p.getZ());
      }

      return new BoundingBox3i(x0, y0, z0, x1, y1, z1);
   }

   private interface View {
      BlockState state(BlockPos var1);

      default boolean assemblable(BlockPos pos, BlockState state) {
         return WalkerAssembler.canAssembleState(state);
      }

      default int priority(BlockPos pos){return 1;}
      default @Nullable Direction axle(BlockPos pos) {return null;}

      default int offset(BlockPos pos) {
         return 0;
      }

      default LimbMode mode(BlockPos pos) {
         return LimbMode.LEG;
      }

      default @Nullable Direction lock(BlockPos pos) {
         return null;
      }

      default void checkLimbStart(BlockPos pos) {}

      default boolean joins(BlockPos from, Direction d, BlockPos to) {
         return true;
      }
   }

   private static record JointInfo(BlockPos pos, Direction facing, boolean swivel, double offset, int parentSet, int childSet, @Nullable Direction locked) {
   }

   private static record ChainInfo(List<JointInfo> joints, List<Set<BlockPos>> segments, Vec3 foot, boolean footed, boolean armed, LegFootBlock.Kind footKind, List<Vec3> soleSamples, BlockPos functionalFoot) {
   }

   private static record Planned(ChainInfo chain, Vec3 hingeAxis, double baseYaw, double along, double across, boolean swivel) {
      BlockPos root() {
         return ((JointInfo)this.chain.joints.get(0)).pos;
      }
   }

   private static record Plan(Set<BlockPos> hull, List<Planned> legs, @Nullable String failure) {
      boolean isArm(Planned p) {
         return p.chain.armed || !p.chain.footed && this.legs.stream().anyMatch((q) -> q.chain.footed);
      }

      long walkingLegs() {
         return this.legs.stream().filter((p) -> !this.isArm(p)).count();
      }
   }

   public static record Preview(@Nullable Component problem, List<Set<BlockPos>> parts) {
   }

   private static record Source(int body, BlockPos plot, BlockState state) {
   }

 private static ServerSubLevel splitWithGlue(ServerLevel level,BlockPos anchor,Iterable<BlockPos> cells,BoundingBox3ic box){
  var selected=new java.util.LinkedHashSet<BlockPos>();for(var p:cells)selected.add(p.immutable());
  var snapshot=NativeHoneyGlue.captureMoves(level,selected);
  var child=SubLevelAssemblyHelper.assembleBlocks(level,anchor,selected,box);
  if(child!=null&&!child.isRemoved()){var offset=child.getPlot().getCenterBlock().subtract(anchor);NativeHoneyGlue.transferMoves(level,snapshot,offset);}
  return child;
 }

 static void moveWithGlue(ServerLevel level,SubLevelAssemblyHelper.AssemblyTransform transform,Iterable<BlockPos> cells){
  var selected=new java.util.LinkedHashSet<BlockPos>();for(var p:cells)selected.add(p.immutable());
  var snapshot=NativeHoneyGlue.captureMoves(level,selected);
  SubLevelAssemblyHelper.moveBlocks(level,transform,selected);
  var offset=transform.apply(BlockPos.ZERO);NativeHoneyGlue.transferMoves(level,snapshot,offset);
 }
}
