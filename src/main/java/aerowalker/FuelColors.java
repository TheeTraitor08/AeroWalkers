package aerowalker;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
public final class FuelColors {
 public static final IntegerProperty FLAME=IntegerProperty.create("flame",0,11);
 private static final int[] RGB={0xff9b28,0xffbb53,0xffd36b,0x69b8ff,0x8ab9ff,0xffd75b,0x98c9ff,0xe78c40,0xc1ddff,0x6197ff,0x87cfff,0x57ff35};
 public static int code(int color){for(int i=0;i<RGB.length;i++)if(RGB[i]==color)return i;return 0;}
 public static int exhaust(int code, boolean sealed){return sealed&&code==0?0x49aaff:rgb(code);}
 public static int rgb(int code){return RGB[Math.max(0,Math.min(RGB.length-1,code))];}
}
