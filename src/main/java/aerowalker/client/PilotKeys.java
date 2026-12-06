package aerowalker.client;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
public final class PilotKeys {
 public static KeyMapping get(int i){var o=Minecraft.getInstance().options;return switch(i){case 0->o.keyUse;case 1->o.keyAttack;case 2->o.keyDrop;case 3->o.keyInventory;case 4->o.keyUp;case 5->o.keyLeft;case 6->o.keyDown;case 7->o.keyRight;default->o.keyUse;};}
}
