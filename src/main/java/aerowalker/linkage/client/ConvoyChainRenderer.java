package aerowalker.linkage.client;

import aerowalker.linkage.ChainGeometry;
import aerowalker.linkage.ChainPreviewPayload;
import aerowalker.linkage.ConvoyChainPayload;
import aerowalker.linkage.ConvoyCouplerBlock;
import aerowalker.linkage.ConvoyModule;
import aerowalker.linkage.WirelessGapPayload;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.api.sublevel.ClientSubLevelContainer;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.ClientSubLevel;
import dev.ryanhcode.sable.sublevel.SubLevel;
import java.util.ArrayList;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.client.renderer.RenderType;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.createmod.catnip.outliner.Outliner;
import net.createmod.catnip.theme.Color;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.util.Mth;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.HitResult.Type;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.common.EventBusSubscriber.Bus;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent.Stage;
import org.joml.Quaternionf;

@EventBusSubscriber(
   modid = "aerowalker",
   value = {Dist.CLIENT}
)
public final class ConvoyChainRenderer {
   private static final int SHAPE_SEGMENTS = 24;
   private static final Map<UUID, Snapshot> CHAINS = new HashMap<>();
   private static final Color GREEN = new Color(10411635);
   private static final Color AMBER = new Color(16763238);
   private static final Color RED = new Color(16740721);
   private static ClientLevel world;
   private static ChainPreviewPayload preview;

   static void receive(ConvoyChainPayload packet) {
      aerowalker.linkage.ChainWalkway.receive(net.minecraft.client.Minecraft.getInstance().level,packet);

      Minecraft mc = Minecraft.getInstance();
      ClientLevel level = mc.level;
      if (level != null) {
         reset(level);
         Snapshot last = (Snapshot)CHAINS.get(packet.trailer());
         long time = level.getGameTime();
         double tick = (double)((float)time + mc.getTimer().getGameTimeDeltaPartialTick(false));
         boolean sameLink = last != null && packet.ahead().equals(last.packet.ahead()) && packet.wireless() == last.packet.wireless() && packet.rearMount().equals(last.packet.rearMount()) && packet.frontMount().equals(last.packet.frontMount());
         List<Vec3> targetShape = packet.wireless() ? List.of() : sampledShape(packet.chainPoints());
         CHAINS.put(packet.trailer(), new Snapshot(packet, time, tick, sameLink ? last.shape(tick) : targetShape, targetShape));
      }
   }

   private static List<Vec3> sampledShape(List<Vec3> points) {
      List<Vec3> result = new ArrayList<>(23);

      for(int i = 1; i < 24; ++i) {
         result.add(ChainGeometry.offsetAt(points, (double)i / (double)24.0F));
      }

      return result;
   }

   private static void reset(ClientLevel level) {
      if (level != world) {
         world = level;
         CHAINS.clear();
         preview = null;
      }
   }

   @SubscribeEvent
   public static void render(RenderLevelStageEvent event) {
      if (event.getStage() == Stage.AFTER_BLOCK_ENTITIES) {
         Minecraft mc = Minecraft.getInstance();
         reset(mc.level);
         if (world != null) {
            CHAINS.values().removeIf((snapshotx) -> world.getGameTime() - snapshotx.received > 12L);
            PoseStack pose = event.getPoseStack();
            Vec3 camera = event.getCamera().getPosition();
            ClientSubLevelContainer container = SubLevelContainer.getContainer(world);
            if (container != null) {
               float partialTick = event.getPartialTick().getGameTimeDeltaPartialTick(false);

               for(Snapshot snapshot : CHAINS.values()) {
                  ConvoyChainPayload chain = snapshot.packet;
                  if (!chain.wireless()) {
                     SubLevel var11 = container.getSubLevel(chain.ahead());
                     if (var11 instanceof ClientSubLevel) {
                        ClientSubLevel leader = (ClientSubLevel)var11;
                        var11 = container.getSubLevel(chain.trailer());
                        if (var11 instanceof ClientSubLevel) {
                           ClientSubLevel trailer = (ClientSubLevel)var11;
                           Vec3 rear = leader.renderPose(partialTick).transformPosition(chain.rearMount());
                           Vec3 front = trailer.renderPose(partialTick).transformPosition(chain.frontMount());
                           double tick = (double)((float)world.getGameTime() + partialTick);
                           draw(mc, pose, camera, snapshot.path(tick, rear, front));
                        }
                     }
                  }
               }

            }
         }
      }
   }

   @SubscribeEvent
   public static void linkingParticles(ClientTickEvent.Post event) {
      Minecraft mc = Minecraft.getInstance();
      reset(mc.level);
      if (world != null && mc.player != null && !mc.isPaused()) {
         ClientSubLevelContainer container = SubLevelContainer.getContainer(world);
         if (container != null) {
            boolean wrench = WirelessGapPayload.holdsAdjuster(mc.player);
            if (wrench) {
               for(Snapshot snapshot : CHAINS.values()) {
                  ConvoyChainPayload chain = snapshot.packet;
                  if (chain.wireless() && world.getGameTime() - snapshot.received <= 12L) {
                     SubLevel var9 = container.getSubLevel(chain.ahead());
                     if (var9 instanceof ClientSubLevel) {
                        ClientSubLevel leader = (ClientSubLevel)var9;
                        var9 = container.getSubLevel(chain.trailer());
                        if (var9 instanceof ClientSubLevel) {
                           ClientSubLevel trailer = (ClientSubLevel)var9;
                           Vec3 start = leader.logicalPose().transformPosition(chain.rearMount());
                           Vec3 end = trailer.logicalPose().transformPosition(chain.frontMount());
                           signal(chain.trailer(), start, end, GREEN);
                        }
                     }
                  }
               }
            }

            if (preview != null && mc.hitResult != null) {
               SubLevel var12 = container.getSubLevel(preview.hull());
               if (var12 instanceof ClientSubLevel) {
                  ClientSubLevel source = (ClientSubLevel)var12;
                  if (preview.wireless()) {
                     if (!wrench) {
                        return;
                     }
                  } else if (!mc.player.getItemInHand(preview.hand()).is(Items.CHAIN)) {
                     return;
                  }

                  showPreview(mc.hitResult, source);
                  return;
               }
            }

         }
      }
   }

   private static void showPreview(HitResult hit, ClientSubLevel source) {
      Vec3 start = source.logicalPose().transformPosition(preview.start());
      Vec3 end = Sable.HELPER.projectOutOfSubLevel(world, hit.getLocation());
      Color color = AMBER;
      int range = preview.wireless() ? 64 : 8;
      if (hit instanceof BlockHitResult block) {
         if (block.getType() == Type.BLOCK) {
            BlockPos pos = block.getBlockPos();
            BlockState state = world.getBlockState(pos);
            ConvoyCouplerBlock counterpart = preview.wireless() ? (ConvoyCouplerBlock)ConvoyModule.CHAIN_CONNECTOR.get() : (ConvoyCouplerBlock)ConvoyModule.CHAIN_CONNECTOR.get();
            if (state.is(counterpart)) {
               color = RED;
               SubLevel var11 = Sable.HELPER.getContaining(world, pos);
               if (var11 instanceof ClientSubLevel) {
                  ClientSubLevel target = (ClientSubLevel)var11;
                  if (target != source && !hasLink(target.getUniqueId(), pos)) {
                     Vec3 anchor = target.logicalPose().transformPosition(ConvoyCouplerBlock.visualAnchor(pos, state));
                     double span = start.distanceTo(anchor);
                     if (span >= (double)0.5F && span <= (double)range) {
                        color = GREEN;
                        end = anchor;
                     }
                  }
               }
            }
         }
      }

      Vec3 toward = end.subtract(start);
      if (toward.lengthSqr() > (double)(range * range)) {
         end = start.add(toward.normalize().scale((double)range));
      }

      signal((UUID)null, start, end, color);
   }

   private static boolean hasLink(UUID hull, BlockPos pos) {
      for(Snapshot snapshot : CHAINS.values()) {
         ConvoyChainPayload packet = snapshot.packet;
         if (hull.equals(packet.ahead()) && pos.equals(BlockPos.containing(packet.rearMount())) || hull.equals(packet.trailer()) && pos.equals(BlockPos.containing(packet.frontMount()))) {
            return true;
         }
      }

      return false;
   }

   private static void signal(UUID link, Vec3 start, Vec3 end, Color color) {
      double span = start.distanceTo(end);
      if (Double.isFinite(span) && !(span < 0.02) && !(span > (double)64.5F)) {
         mark(link, -1, start, 0.3F, color);
         mark(link, -2, end, color == GREEN ? 0.3F : 0.12F, color);
         if (color == GREEN) {
            for(int i = 1; (double)i < span; ++i) {
               mark(link, i, start.lerp(end, (double)i / span), 0.12F, color);
            }
         }

         DustParticleOptions dust = new DustParticleOptions(color.asVectorF(), 1.0F);
         int count = Mth.clamp(Mth.ceil(span), 3, 16);

         for(int i = 0; i < count; ++i) {
            Vec3 point = start.lerp(end, (double)world.random.nextFloat());
            world.addParticle(dust, point.x, point.y, point.z, (double)0.0F, (double)0.0F, (double)0.0F);
         }

      }
   }

   private static void mark(UUID link, int index, Vec3 point, float width, Color color) {
      Outliner.getInstance().chaseAABB(new Marker(link, index), new AABB(point, point)).colored(color).lineWidth(width).disableLineNormals();
   }

   @SubscribeEvent(
      priority = EventPriority.HIGH
   )
   public static void scrollWireless(InputEvent.MouseScrollingEvent var0) {
   }

   private static void draw(Minecraft mc,PoseStack pose,Vec3 camera,List<Vec3> points){
  if(mc.level==null||points.size()<2)return;
  Vec3 a0=points.get(0),b0=points.get(points.size()-1);Vec3 along=b0.subtract(a0);if(along.lengthSqr()<1e-6)return;Vec3 embed=along.normalize().scale(.25);points=List.of(a0.subtract(embed),b0.add(embed));
  double[] cumulative=new double[points.size()];for(int i=1;i<points.size();i++)cumulative[i]=cumulative[i-1]+points.get(i-1).distanceTo(points.get(i));
  double length=cumulative[cumulative.length-1];if(!Double.isFinite(length)||length<.02||length>40)return;
  int count=Math.max(1,(int)Math.ceil(length));var state=Blocks.CHAIN.defaultBlockState();var dispatcher=mc.getBlockRenderer();var model=dispatcher.getBlockModel(state);var consumer=mc.renderBuffers().bufferSource().getBuffer(RenderType.cutoutMipped());
  for(int i=0;i<count;i++){
   Vec3 a=chainPoint(points,cumulative,length*i/count),b=chainPoint(points,cumulative,length*(i+1)/count);Vec3 delta=b.subtract(a);double size=delta.length();if(size<.001)continue;Vec3 dir=delta.scale(1/size),middle=a.add(b).scale(.5),p=middle.subtract(camera);
   pose.pushPose();pose.translate(p.x,p.y,p.z);pose.mulPose(new Quaternionf().rotationTo(0,1,0,(float)dir.x,(float)dir.y,(float)dir.z));pose.scale(1,(float)size,1);pose.translate(-.5,-.5,-.5);
   dispatcher.getModelRenderer().renderModel(pose.last(),consumer,state,model,1,1,1,LevelRenderer.getLightColor(mc.level,BlockPos.containing(middle)),0);pose.popPose();
  }
  mc.renderBuffers().bufferSource().endBatch(RenderType.cutoutMipped());
   }
   private static Vec3 chainPoint(List<Vec3> points,double[] cumulative,double d){for(int i=1;i<cumulative.length;i++)if(d<=cumulative[i])return points.get(i-1).lerp(points.get(i),Math.max(0,Math.min(1,(d-cumulative[i-1])/Math.max(.00001,cumulative[i]-cumulative[i-1]))));return points.get(points.size()-1);}

   private static record Snapshot(ConvoyChainPayload packet, long received, double blendStart, List<Vec3> previousShape, List<Vec3> targetShape) {
      List<Vec3> shape(double tick) {
         double alpha = Mth.clamp((tick - this.blendStart) / (double)2.0F, (double)0.0F, (double)1.0F);
         if (alpha >= (double)1.0F) {
            return this.targetShape;
         } else {
            int count = this.targetShape.size();
            List<Vec3> shape = new ArrayList<>(count);

            for(int i = 0; i < count; ++i) {
               shape.add(((Vec3)this.previousShape.get(i)).lerp((Vec3)this.targetShape.get(i), alpha));
            }

            return shape;
         }
      }

      List<Vec3> path(double tick, Vec3 winch, Vec3 connector) {
         List<Vec3> offsets = this.shape(tick);
         List<Vec3> path = new ArrayList<>(offsets.size() + 2);
         path.add(winch);

         for(int i = 0; i < offsets.size(); ++i) {
            double fraction = (double)(i + 1) / (double)(offsets.size() + 1);
            path.add(winch.lerp(connector, fraction).add((Vec3)offsets.get(i)));
         }

         path.add(connector);
         return path;
      }
   }

   private static record Marker(UUID link, int index) {
   }

   @EventBusSubscriber(
      modid = "aerowalker",
      value = {Dist.CLIENT},
      bus = Bus.MOD
   )
   public static final class Setup {
      @SubscribeEvent
      public static void setup(FMLClientSetupEvent event) {
         ConvoyChainPayload.clientReceiver = ConvoyChainRenderer::receive;
         ChainPreviewPayload.receiver = (packet) -> {
            ConvoyChainRenderer.reset(Minecraft.getInstance().level);
            ConvoyChainRenderer.preview = packet.hull() == null ? null : packet;
         };
      }

      @SubscribeEvent
      public static void screens(RegisterMenuScreensEvent var0) {
      }

      @SubscribeEvent
      public static void renderers(EntityRenderersEvent.RegisterRenderers event) {
         event.registerBlockEntityRenderer((BlockEntityType)ConvoyModule.CHAIN_WINCH_ENTITY.get(), ChainWinchRenderer::new);
      }

      @SubscribeEvent
      public static void models(ModelEvent.RegisterAdditional event) {
         event.register(ChainWinchRenderer.DRUM);
      }
   }
}
