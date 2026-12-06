package aerowalker.engine.walker;

import aerowalker.engine.content.LegFootBlock;
import aerowalker.engine.core.JointChain;
import dev.ryanhcode.sable.api.physics.constraint.PhysicsConstraintHandle;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaterniond;

public final class BuiltLeg implements aerowalker.legs.FixedOffsetLeg {
   public final List<Joint> joints;
   public final List<UUID> segments;
   public final double[][] restPivots;
   public final double[][] restAxes;
   public final double[] restFoot;
   public double[] standFoot;
   public final boolean hasSwivel;
   public final double[] restOffsets;
   public final Vec3 planeNormal;
   public Vec3 footPlot;
   public @Nullable Vec3 functionalFootPlot;
   public transient boolean functionalFootChecked;
   public transient boolean staticFoot;
   public transient List<BlockPos> functionalFootCells=List.of();
   public List<Vec3> soleSamples = List.of();
   public boolean dynamicFoot() { return !soleSamples.isEmpty(); }
   public LegFootBlock.Kind footKind;
   public boolean footKindKnown;
   public boolean passive;
   public Vec3[] segmentOffsets;
   public final JointChain chain;
   public final double[] angles;
   public final List<PhysicsConstraintHandle> contactFilters;
   public @Nullable double[] lastAppliedAngles;
   public @Nullable Vec3[] prevDesired;
   public @Nullable Quaterniond[] prevDesiredRot;

   public BlockPos footBlockPlot() {
      return BlockPos.containing(functionalFootPlot!=null?functionalFootPlot:footPlot.add(0,.5,0));
   }

   public BuiltLeg(List<Joint> joints, List<UUID> segments, double[][] restPivots, double[][] restAxes, double[] restFoot, boolean hasSwivel, Vec3 planeNormal, double[] restOffsets) {
      this.footPlot = Vec3.ZERO;
      this.footKind = LegFootBlock.Kind.NORMAL;
      this.footKindKnown = true;
      this.segmentOffsets = new Vec3[0];
      this.contactFilters = new ArrayList();
      this.joints = joints;
      this.segments = segments;
      this.restPivots = restPivots;
      this.restAxes = restAxes;
      this.restFoot = restFoot;
      this.hasSwivel = hasSwivel;
      this.planeNormal = planeNormal;
      this.restOffsets = restOffsets.length == joints.size() ? restOffsets : new double[joints.size()];
      boolean[] swivel = new boolean[joints.size()];

      for(int i = 0; i < swivel.length; ++i) {
         swivel[i] = ((Joint)joints.get(i)).swivel;
      }

      this.chain = JointChain.forLeg(restPivots, restAxes, restFoot, swivel, this.restOffsets);
      this.angles = this.chain.preferred();
      boolean posed = false;

      for(double o : this.restOffsets) {
         posed |= o != (double)0.0F;
      }

      if (posed) {
         double[][] pts = this.chain.forward((double[])this.restOffsets.clone(), (double[][])null);
         this.standFoot = pts[pts.length - 1];
      } else {
         this.standFoot = restFoot;
      }

   }

   public CompoundTag save() {
      CompoundTag tag = new CompoundTag();
      ListTag js = new ListTag();

      for(Joint j : this.joints) {
         CompoundTag t = new CompoundTag();
         t.putUUID("parent", j.parent);
         t.putUUID("child", j.child);
         putVec(t, "pp", j.parentPlot);
         putVec(t, "cp", j.childPlot);
         putVec(t, "ax", j.axis);
         t.putBoolean("swivel", j.swivel);
         js.add(t);
      }

      tag.put("joints", js);
      ListTag segs = new ListTag();

      for(UUID u : this.segments) {
         CompoundTag t = new CompoundTag();
         t.putUUID("id", u);
         segs.add(t);
      }

      tag.put("segments", segs);
      ListTag rest = new ListTag();

      for(int i = 0; i < this.restPivots.length; ++i) {
         CompoundTag t = new CompoundTag();
         putArr(t, "p", this.restPivots[i]);
         putArr(t, "a", this.restAxes[i]);
         rest.add(t);
      }

      tag.put("rest", rest);
      putArr(tag, "foot", this.restFoot);
      tag.putBoolean("hasSwivel", this.hasSwivel);
      CompoundTag offs0 = new CompoundTag();

      for(int i = 0; i < this.restOffsets.length; ++i) {
         offs0.putDouble("r" + i, this.restOffsets[i]);
      }

      tag.put("restOffsets", offs0);
      putVec(tag, "plane", this.planeNormal);
      putVec(tag, "footPlot", this.footPlot);
      if(functionalFootPlot!=null)putVec(tag,"functionalFootPlot",functionalFootPlot);
      ListTag sole = new ListTag(); for (Vec3 p : soleSamples) { CompoundTag t = new CompoundTag(); putVec(t,"p",p); sole.add(t); } tag.put("dynamicSole",sole);
      tag.putString("footKind", this.footKind.name());
      if(passive)tag.putBoolean("passive",true);
      CompoundTag offs = new CompoundTag();

      for(int i = 0; i < this.segmentOffsets.length; ++i) {
         putVec(offs, "o" + i, this.segmentOffsets[i]);
      }

      offs.putInt("n", this.segmentOffsets.length);
      tag.put("segOffsets", offs);
      CompoundTag ang = new CompoundTag();

      for(int i = 0; i < this.angles.length; ++i) {
         ang.putDouble("a" + i, this.angles[i]);
      }

      tag.put("angles", ang);
      if(!aw$fixedMask.isEmpty())tag.putLongArray("AerowalkerFixedOffsetsV2",aw$fixedMask.toLongArray());
      return tag;
   }

   public static BuiltLeg load(CompoundTag tag) {
      List<Joint> joints = new ArrayList<>();

      for(Tag t0 : tag.getList("joints", 10)) {
         CompoundTag t = (CompoundTag)t0;
         joints.add(new Joint(t.getUUID("parent"), t.getUUID("child"), getVec(t, "pp"), getVec(t, "cp"), getVec(t, "ax"), t.getBoolean("swivel")));
      }

      List<UUID> segments = new ArrayList<>();

      for(Tag t0 : tag.getList("segments", 10)) {
         segments.add(((CompoundTag)t0).getUUID("id"));
      }

      ListTag rest = tag.getList("rest", 10);
      double[][] pivots = new double[rest.size()][];
      double[][] axes = new double[rest.size()][];

      for(int i = 0; i < rest.size(); ++i) {
         pivots[i] = getArr(rest.getCompound(i), "p");
         axes[i] = getArr(rest.getCompound(i), "a");
      }

      CompoundTag offs0 = tag.getCompound("restOffsets");
      double[] restOffsets = new double[joints.size()];

      for(int i = 0; i < restOffsets.length; ++i) {
         restOffsets[i] = offs0.getDouble("r" + i);
      }

      BuiltLeg leg = new BuiltLeg(joints, segments, pivots, axes, getArr(tag, "foot"), tag.getBoolean("hasSwivel"), getVec(tag, "plane"), restOffsets);
      leg.passive=tag.getBoolean("passive");
      leg.footPlot = getVec(tag, "footPlot");
      if(tag.contains("functionalFootPlot"))leg.functionalFootPlot=getVec(tag,"functionalFootPlot");
      var samples=new ArrayList<Vec3>(); for (Tag t : tag.getList("dynamicSole",10)) { if(samples.size()>=25)break; samples.add(getVec((CompoundTag)t,"p")); } leg.soleSamples=List.copyOf(samples);
      if(leg.dynamicFoot()){leg.chain.lockJoint(leg.angles.length-1,0);leg.chain.refreshLegLimits(leg.restOffsets);}
      leg.footKindKnown = false;
      if (tag.contains("footKind")) {
         try {
            leg.footKind = LegFootBlock.Kind.valueOf(tag.getString("footKind"));
            leg.footKindKnown = true;
         } catch (IllegalArgumentException var12) {
         }
      }

      CompoundTag offs = tag.getCompound("segOffsets");
      leg.segmentOffsets = new Vec3[offs.getInt("n")];

      for(int i = 0; i < leg.segmentOffsets.length; ++i) {
         leg.segmentOffsets[i] = getVec(offs, "o" + i);
      }

      CompoundTag ang = tag.getCompound("angles");

      for(int i = 0; i < leg.angles.length; ++i) {
         if (ang.contains("a" + i)) {
            leg.angles[i] = ang.getDouble("a" + i);
         }
      }

      if(tag.contains("AerowalkerFixedOffsetsV2"))aerowalker.legs.OffsetterSettings.restore(leg,java.util.BitSet.valueOf(tag.getLongArray("AerowalkerFixedOffsetsV2")));else if(tag.contains("AerowalkerFixedOffsets"))aerowalker.legs.OffsetterSettings.restore(leg,java.util.BitSet.valueOf(new long[]{Integer.toUnsignedLong(tag.getInt("AerowalkerFixedOffsets"))}));
      return leg;
   }

   private static void putVec(CompoundTag t, String k, Vec3 v) {
      putArr(t, k, new double[]{v.x, v.y, v.z});
   }

   private static Vec3 getVec(CompoundTag t, String k) {
      double[] a = getArr(t, k);
      return new Vec3(a[0], a[1], a[2]);
   }

   private static void putArr(CompoundTag t, String k, double[] a) {
      t.putDouble(k + "x", a[0]);
      t.putDouble(k + "y", a[1]);
      t.putDouble(k + "z", a[2]);
   }

   private static double[] getArr(CompoundTag t, String k) {
      return new double[]{t.getDouble(k + "x"), t.getDouble(k + "y"), t.getDouble(k + "z")};
   }

   public static final class Joint {
      public final UUID parent;
      public final UUID child;
      public final Vec3 parentPlot;
      public final Vec3 childPlot;
      public final Vec3 axis;
      public final boolean swivel;

      public Joint(UUID parent, UUID child, Vec3 parentPlot, Vec3 childPlot, Vec3 axis, boolean swivel) {
         this.parent = parent;
         this.child = child;
         this.parentPlot = parentPlot;
         this.childPlot = childPlot;
         this.axis = axis;
         this.swivel = swivel;
      }
   }

 public void aw$refreshStandFoot(){var p=chain.forward(restOffsets.clone(),null);standFoot=p[p.length-1].clone();}
 private java.util.BitSet aw$fixedMask=new java.util.BitSet();
 public java.util.BitSet aw$offsetMask(){return aw$fixedMask;}
 public void aw$offsetMask(java.util.BitSet mask){aw$fixedMask=(java.util.BitSet)mask.clone();}

}
