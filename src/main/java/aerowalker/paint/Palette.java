package aerowalker.paint;

public final class Palette {
 private static final int[] DYES={0xf9fffe,0xf9801d,0xc74ebd,0x3ab3da,0xfed83d,0x80c71f,0xf38baa,0x474f52,0x9d9d97,0x169c9c,0x8932b8,0x3c44aa,0x835432,0x5e7c16,0xb02e26,0x1d1d21};
 public static final int SIZE=44;
 public static int rgb(int n){if(n<=0||n>=SIZE)return 0xffffff;if(n<=16)return DYES[n-1];int v=n-17;return ((v/9)*112+31)<<16|(((v/3)%3)*112+31)<<8|((v%3)*112+31);}
 public static int mix(int old,int dye){int next=Math.max(0,Math.min(15,dye))+1;if(old==0||old==next)return next;int a=rgb(old),b=rgb(next),r=((a>>16&255)+(b>>16&255))/2,g=((a>>8&255)+(b>>8&255))/2,bl=((a&255)+(b&255))/2;int best=1,error=Integer.MAX_VALUE;for(int i=1;i<SIZE;i++){int c=rgb(i),dr=(c>>16&255)-r,dg=(c>>8&255)-g,db=(c&255)-bl,e=dr*dr+dg*dg+db*db;if(e<error){error=e;best=i;}}return best;}
}
