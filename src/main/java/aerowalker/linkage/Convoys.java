package aerowalker.linkage;

import aerowalker.engine.content.WalkerCoreBlock;
import aerowalker.engine.content.WalkerCoreBlockEntity;
import aerowalker.engine.walker.WalkerTracker;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import dev.ryanhcode.sable.api.sublevel.ServerSubLevelContainer;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.companion.math.Pose3dc;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.SubLevel;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.joml.Vector3d;
import org.joml.Vector3dc;

@EventBusSubscriber(
   modid = "aerowalker"
)
public final class Convoys extends SavedData {
   private static final int FORWARD = 1;
   private static final int BACKWARD = 2;
   private static final int MOVEMENT_KEYS = 13;
   private static final int STOP_GRACE_TICKS = 30;
   private static final int MAX_GAP = 32;
   private static final double CHAIN_SLACK = 0.65;
   private static final int MAX_CHAIN_LENGTH = 6;
   private static final double REEL_STEP = (double)0.25F;
   private static final double MAX_WINCH_STRETCH = 0.45;
   public static final int CHAIN_PAIR_RANGE = 6;
   public static final int WIRELESS_RANGE = 64;
   private final Map<UUID, Link> links = new HashMap<>();
   private final Map<UUID, UUID> outgoing = new HashMap<>();
   private final Map<UUID, Running> running = new HashMap<>();
   private final Map<UUID, Integer> gearLimits = new HashMap<>();
   private final Map<UUID, Long> driveUntil = new HashMap<>();
   private final Map<UUID, Selection> selections = new HashMap<>();
   private final Map<UUID, ChainSelection> chainSelections = new HashMap<>();
   private final Map<UUID, Pivot> pivots = new HashMap<>();
   private BlockPos upgradingMount;

   static Convoys get(ServerLevel level) {
      return (Convoys)level.getDataStorage().computeIfAbsent(new SavedData.Factory<Convoys>(Convoys::new, Convoys::load, (DataFixTypes)null), "aerowalker_convoys");
   }

   static Convoys load(CompoundTag tag, HolderLookup.Provider registries) {
      Convoys result = new Convoys();
      ListTag records = tag.getList("Links", 10);

      for(int i = 0; i < records.size(); ++i) {
         CompoundTag entry = records.getCompound(i);
         Link link = new Link(Convoys.Endpoint.load(entry.getCompound("Ahead")), Convoys.Endpoint.load(entry.getCompound("Trailer")), entry.getBoolean("Physical"), entry.getDouble("Gap"), entry.getDouble("Length"));
         result.add(link);
      }

      ListTag storedPivots = tag.getList("Pivots", 10);

      for(int i = 0; i < storedPivots.size(); ++i) {
         CompoundTag entry = storedPivots.getCompound(i);
         Endpoint controller = Convoys.Endpoint.load(entry.getCompound("Controller"));
         result.pivots.put(controller.walker, new Pivot(controller, new Vec3(entry.getDouble("X"), (double)0.0F, entry.getDouble("Z"))));
      }

      return result;
   }

   public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
      ListTag records = new ListTag();

      for(Link link : this.links.values()) {
         CompoundTag entry = new CompoundTag();
         entry.put("Ahead", link.ahead.save());
         entry.put("Trailer", link.trailer.save());
         entry.putBoolean("Physical", link.physical);
         entry.putDouble("Gap", link.gap);
         entry.putDouble("Length", link.chainLength);
         records.add(entry);
      }

      tag.put("Links", records);
      ListTag storedPivots = new ListTag();

      for(Pivot pivot : this.pivots.values()) {
         CompoundTag entry = new CompoundTag();
         entry.put("Controller", pivot.controller.save());
         entry.putDouble("X", pivot.point.x);
         entry.putDouble("Z", pivot.point.z);
         storedPivots.add(entry);
      }

      tag.put("Pivots", storedPivots);
      return tag;
   }

   boolean add(Link link) {
      if(!SolidChain.allowLink(this,link))return false;

      UUID ahead = link.ahead.walker;
      UUID trailer = link.trailer.walker;
      if (!this.links.containsKey(trailer) && !this.outgoing.containsKey(ahead) && this.at(link.ahead.pos) == null && this.at(link.trailer.pos) == null) {
         for(UUID next = trailer; next != null; next = (UUID)this.outgoing.get(next)) {
            if (next.equals(ahead)) {
               return false;
            }
         }

         this.links.put(trailer, link);
         this.outgoing.put(ahead, trailer);
         this.setDirty();
         return true;
      } else {
         return false;
      }
   }

   Link at(BlockPos pos) {
      for(Link link : this.links.values()) {
         if (link.ahead.pos.equals(pos) || link.trailer.pos.equals(pos)) {
            return link;
         }
      }

      return null;
   }

   boolean unlink(ServerLevel level, BlockPos pos) {
      Link link = this.at(pos);
      if (link == null) {
         return false;
      } else {
         UUID follower = link.trailer.walker;
         this.links.remove(follower);
         this.outgoing.remove(link.ahead.walker);
         this.running.remove(follower);
         WalkerCoreBlockEntity core = WalkerCoreBlockEntity.linked(level.getServer(), follower);
         if (core != null && core.getLevel() == level) {
            core.receiveInput(0, level.getGameTime());
         }

         this.setDirty();
         return true;
      }
   }

   void onMountRemoved(ServerLevel level, BlockPos pos) {
      if (!pos.equals(this.upgradingMount)) {
         this.unlink(level, pos);
      }

   }

   Component release(ServerLevel level, Player player, BlockPos pos) {
      this.clearWrenchSelection(player);
      this.clearChainSelection(player);
      return message(this.unlink(level, pos) ? "unlinked" : "cleared");
   }

   Component wirelessWrench(ServerLevel level, Player player, BlockPos pos, InteractionHand hand, boolean unlink) {
      UUID playerId = player.getUUID();
      if (unlink) {
         return this.release(level, player, pos);
      } else {
         Mounted local = mounted(level, pos);
         if (local == null) {
            return message("needs_hull");
         } else if (this.at(pos) != null) {
            return this.status(pos);
         } else {
            Selection selected = this.clearWrenchSelection(player);
            if (selected != null && selected.expires >= level.getGameTime()) {
               Mounted ahead = resolve(level, selected.ahead, false);
               return ahead == null ? message("pair_again") : this.pair(level, ahead, local, false);
            } else {
               this.clearChainSelection(player);
               this.selections.put(playerId, new Selection(local.endpoint(), level.getGameTime() + 600L));
               if (player instanceof ServerPlayer) {
                  ServerPlayer server = (ServerPlayer)player;
                  PacketDistributor.sendToPlayer(server, new ChainPreviewPayload(local.hull.getUniqueId(), local.visualAnchor(), hand, true), new CustomPacketPayload[0]);
               }

               return message("selected");
            }
         }
      }
   }

   Component chain(ServerLevel level, Player player, BlockPos pos, InteractionHand hand) {
      if (!player.getItemInHand(hand).is(Items.CHAIN)) {
         return message("use_chain");
      } else if (this.at(pos) != null) {
         return this.status(pos);
      } else {
         Mounted mount = mounted(level, pos);
         if (mount == null) {
            return message("needs_hull");
         } else if (level.getBlockState(pos).is((Block)ConvoyModule.CHAIN_WINCH.get())) {
            if (player.isShiftKeyDown()) {
               this.clearChainSelection(player);
               return message("cleared");
            } else {
               this.clearWrenchSelection(player);
               this.chainSelections.put(player.getUUID(), new ChainSelection(mount.endpoint(), hand, level.getGameTime() + 600L));
               if (player instanceof ServerPlayer) {
                  ServerPlayer server = (ServerPlayer)player;
                  PacketDistributor.sendToPlayer(server, new ChainPreviewPayload(mount.hull.getUniqueId(), mount.visualAnchor(), hand, false), new CustomPacketPayload[0]);
               }

               return message("chain_selected");
            }
         } else {
            ChainSelection selected = (ChainSelection)this.chainSelections.get(player.getUUID());
            if (level.getBlockState(pos).is((Block)ConvoyModule.CHAIN_CONNECTOR.get()) && selected != null && selected.hand == hand && selected.expires >= level.getGameTime()) {
               Mounted winch = resolve(level, selected.ahead, true);
               if (winch != null && level.getBlockState(selected.ahead.pos).is((Block)ConvoyModule.CHAIN_WINCH.get())) {
                  Component result = this.pair(level, winch, mount, true);
                  if (this.at(pos) != null) {
                     this.clearChainSelection(player);
                  }

                  return result;
               } else {
                  this.clearChainSelection(player);
                  return message("use_chain");
               }
            } else {
               return message("use_chain");
            }
         }
      }
   }

   private void clearChainSelection(Player player) {
      if (this.chainSelections.remove(player.getUUID()) != null && player instanceof ServerPlayer server) {
         PacketDistributor.sendToPlayer(server, ChainPreviewPayload.clear(), new CustomPacketPayload[0]);
      }

   }

   private Selection clearWrenchSelection(Player player) {
      Selection selection = (Selection)this.selections.remove(player.getUUID());
      if (selection != null && player instanceof ServerPlayer server) {
         PacketDistributor.sendToPlayer(server, ChainPreviewPayload.clear(), new CustomPacketPayload[0]);
      }

      return selection;
   }

   Component attachmentStatus(BlockPos pos) {
      Link link = this.at(pos);
      return link == null ? message("use_chain") : message("reel_status", String.format(Locale.ROOT, "%.2f", link.chainLength), ConvoyHandling.maxGear(link.chainLength) + 1);
   }

   private Component pair(ServerLevel level, Mounted ahead, Mounted local, boolean physical) {
      if(physical&&!SolidChain.allowPair(level,ahead,local))return Component.literal("Chain attachment points must be within six blocks.");

      double span = ahead.anchor(true).distanceTo(local.anchor(false));
      int range = physical ? 6 : 64;
      if (!(span < (double)0.5F) && !(span > (double)range)) {
         if (physical) {
            double var10000 = (double)Mth.clamp(Math.round(span + 0.65), 1L, 12L);
         } else {
            double var11 = (double)0.0F;
         }

         Link link = new Link(ahead.endpoint(), local.endpoint(), physical, physical ? followingGap(span) : (double)4.0F, span);
         if (!this.add(link)) {
            return message("order");
         } else {
            if (physical) {
               ahead.faceOutward(level, true);
               local.faceOutward(level, false);
            }

            return message("linked");
         }
      } else {
         return message("range", range);
      }
   }

   Component status(BlockPos pos) {
      Link link = this.at(pos);
      if (link == null) {
         return message("unpaired");
      } else {
         return link.physical ? this.attachmentStatus(pos) : message("gap", (int)link.gap);
      }
   }

   Component adjustGap(BlockPos pos, int delta) {
      Link link = this.at(pos);
      if (link != null && !link.physical) {
         double gap = Mth.clamp(link.gap + (double)delta, (double)1.0F, (double)32.0F);
         this.links.put(link.trailer.walker, new Link(link.ahead, link.trailer, false, gap, (double)0.0F));
         this.setDirty();
         return message("gap", (int)gap);
      } else {
         return message("unpaired");
      }
   }

   void reel(BlockPos var1, float var2) {
   }

   void setChainLength(Link var1, double var2) {
   }

   WinchChain chainAt(BlockPos pos) {
      Link link = this.at(pos);
      Running state = link == null ? null : (Running)this.running.get(link.trailer.walker);
      return state == null ? null : state.chain;
   }

   void setPivot(Mounted controller, Vec3 point) {
      UUID id = controller.core.walkerId();
      if (point == null) {
         this.pivots.remove(id);
      } else {
         this.pivots.put(id, new Pivot(controller.endpoint(), point));
      }

      this.setDirty();
   }

   void removePivot(BlockPos pos) {
      if (this.pivots.values().removeIf((pivot) -> pivot.controller.pos.equals(pos))) {
         this.setDirty();
      }

   }

   Vec3 customPivot(Mounted var1) {
      return null;
   }

   Vec3 recommendedPivot(Mounted mount) {
      Vector3dc center = mount.hull.getMassTracker().getCenterOfMass();
      Vec3 massCenter = center == null ? Vec3.atCenterOf(mount.core.getBlockPos()) : vectorPosition(center);
      UUID id = mount.core.walkerId();
      UUID follower = (UUID)this.outgoing.get(id);
      if (follower != null && !this.links.containsKey(id)) {
         Link tow = (Link)this.links.get(follower);
         Running state = (Running)this.running.get(follower);
         if (tow.physical && state != null && state.attached && mount.hull.getUniqueId().equals(tow.ahead.hull)) {
            Mounted rear = new Mounted(mount.core, mount.hull, tow.ahead.pos);
            return rear.localAnchor(true).add(Vec3.atLowerCornerOf(rear.facing(true).getNormal()));
         } else {
            return massCenter;
         }
      } else {
         return massCenter;
      }
   }

   private static Vec3 vectorPosition(Vector3dc vec) {
      return new Vec3(vec.x(), vec.y(), vec.z());
   }

   private static double followingGap(double length) {
      return Math.max(0.4, length - 0.65);
   }

   private static Component message(String key, Object... args) {
      return Component.translatable("convoy.aerowalker." + key, args);
   }

   static Mounted mounted(ServerLevel level, BlockPos pos) {
      SubLevel var3 = Sable.HELPER.getContaining(level, pos);
      if (var3 instanceof ServerSubLevel body) {
         if (!body.isRemoved()) {
            BlockPos corePos = WalkerTracker.coreOf(body);
            if (corePos != null) {
               BlockEntity var5 = level.getBlockEntity(corePos);
               if (var5 instanceof WalkerCoreBlockEntity) {
                  WalkerCoreBlockEntity core = (WalkerCoreBlockEntity)var5;
                  if (core.isAssembled()) {
                     return new Mounted(core, body, pos);
                  }
               }
            }

            return null;
         }
      }

      return null;
   }

   private static Mounted resolve(ServerLevel level, Endpoint end, boolean physical) {
      ServerSubLevelContainer container = SubLevelContainer.getContainer(level);
      if (container != null) {
         SubLevel var5 = container.getSubLevel(end.hull);
         if (var5 instanceof ServerSubLevel) {
            ServerSubLevel hull = (ServerSubLevel)var5;
            if (!hull.isRemoved() && level.hasChunkAt(end.pos)) {
               Block block = level.getBlockState(end.pos).getBlock();
               if (block instanceof ConvoyCouplerBlock) {
                  ConvoyCouplerBlock coupler = (ConvoyCouplerBlock)block;
                  if (coupler.physical() != physical) {
                     return null;
                  }
               } else if (!physical || block != ConvoyModule.CHAIN_WINCH.get()) {
                  return null;
               }

               Mounted mounted = mounted(level, end.pos);
               return mounted != null && mounted.hull == hull && mounted.core.walkerId().equals(end.walker) ? mounted : null;
            }
         }
      }

      return null;
   }

   @SubscribeEvent
   public static void tick(LevelTickEvent.Post event) {
      Level var2 = event.getLevel();
      if (var2 instanceof ServerLevel level) {
         get(level).update(level);
      }

   }

   private void update(ServerLevel level) {
      ConvoyLinkRecovery.repair(level);

      long now = level.getGameTime();
      this.selections.entrySet().removeIf((entryx) -> {
         Selection selection = (Selection)entryx.getValue();
         ServerPlayer player = level.getServer().getPlayerList().getPlayer((UUID)entryx.getKey());
         if (player != null && player.level() == level) {
            if (selection.expires >= now && WirelessGapPayload.holdsAdjuster(player) && resolve(level, selection.ahead, false) != null) {
               return false;
            } else {
               PacketDistributor.sendToPlayer(player, ChainPreviewPayload.clear(), new CustomPacketPayload[0]);
               return true;
            }
         } else {
            return true;
         }
      });
      Iterator<Map.Entry<UUID, ChainSelection>> previews = this.chainSelections.entrySet().iterator();

      while(previews.hasNext()) {
         Map.Entry<UUID, ChainSelection> entry = (Map.Entry)previews.next();
         ChainSelection selection = (ChainSelection)entry.getValue();
         ServerPlayer player = level.getServer().getPlayerList().getPlayer((UUID)entry.getKey());
         if (player == null || player.level() != level || selection.expires < now || !player.getItemInHand(selection.hand).is(Items.CHAIN) || resolve(level, selection.ahead, true) == null) {
            if (player != null && player.level() == level) {
               PacketDistributor.sendToPlayer(player, ChainPreviewPayload.clear(), new CustomPacketPayload[0]);
            }

            previews.remove();
         }
      }

      this.driveUntil.values().removeIf((until) -> until < now);
      this.gearLimits.clear();

      for(Link first : this.links.values()) {
         if (!this.links.containsKey(first.ahead.walker)) {
            Mounted leader = resolve(level, first.ahead, first.physical);
            if (leader != null && wantsMovement(leader.core, now)) {
               this.driveUntil.put(first.ahead.walker, now + 30L);
            }

            boolean driving = leader != null && this.driveUntil.containsKey(first.ahead.walker);
            boolean connected = true;
            int maxGear = Integer.MAX_VALUE;

            for(Link link = first; link != null; link = (Link)this.links.get(this.outgoing.get(link.trailer.walker))) {
               connected = this.updateLink(level, link, connected, driving);
               if (connected && link.physical) {
                  maxGear = Math.min(maxGear, ConvoyHandling.maxGear(link.chainLength));
               }
            }

            if (maxGear != Integer.MAX_VALUE) {
               this.gearLimits.put(first.ahead.walker, maxGear);

               for(UUID next = first.trailer.walker; next != null; next = (UUID)this.outgoing.get(next)) {
                  this.gearLimits.put(next, maxGear);
               }
            }
         }
      }

      AirConvoy.sweep(level);
   }

   private static boolean wantsMovement(WalkerCoreBlockEntity core, long now) {
      int keys = now - core.lastInputTime <= 10L ? core.input : core.latchedInput;
      return (keys & 13) != 0 && core.isPowered() && !core.parked;
   }

   private boolean updateLink(ServerLevel level, Link link, boolean connected, boolean driving) {
      Running state = (Running)this.running.computeIfAbsent(link.trailer.walker, (ignored) -> new Running());
      Mounted ahead = resolve(level, link.ahead, link.physical);
      Mounted trailer = resolve(level, link.trailer, link.physical);

      state.driving = false;
      state.attached = false;
      state.towingLimit = (double)1.0F;
      boolean eligible = false;
      double chainLength = link.chainLength;
      if (ahead != null && trailer != null) {
         try {
            if (AirConvoy.attachedUpright(ahead.core) && AirConvoy.attachedUpright(trailer.core)
                  && ahead.anchor(true).distanceTo(trailer.anchor(false)) <= (link.physical ? 24 : 64)) {
               chainLength = AirConvoy.renderLength(link, ahead, trailer);
               eligible = true;
            }
         } catch (Exception ex) {
            AirConvoy.warn(ex);
         }
      }
      if (eligible) {
         state.attached = true;
         if (link.physical) {
            ahead.faceOutward(level, true);
            trailer.faceOutward(level, false);
         }

         Vec3 rear = ahead.anchor(true);
         Vec3 front = trailer.anchor(false);
         Vec3 separation = rear.subtract(front);
         state.span = separation.length();
         List<Vec3> chainPoints = List.of();
         double reach = chainLength;
         double gap = link.gap;
         if (link.physical) {
            if (!ConvoyHandling.closeCoupled(chainLength)) {
               reach = ChainTension.horizontalReach(chainLength, separation.y);
            }

            gap = Math.min(gap, Math.max(0.4, reach - 0.18));
            if (state.chain == null) {
               state.chain = new WinchChain();
            }

            state.chain.tick(level, rear, front, chainLength);
            if (level.getGameTime() % 2L == 0L) {
               chainPoints = state.chain.shape();
            }

            AirConvoy.tension(ahead, trailer, separation, reach, driving || state.reelingIn, link);
            double extension = separation.horizontalDistance() - reach;
            state.towingLimit = Mth.clamp((double)1.0F - (extension + 0.2) * 0.85, 0.2, (double)1.0F);
         }

         if (level.getGameTime() % (long)(state.chain == null ? 4 : 2) == 0L) {
            ConvoyChainPayload.send(level, ahead.hull, trailer.hull, link.physical ? ahead.localAnchor(true) : ahead.visualAnchor(), link.physical ? trailer.localAnchor(false) : trailer.visualAnchor(), !link.physical, chainPoints);
         }

         if (!connected) {
            state.filteredHitch = null;
            return false;
         }

         state.filteredHitch = ConvoyHandling.filterHitch(state.filteredHitch, rear);
         state.frontGap = separation.horizontalDistance() - gap;
         if (state.frontGap <= 0.2) {
            state.reelingIn = false;
         }

         boolean winching = state.reelingIn && separation.horizontalDistance() >= reach - 0.15;
         state.driving = (driving || winching) && state.frontGap > 0.2;
         state.gear = driving ? ahead.core.gear : 0;
         return true;
      }

      state.filteredHitch = null;
      state.chain = null;
      return false;
   }

   private static void applyTension(Mounted ahead, Mounted trailer, Vec3 separation, double length, boolean driving) {
      if (!(separation.horizontalDistance() <= length)) {
         RigidBodyHandle leadBody = RigidBodyHandle.of(ahead.hull);
         RigidBodyHandle trailerBody = RigidBodyHandle.of(trailer.hull);
         if (leadBody.isValid() && trailerBody.isValid()) {
            Vector3d speed = leadBody.getLinearVelocity().sub(trailerBody.getLinearVelocity(), new Vector3d());
            double horizontalSpan = separation.horizontalDistance();
            double separatingSpeed = (speed.x * separation.x + speed.z * separation.z) / horizontalSpan;
            if (driving || !(separatingSpeed <= 0.15)) {
               double inverseMass = ahead.hull.getMassTracker().getInverseMass() + trailer.hull.getMassTracker().getInverseMass();
               Vec3 pull = ChainTension.impulse(separation, new Vec3(speed.x, speed.y, speed.z), length, (double)1.0F / inverseMass);
               if (!(pull.lengthSqr() <= (double)0.0F)) {
                  trailerBody.applyLinearImpulse(vector(pull));
                  leadBody.applyLinearImpulse(vector(pull.scale((double)-1.0F)));
               }
            }
         }
      }
   }

   private static Vector3d vector(Vec3 point) {
      return new Vector3d(point.x, point.y, point.z);
   }

   public static int limitGear(WalkerCoreBlockEntity core, int stockLimit) {
      Level var3 = core.getLevel();
      if (var3 instanceof ServerLevel level) {
         return ConvoyUpgrade.gear(Math.min(stockLimit, (Integer)get(level).gearLimits.getOrDefault(core.walkerId(), stockLimit)), core, stockLimit);
      } else {
         return ConvoyUpgrade.gear(stockLimit, core, stockLimit);
      }
   }

   public static boolean hasPistonControllerAhead(ServerLevel level, UUID trailer) {
      Convoys convoy = get(level);
      Link link = (Link)convoy.links.get(trailer);
      Running state = (Running)convoy.running.get(trailer);
      return link != null && state != null && state.attached;
   }

   public static boolean carriesPistonSignal(ServerLevel level, UUID sender, UUID receiver) {
      Convoys convoy = get(level);

      for(Link link = (Link)convoy.links.get(receiver); link != null; link = (Link)convoy.links.get(link.ahead.walker)) {
         Running state = (Running)convoy.running.get(link.trailer.walker);
         if (state == null || !state.attached) {
            return false;
         }

         if (link.ahead.walker.equals(sender)) {
            return true;
         }
      }

      return false;
   }

   public static <T> T upstreamPistonInput(ServerLevel level, UUID receiver, Function<BlockPos, T> inputAt) {
      Convoys convoy = get(level);

      for(Link link = (Link)convoy.links.get(receiver); link != null; link = (Link)convoy.links.get(link.ahead.walker)) {
         Running state = (Running)convoy.running.get(link.trailer.walker);
         if (state == null || !state.attached) {
            break;
         }

         Mounted sender = resolve(level, link.ahead, link.physical);
         if (sender == null) {
            break;
         }

         T input = (T)inputAt.apply(sender.core.getBlockPos());
         if (input != null) {
            return input;
         }
      }

      return null;
   }

   public static Predicate<SubLevel> terrainExclusions(WalkerCoreBlockEntity core, Predicate<SubLevel> existing) {
      Level var3 = core.getLevel();
      if (var3 instanceof ServerLevel level) {
         Convoys convoys = get(level);
         Link incoming = (Link)convoys.links.get(core.walkerId());
         Link outgoing = (Link)convoys.links.get(convoys.outgoing.get(core.walkerId()));
         if (!shortPhysical(incoming) && !shortPhysical(outgoing)) {
            return existing;
         } else {
            Set<SubLevel> peers = new HashSet<>();
            if (shortPhysical(incoming)) {
               addTerrainPeer(level, incoming.ahead, peers);
            }

            if (shortPhysical(outgoing)) {
               addTerrainPeer(level, outgoing.trailer, peers);
            }

            if (peers.isEmpty()) {
               return existing;
            } else {
               Objects.requireNonNull(peers);
               return existing.or(peers::contains);
            }
         }
      } else {
         return existing;
      }
   }

   private static boolean shortPhysical(Link link) {
      return link != null && link.physical && ConvoyHandling.closeCoupled(link.chainLength);
   }

   private static void addTerrainPeer(ServerLevel level, Endpoint endpoint, Set<SubLevel> peers) {
      Mounted peer = resolve(level, endpoint, true);
      if (peer != null) {
         peers.add(peer.hull);

         for(SubLevel limb : peer.core.sable$getLoadingDependencies()) {
            peers.add(limb);
         }

      }
   }

   public static Vec3 hitchVelocity(WalkerCoreBlockEntity var0, ServerSubLevel var1, Pose3dc var2, Vec3 var3) {
      return var3;
   }

   public static void steer(WalkerCoreBlockEntity var0, ServerSubLevel var1) {
      AirConvoy.beforeSteer(var0, var1);
      GroundConvoyDrive.follow(var0, var1);
   }

   static record Endpoint(UUID walker, UUID hull, BlockPos pos) {
      static Endpoint load(CompoundTag tag) {
         return new Endpoint(tag.getUUID("Walker"), tag.getUUID("Hull"), BlockPos.of(tag.getLong("Pos")));
      }

      CompoundTag save() {
         CompoundTag tag = new CompoundTag();
         tag.putUUID("Walker", this.walker);
         tag.putUUID("Hull", this.hull);
         tag.putLong("Pos", this.pos.asLong());
         return tag;
      }
   }

   static record Link(Endpoint ahead, Endpoint trailer, boolean physical, double gap, double chainLength) {
   }

   private static record Selection(Endpoint ahead, long expires) {
   }

   private static record ChainSelection(Endpoint ahead, InteractionHand hand, long expires) {
   }

   private static record Pivot(Endpoint controller, Vec3 point) {
   }

   static record Mounted(WalkerCoreBlockEntity core, ServerSubLevel hull, BlockPos pos) {
      Endpoint endpoint() {
         return new Endpoint(this.core.walkerId(), this.hull.getUniqueId(), this.pos.immutable());
      }

      Direction facing(boolean var1) {
         return FlexibleChain.actualFacing(this);
      }

      Vec3 localAnchor(boolean rear) {
         BlockState state = this.hull.getLevel().getBlockState(this.pos);
         double inset = state.is((Block)ConvoyModule.CHAIN_WINCH.get()) ? 0.44 : (state.is((Block)ConvoyModule.CHAIN_CONNECTOR.get()) ? 0.22 : 0.07);
         return Vec3.atCenterOf(this.pos).add(Vec3.atLowerCornerOf(this.facing(rear).getNormal()).scale(inset));
      }

      void faceOutward(ServerLevel var1, boolean var2) {
      }

      Vec3 anchor(boolean rear) {
         return this.hull.logicalPose().transformPosition(this.localAnchor(rear));
      }

      Vec3 visualAnchor() {
         return ConvoyCouplerBlock.visualAnchor(this.pos, this.hull.getLevel().getBlockState(this.pos));
      }

      Vec3 center() {
         return this.hull.logicalPose().transformPosition(Vec3.atCenterOf(this.core.getBlockPos()));
      }

      Vec3 forward() {
         return this.hull.logicalPose().transformNormal(Vec3.atLowerCornerOf(((Direction)this.core.getBlockState().getValue(WalkerCoreBlock.FACING)).getNormal()));
      }
   }

   private static final class Running {
      Vec3 filteredHitch;
      double frontGap;
      boolean driving;
      int gear;
      double towingLimit = (double)1.0F;
      boolean attached;
      double span;
      double reelTravel;
      boolean reelingIn;
      WinchChain chain;
   }
}
