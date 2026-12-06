package aerowalker.engine.network;

import aerowalker.engine.WalkerAdvancements;
import aerowalker.engine.content.PilotControlsBlockEntity;
import aerowalker.engine.content.PilotStation;
import aerowalker.engine.content.RemoteControllerItem;
import aerowalker.engine.content.WalkerCoreBlockEntity;
import aerowalker.engine.walker.WalkerBrain;
import aerowalker.engine.walker.WalkerFlight;
import aerowalker.engine.walker.WalkerFuel;
import aerowalker.engine.walker.WalkerTracker;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.sublevel.SubLevel;
import io.netty.buffer.ByteBuf;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import org.jetbrains.annotations.Nullable;

public record WalkerControlPayload(BlockPos controls, int keys, byte roll, byte pitch, int limbs, byte turn, byte source, String module) implements CustomPacketPayload {
   public static final byte BLOCK = 0;
   public static final byte MAIN_HAND = 1;
   public static final byte OFF_HAND = 2;
   public static final byte PANEL = 3;
   public static final int COUNTS = 16384;
   public static final CustomPacketPayload.Type<WalkerControlPayload> TYPE = new CustomPacketPayload.Type(ResourceLocation.fromNamespaceAndPath("aerowalker", "walker_control"));
   public static final StreamCodec<ByteBuf, WalkerControlPayload> STREAM_CODEC = StreamCodec.of((buf, m) -> {
      BlockPos.STREAM_CODEC.encode(buf, m.controls);
      ByteBufCodecs.VAR_INT.encode(buf, m.keys);
      buf.writeByte(m.roll);
      buf.writeByte(m.pitch);
      ByteBufCodecs.VAR_INT.encode(buf, m.limbs);
      buf.writeByte(m.turn);
      buf.writeByte(m.source);
      ByteBufCodecs.STRING_UTF8.encode(buf, m.module);
   }, (buf) -> new WalkerControlPayload((BlockPos)BlockPos.STREAM_CODEC.decode(buf), (Integer)ByteBufCodecs.VAR_INT.decode(buf), buf.readByte(), buf.readByte(), (Integer)ByteBufCodecs.VAR_INT.decode(buf), buf.readByte(), buf.readByte(), (String)ByteBufCodecs.STRING_UTF8.decode(buf)));
   private static final Map<UUID, int[]> REMOTE_POWERED = new HashMap<>();

   public WalkerControlPayload(BlockPos controls, int keys, byte roll, byte pitch) {
      this(controls, keys, roll, pitch, 0, (byte)0);
   }

   public WalkerControlPayload(BlockPos controls, int keys, byte roll, byte pitch, int limbs, byte turn) {
      this(controls, keys, roll, pitch, limbs, turn, (byte)0, "");
   }

   public static int limbs(int limb, int up, int fwd) {
      return limb & 7 | (up & 16383) << 3 | (fwd & 16383) << 17;
   }

   public static int countsMoved(int now, int was) {
      return now - was << 18 >> 18;
   }

   public static void clear() {
      REMOTE_POWERED.clear();
   }

   public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
      return TYPE;
   }

   public static void handle(WalkerControlPayload msg, IPayloadContext ctx) {
      ctx.enqueueWork(() -> {
         Player patt0$temp = ctx.player();
         if (patt0$temp instanceof ServerPlayer player) {
            apply(msg, player);
         }

      });
   }

   public static void apply(WalkerControlPayload msg, ServerPlayer player) {
      if (msg.source == 0) {
         block(msg, player);
      } else {
         remote(msg, player);
      }

   }

   private static void block(WalkerControlPayload msg, ServerPlayer player) {
      Level level = player.level();
      double dist = Sable.HELPER.distanceSquaredWithSubLevels(level, player.position(), Vec3.atCenterOf(msg.controls));
      if (!(dist > (double)144.0F)) {
         BlockEntity var7 = level.getBlockEntity(msg.controls);
         PilotControlsBlockEntity var10000;
         if (var7 instanceof PilotControlsBlockEntity) {
            PilotControlsBlockEntity c = (PilotControlsBlockEntity)var7;
            var10000 = c;
         } else {
            var10000 = null;
         }

         PilotControlsBlockEntity station = var10000;
         WalkerCoreBlockEntity core;
         if (station != null && station.linkedWalker != null) {
            core = linkedCore(player, station.linkedWalker, msg.keys);
         } else {
            core = null;
            SubLevel sub = Sable.HELPER.getContaining(level, msg.controls);
            BlockPos corePos = sub != null ? WalkerTracker.coreOf(sub) : null;
            if (corePos != null && level.getBlockEntity(corePos) instanceof WalkerCoreBlockEntity be && be.isAssembled()) {
               core = be;
            }
         }

         if (station != null) {
            station.receive(player, msg.keys, core != null, core != null && core.isPowered(), core != null ? Math.round(Math.abs(core.walkerRpm())) : 0, jetJump(core));
         }

         sendStatus(player,core);
         if (core != null) {
            drive(msg, player, core);
         } else if ((msg.keys & 255) != 0 && (station == null || station.linkedWalker == null)) {
            player.displayClientMessage(Component.translatable("aerowalker.controls.no_walker"), true);
         }

      }
   }

   private static void sendStatus(ServerPlayer player,@Nullable WalkerCoreBlockEntity core) {
      float speed=0;
      if(core!=null&&Sable.HELPER.getContaining(player.level(),core.getBlockPos()) instanceof dev.ryanhcode.sable.sublevel.ServerSubLevel hull){
         var body=dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle.of(hull);
         if(body!=null&&body.isValid()) {var v=body.getLinearVelocity(new org.joml.Vector3d());speed=(float)Math.hypot(v.x,v.z);if(!Float.isFinite(speed))speed=0;}
      }

      PacketDistributor.sendToPlayer(player,new PilotStatusPayload(core!=null,core!=null&&core.isPowered(),core==null?0:Math.round(Math.abs(core.walkerRpm())),jetJump(core),core!=null&&core.isCalcifer(),speed,core==null?0f:(float)core.jetHeat),new CustomPacketPayload[0]);
   }
   private static void remote(WalkerControlPayload msg, ServerPlayer player) {
      Level level = player.level();
      PilotStation station;
      BlockPos at;
      if (msg.source != 1 && msg.source != 2) return;
         ItemStack stack = player.getItemInHand(msg.source == 2 ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND);
         station = stack.getItem() instanceof RemoteControllerItem ? RemoteControllerItem.station(stack, (int[])REMOTE_POWERED.computeIfAbsent(player.getUUID(), (id) -> new int[1])) : null;
         at = player.blockPosition();

      if (station != null) {
         WalkerCoreBlockEntity core = station.linkedWalker() == null ? null : linkedCore(player, station.linkedWalker(), msg.keys);
         UUID var10003 = player.getUUID();
         Objects.requireNonNull(station);
         station.setPoweredKeys(PilotStation.redstone(level, at, var10003, station::frequency, msg.keys, station.poweredKeys()));
         station.showKeys(msg.keys);

         sendStatus(player,core);
         if (core != null) {
            drive(msg, player, core);
         }

      }
   }

   private static @Nullable WalkerCoreBlockEntity linkedCore(ServerPlayer player, UUID id, int keys) {
      WalkerCoreBlockEntity core = WalkerCoreBlockEntity.linked(player.server, id);
      if (core != null && !core.isAssembled()) {
         core = null;
      }

      if (core == null && (keys & 255) != 0) {
         player.displayClientMessage(Component.translatable("aerowalker.link.not_found"), true);
      }

      return core;
   }

   private static boolean jetJump(@Nullable WalkerCoreBlockEntity core) {
      return core != null && !core.isCalcifer() && !core.flying && aerowalker.Propulsion.canFly(core) && WalkerFuel.hasLava(core) && !WalkerFlight.flooded(core, core.walking());
   }

   private static void drive(WalkerControlPayload msg, ServerPlayer player, WalkerCoreBlockEntity core) {
      aerowalker.ControlState.manual(core);

      core.receiveInput(msg.keys, player.level().getGameTime());
      WalkerAdvancements.piloting(player, core, msg.keys);
      double max = WalkerBrain.MAX_LEAN;
      core.receiveLean(Math.max(-max, Math.min(max, Math.toRadians((double)msg.roll))), Math.max(-max, Math.min(max, Math.toRadians((double)msg.pitch))));
      if (msg.turn != 0) {
         if(!((msg.limbs&7)>0&&aerowalker.legs.SpatialArms.supports(aerowalker.engine.walker.WalkerLimbs.limb(core,msg.limbs&7))))core.receiveTurn(Math.toRadians((double)msg.turn / (double)10.0F));
      }

      core.receiveLimb(Math.min(4, msg.limbs & 7), msg.limbs >> 3 & 16383, msg.limbs >> 17 & 16383);
      core.pilotYaw = player.getYRot();

      int limb=msg.limbs&7;if(limb>0&&msg.turn!=0)aerowalker.legs.SpatialArms.scroll(core,limb,msg.turn/10d);
   }
}
