package aerowalker.client;
import aerowalker.animation.AnimationProgram;
import com.simibubi.create.foundation.gui.AllIcons;
import com.simibubi.create.foundation.gui.widget.IconButton;
import net.createmod.catnip.gui.AbstractSimiScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import java.util.function.Consumer;
import java.util.Arrays;

public final class ArmCurveScreen extends AbstractSimiScreen {
 private static final int W=314,H=206,GX=37,GY=35,GW=250,GH=100,N=AnimationProgram.NODES;
 private final int[] original,curve;private final int lo,hi;private final Consumer<int[]> done;private int selected=-1;
 public static void open(int[] curve,int lo,int hi,Consumer<int[]> done){Minecraft.getInstance().setScreen(new ArmCurveScreen(curve,lo,hi,done));}
 private ArmCurveScreen(int[] c,int min,int max,Consumer<int[]> done){super(Component.literal("Arm animation"));this.done=done;original=c.clone();curve=c.clone();lo=min;hi=max;}
 @Override protected void init(){setWindowSize(W,H);super.init();
  icon(7,182,AllIcons.I_REFRESH,"Reset values",()->Arrays.fill(curve,0));
  icon(137,182,AllIcons.I_CONFIG_BACK,"Cancel",this::onClose);icon(249,182,AllIcons.I_CONFIRM,"Apply settings",()->done.accept(curve.clone()));
 }
 private void icon(int x,int y,AllIcons icon,String label,Runnable action){IconButton b=new IconButton(guiLeft+x,guiTop+y,icon);b.setToolTip(Component.literal(label));b.withCallback(action);addRenderableWidget(b);}
 private int px(int i){return guiLeft+GX+(int)Math.round(GW*i/(double)N);}
 private int py(double angle){return guiTop+GY+GH-(int)Math.round(GH*(angle-lo)/Math.max(1.,hi-lo));}
 private int bounded(int v){return Math.max(lo,Math.min(hi,v));}
 private int node(double x){return Math.floorMod((int)Math.round(N*(x-guiLeft-GX)/GW),N);}
 private boolean graph(double x,double y){return x>=guiLeft+GX-8&&x<=guiLeft+GX+GW+8&&y>=guiTop+GY-5&&y<=guiTop+GY+GH+5;}
 private void setAngle(double y){if(selected>=0)curve[selected]=bounded((int)Math.round(lo+(hi-lo)*(1-(y-guiTop-GY)/GH)));}
 @Override public boolean mouseClicked(double x,double y,int button){if(button==0&&graph(x,y)){selected=node(x);setAngle(y);return true;}return super.mouseClicked(x,y,button);}
 @Override public boolean mouseDragged(double x,double y,int b,double dx,double dy){if(b==0&&selected>=0){setAngle(y);return true;}return super.mouseDragged(x,y,b,dx,dy);}
 @Override public boolean mouseReleased(double x,double y,int b){if(selected>=0){selected=-1;return true;}return super.mouseReleased(x,y,b);}
 @Override public boolean mouseScrolled(double x,double y,double dx,double dy){if(graph(x,y)&&dy!=0){int i=node(x);curve[i]=bounded(curve[i]+(dy>0?1:-1)*(Screen.hasShiftDown()?5:1));return true;}return super.mouseScrolled(x,y,dx,dy);}
 @Override public void onClose(){done.accept(original.clone());}
 @Override protected void renderWindow(GuiGraphics g,int mx,int my,float partial){int x=guiLeft,y=guiTop;WorkshopUi.frame(g,font,"Arm walking curve",x,y,W,H,"arm_curve");WorkshopUi.panel(g,x+5,y+26,W-10,134,WorkshopUi.COPPER);WorkshopUi.inset(g,x+GX-3,y+GY-3,GW+6,GH+6);
  for(int i=0;i<=N;i++){int xx=px(i);g.fill(xx,y+GY,xx+1,y+GY+GH,0xff64575b);if(i%2==0)WorkshopUi.text(g,font,(i*100/N)+"%",xx,y+GY+GH+5,WorkshopUi.PAPER);}
  if(lo<=0&&hi>=0)g.fill(x+GX,py(0),x+GX+GW,py(0)+1,0xffa39783);
  g.drawString(font,hi+"°",x+7,y+GY,WorkshopUi.PAPER,false);g.drawString(font,lo+"°",x+7,y+GY+GH-8,WorkshopUi.PAPER,false);
  int lastY=py(bounded(curve[0]));for(int j=1;j<=GW;j++){int yy=py(bounded((int)Math.round(AnimationProgram.sample(curve,j/(double)GW))));g.fill(x+GX+j-1,Math.min(lastY,yy),x+GX+j+1,Math.max(lastY,yy)+1,WorkshopUi.GOLD);lastY=yy;}
  int hover=graph(mx,my)?node(mx):-1;for(int i=0;i<=N;i++){int yy=py(bounded(curve[i%N]));WorkshopUi.panel(g,px(i)-3,yy-4,7,9,i%N==hover?0xfffbe4ae:WorkshopUi.GOLD);}
  if(hover>=0)WorkshopUi.text(g,font,"Node "+(hover+1)+": "+curve[hover]+"°",x+W/2,y+GY+GH+15,WorkshopUi.PAPER);
  g.drawString(font,"Reset",x+29,y+187,WorkshopUi.PAPER,false);g.drawString(font,"Cancel",x+159,y+187,WorkshopUi.PAPER,false);g.drawString(font,"Apply",x+271,y+187,WorkshopUi.PAPER,false);
 }
}
