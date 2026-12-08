package aerowalker.engine.walker;

import aerowalker.engine.content.WalkerCoreBlockEntity;
import dev.ryanhcode.sable.sublevel.SubLevel;
import java.util.Collection;
import java.util.HashSet;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.jetbrains.annotations.Nullable;

public final class WalkerTracker {
   private static final Map<UUID, BlockPos> CORES = new ConcurrentHashMap<>();
   private static final Map<UUID, Located> BY_ID = new ConcurrentHashMap<>();

   public static void trackId(UUID walkerId, Level level, BlockPos corePos) {
      BY_ID.put(walkerId, new Located(level.dimension(), corePos.immutable()));
   }

   public static @Nullable Located find(UUID walkerId) {
      return (Located)BY_ID.get(walkerId);
   }

   private WalkerTracker() {
   }

   public static void track(SubLevel subLevel, BlockPos corePos) {
      CORES.put(subLevel.getUniqueId(), corePos.immutable());
   }

   public static void forget(BlockPos corePos) {
      Collection var10000 = CORES.values();
      Objects.requireNonNull(corePos);
      var10000.removeIf(corePos::equals);
      BY_ID.values().removeIf((l) -> l.pos.equals(corePos));
   }

   public static @Nullable BlockPos coreOf(SubLevel subLevel) {
      BlockPos pos=CORES.get(subLevel.getUniqueId());
      if(pos!=null && subLevel instanceof dev.ryanhcode.sable.sublevel.ServerSubLevel server){
         var level=server.getLevel();
         if(level.isLoaded(pos)&&(!(level.getBlockEntity(pos) instanceof WalkerCoreBlockEntity c)||c.isRemoved()
             || dev.ryanhcode.sable.Sable.HELPER.getContaining(level,pos)!=subLevel)){
            CORES.remove(subLevel.getUniqueId(),pos);return null;
         }
      }
      return pos;
   }

   public static @Nullable WalkerCoreBlockEntity owner(Level level, UUID body) {
      for(BlockPos pos:new HashSet<>(CORES.values())){
         if(!level.isLoaded(pos)||!(level.getBlockEntity(pos) instanceof WalkerCoreBlockEntity c)||c.isRemoved())continue;
         if(c.legs.stream().anyMatch(l->l.built.segments.contains(body)))return c;
         var root=dev.ryanhcode.sable.Sable.HELPER.getContaining(level,pos);
         if(root!=null&&root.getUniqueId().equals(body))return c;
      }
      return null;
   }

   public static boolean isWalkerBody(Level level, UUID body) {
      BlockPos tracked=CORES.get(body);
      var hull=tracked==null||!level.isLoaded(tracked)?null:dev.ryanhcode.sable.Sable.HELPER.getContaining(level,tracked);
      if (hull!=null && hull.getUniqueId().equals(body) && level.getBlockEntity(tracked) instanceof WalkerCoreBlockEntity c && !c.isRemoved()) {
         return true;
      } else {
         for(BlockPos core : new HashSet<>(CORES.values())) {
            if (level.isLoaded(core)) {
               BlockEntity var5 = level.getBlockEntity(core);
               if (var5 instanceof WalkerCoreBlockEntity) {
                  WalkerCoreBlockEntity be = (WalkerCoreBlockEntity)var5;

                  for(LegRuntime leg : be.legs) {
                     if (leg.built.segments.contains(body)) {
                        return true;
                     }
                  }
               }
            }
         }

         return false;
      }
   }

   public static void clear() {
      CORES.clear();
      BY_ID.clear();
   }

   public static record Located(ResourceKey<Level> level, BlockPos pos) {
   }
}
