package aerowalker.engine.client;

import aerowalker.engine.ModContent;
import aerowalker.engine.content.JetMountBlock;
import aerowalker.engine.content.JetMountBlockEntity;
import com.simibubi.create.AllSpecialTextures;
import net.createmod.catnip.outliner.Outliner;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.HitResult.Type;
import net.neoforged.neoforge.client.event.ClientTickEvent;

public final class MountOutlineClient {
   private static final Object OUTLINE = new Object();

   private MountOutlineClient() {
   }

   public static void onClientTick(ClientTickEvent.Post event) {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player != null && mc.level != null && mc.screen == null) {
         boolean foot = mc.player.isHolding((Item)ModContent.JET_FOOT_ITEM.get()) || mc.player.isHolding((Item)ModContent.CLIMBING_FOOT_ITEM.get());
         LocalPlayer var10000 = mc.player;
         boolean var3 = false;
         if (foot || var3) {
            HitResult var5 = mc.hitResult;
            if (var5 instanceof BlockHitResult) {
               BlockHitResult hit = (BlockHitResult)var5;
               if (hit.getType() == Type.BLOCK) {
                  BlockState state = mc.level.getBlockState(hit.getBlockPos());
                  if (!(state.getBlock() instanceof JetMountBlock)) {
                     return;
                  }

                  BlockEntity var7 = mc.level.getBlockEntity(hit.getBlockPos());
                  if (var7 instanceof JetMountBlockEntity) {
                     JetMountBlockEntity mount = (JetMountBlockEntity)var7;
                     boolean empty = mount.attachment() == JetMountBlockEntity.Attachment.NONE;
                     if (var3) {
                        if (empty) {
                           return;
                        }
                     } else if (!empty) {
                        return;
                     }

                     AABB plate = state.getShape(mc.level, hit.getBlockPos()).bounds().move(hit.getBlockPos());
                     Outliner.getInstance().showAABB(OUTLINE, plate).colored(6645867).lineWidth(0.0625F).withFaceTexture(AllSpecialTextures.SELECTION);
                     return;
                  }

                  return;
               }
            }
         }

      }
   }
}
