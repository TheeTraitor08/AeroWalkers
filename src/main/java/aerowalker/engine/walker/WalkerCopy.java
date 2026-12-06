package aerowalker.engine.walker;

import dev.ryanhcode.sable.api.schematic.SubLevelSchematicSerializationContext;
import dev.ryanhcode.sable.api.schematic.SubLevelSchematicSerializationContext.Type;
import java.util.UUID;
import java.util.function.Function;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

public final class WalkerCopy {
   private WalkerCopy() {
   }

   public static void remapCore(CompoundTag tag, Function<UUID, @Nullable Vec3> shift, Function<UUID, @Nullable UUID> map) {
      ListTag kept = new ListTag();

      for(Tag t : tag.getList("legs", 10)) {
         CompoundTag leg = (CompoundTag)t;
         CompoundTag built = leg.getCompound("built");
         boolean whole = true;

         for(Tag j0 : built.getList("joints", 10)) {
            CompoundTag j = (CompoundTag)j0;
            whole &= move(j, "pp", (Vec3)shift.apply(j.getUUID("parent"))) & move(j, "cp", (Vec3)shift.apply(j.getUUID("child")));
            whole &= remap(j, "parent", map) & remap(j, "child", map);
         }

         ListTag segments = built.getList("segments", 10);
         CompoundTag offs = built.getCompound("segOffsets");

         for(int i = 0; i < segments.size(); ++i) {
            Vec3 d = (Vec3)shift.apply(segments.getCompound(i).getUUID("id"));
            if (d == null) {
               whole = false;
            } else {
               move(offs, "o" + i, d.scale((double)-1.0F));
               if (i == segments.size() - 1) {
                  move(built, "footPlot", d);
                  if(built.contains("functionalFootPlot"))move(built,"functionalFootPlot",d);
               }
            }
         }

         for(Tag s0 : segments) {
            whole &= remap((CompoundTag)s0, "id", map);
         }

         if (whole) {
            kept.add(leg);
         }
      }

      tag.put("legs", kept);
   }

   public static void freshCopy(CompoundTag tag) {
      tag.remove("walkerId");

      for(Tag t : tag.getList("legs", 10)) {
         ((CompoundTag)t).putBoolean("grounded", false);
         ((CompoundTag)t).putBoolean("swing", false);
      }

      tag.putBoolean("flying", false);
   }

   public static void schematicCore(CompoundTag tag, SubLevelSchematicSerializationContext.Type when) {
      SubLevelSchematicSerializationContext ctx = SubLevelSchematicSerializationContext.getCurrentContext();
      if (ctx != null && ctx.getType() == when && tag.contains("legs")) {
         remapCore(tag, (id) -> {
            Vec3 d = shiftOf(ctx, id);
            return d != null ? d : Vec3.ZERO;
         }, (id) -> {
            SubLevelSchematicSerializationContext.SchematicMapping m = ctx.getMapping(id);
            return m != null ? m.newUUID() : id;
         });
         if (ctx.getType() == Type.PLACE) {
            freshCopy(tag);
         }

      }
   }

   public static void schematicJoint(CompoundTag tag, SubLevelSchematicSerializationContext.Type when) {
      SubLevelSchematicSerializationContext ctx = SubLevelSchematicSerializationContext.getCurrentContext();
      if (ctx != null && ctx.getType() == when && tag.hasUUID("child")) {
         SubLevelSchematicSerializationContext.SchematicMapping m = ctx.getMapping(tag.getUUID("child"));
         if (m != null) {
            tag.putUUID("child", m.newUUID());
         }

      }
   }

   private static @Nullable Vec3 shiftOf(SubLevelSchematicSerializationContext ctx, UUID id) {
      SubLevelSchematicSerializationContext.SchematicMapping m = ctx.getMapping(id);
      if (m == null) {
         return null;
      } else {
         BlockPos moved = (BlockPos)m.transform().apply(BlockPos.ZERO);
         return moved == null ? null : Vec3.atLowerCornerOf(moved);
      }
   }

   private static boolean move(CompoundTag tag, String key, @Nullable Vec3 d) {
      if (d == null) {
         return false;
      } else {
         tag.putDouble(key + "x", tag.getDouble(key + "x") + d.x);
         tag.putDouble(key + "y", tag.getDouble(key + "y") + d.y);
         tag.putDouble(key + "z", tag.getDouble(key + "z") + d.z);
         return true;
      }
   }

   private static boolean remap(CompoundTag tag, String key, Function<UUID, @Nullable UUID> map) {
      if (!tag.hasUUID(key)) {
         return true;
      } else {
         UUID mapped = (UUID)map.apply(tag.getUUID(key));
         if (mapped == null) {
            return false;
         } else {
            tag.putUUID(key, mapped);
            return true;
         }
      }
   }
}
