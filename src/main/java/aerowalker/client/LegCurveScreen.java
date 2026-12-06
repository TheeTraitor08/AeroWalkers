package aerowalker.client;
import aerowalker.animation.*;
import com.simibubi.create.foundation.gui.AllIcons;
import com.simibubi.create.foundation.gui.widget.IconButton;
import net.createmod.catnip.gui.AbstractSimiScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import java.util.function.Consumer;
import java.util.Arrays;

public final class LegCurveScreen extends AbstractSimiScreen {
 private static final int W=354,H=229,GX=42,GY=55,GW=280,GH=100,N=AnimationProgram.NODES;
 private static final String[] NAMES={"Walking","Swimming","Jet flight"};
 private final LegCurveProfile original;private final int[] values,defaults;private final int lo,hi;private final Consumer<LegCurveProfile> done;private int selected=-1,mode=0,mask;private IconButton override,overrideOff;
 public static void open(LegCurveProfile p,int lo,int hi,Consumer<LegCurveProfile> done){Minecraft.getInstance().setScreen(new LegCurveScreen(p,lo,hi,done));}
 private LegCurveScreen(LegCurveProfile p,int min,int max,Consumer<LegCurveProfile> done){super(Component.literal("Leg animation"));original=p;values=p.values().clone();defaults=p.defaults().clone();mask=p.enabled();lo=min;hi=max;this.done=done;}
 @Override protected void init(){setWindowSize(W,H);super.init();icon(7,204,AllIcons.I_REFRESH,"Reset current curve",()->{System.arraycopy(defaults,mode*N,values,mode*N,N);mask&=~(1<<mode);updateOverride();});override=new IconButton(guiLeft+93,guiTop+204,AllIcons.I_CONFIRM);overrideOff=new IconButton(guiLeft+93,guiTop+204,AllIcons.I_MTD_CLOSE);for(IconButton b:new IconButton[]{override,overrideOff}){b.withCallback(()->{mask^=1<<mode;updateOverride();});addRenderableWidget(b); }updateOverride();icon(192,204,AllIcons.I_CONFIG_BACK,"Cancel",this::onClose);icon(284,204,AllIcons.I_CONFIRM,"Apply",()->done.accept(original.update(mask,values)));}
 private void icon(int x,int y,AllIcons icon,String label,Runnable action){IconButton b=new IconButton(guiLeft+x,guiTop+y,icon);b.setToolTip(Component.literal(label));b.withCallback(action);addRenderableWidget(b);}
 private void updateOverride(){if(override!=null){override.visible=override.active=enabled();overrideOff.visible=overrideOff.active=!enabled();override.setToolTip(Component.literal("Override: ON"));overrideOff.setToolTip(Component.literal("Override: OFF"));}}
 private boolean enabled(){return (mask&(1<<mode))!=0;}
 private int bounded(int v){return Math.max(lo,Math.min(hi,v));}
 private int px(int i){return guiLeft+GX+(int)Math.round(GW*i/(double)N);}
 private int py(double a){return guiTop+GY+GH-(int)Math.round(GH*(a-lo)/Math.max(1.,hi-lo));}
 private int node(double x){return Math.floorMod((int)Math.round(N*(x-guiLeft-GX)/GW),N);}
 private boolean graph(double x,double y){return x>=guiLeft+GX-6&&x<=guiLeft+GX+GW+6&&y>=guiTop+GY-5&&y<=guiTop+GY+GH+5;}
 private void setAngle(double y){if(selected>=0)values[mode*N+selected]=bounded((int)Math.round(lo+(hi-lo)*(1-(y-guiTop-GY)/GH)));}
 @Override public boolean mouseClicked(double x,double y,int b){if(b==0&&y>=guiTop+24&&y<guiTop+45&&x>=guiLeft+5&&x<guiLeft+W-5){mode=Math.floorMod(mode+(x<guiLeft+W/2?-1:1),3);selected=-1;updateOverride();return true;}if(b==0&&enabled()&&graph(x,y)){selected=node(x);setAngle(y);return true;}return super.mouseClicked(x,y,b);}
 @Override public boolean mouseDragged(double x,double y,int b,double dx,double dy){if(b==0&&selected>=0){setAngle(y);return true;}return super.mouseDragged(x,y,b,dx,dy);}
 @Override public boolean mouseReleased(double x,double y,int b){if(selected>=0){selected=-1;return true;}return super.mouseReleased(x,y,b);}
 @Override public boolean mouseScrolled(double x,double y,double dx,double dy){if(dy==0)return super.mouseScrolled(x,y,dx,dy);if(graph(x,y)&&enabled()){int i=mode*N+node(x);values[i]=bounded(values[i]+(dy>0?1:-1)*(Screen.hasShiftDown()?5:1));return true;}if(x>=guiLeft&&x<guiLeft+W&&y>=guiTop&&y<guiTop+H){mode=Math.floorMod(mode+(dy>0?-1:1),3);selected=-1;updateOverride();return true;}return super.mouseScrolled(x,y,dx,dy);}
 @Override public void onClose(){done.accept(original);}
 @Override protected void renderWindow(GuiGraphics g,int mx,int my,float partial){int x=guiLeft,y=guiTop;WorkshopUi.frame(g,font,"Leg animation",x,y,W,H,"leg_curve");WorkshopUi.panel(g,x+5,y+24,W-10,21,WorkshopUi.COPPER);WorkshopUi.text(g,font,"<     "+NAMES[mode]+"  ("+(mode+1)+"/3)     >",x+W/2,y+30,WorkshopUi.PAPER);
  WorkshopUi.panel(g,x+5,y+48,W-10,145,WorkshopUi.COPPER);WorkshopUi.inset(g,x+GX-3,y+GY-3,GW+6,GH+6);
  for(int i=0;i<=N;i++){int xx=px(i);g.fill(xx,y+GY,xx+1,y+GY+GH,0xff64575b);if(i%2==0)WorkshopUi.text(g,font,(i*100/N)+"%",xx,y+GY+GH+5,WorkshopUi.PAPER);}
  if(lo<=0&&hi>=0)g.fill(x+GX,py(0),x+GX+GW,py(0)+1,0xffa39783);g.drawString(font,hi+"°",x+7,y+GY,WorkshopUi.PAPER,false);g.drawString(font,lo+"°",x+7,y+GY+GH-8,WorkshopUi.PAPER,false);
  int[] active=Arrays.copyOfRange(enabled()?values:defaults,mode*N,(mode+1)*N);int color=enabled()?WorkshopUi.GOLD:0xff9eb8a7;int last=py(bounded(active[0]));for(int i=1;i<=GW;i++){int yy=py(bounded((int)Math.round(AnimationProgram.sample(active,i/(double)GW))));g.fill(x+GX+i-1,Math.min(last,yy),x+GX+i+1,Math.max(last,yy)+1,color);last=yy;}
  for(int i=0;i<=N;i++){int yy=py(bounded(active[i%N]));WorkshopUi.panel(g,px(i)-3,yy-4,7,9,color);}
  if(enabled())WorkshopUi.text(g,font,"Custom curve",x+W/2,y+171,WorkshopUi.PAPER);
  int hover=graph(mx,my)?node(mx):-1;if(hover>=0)WorkshopUi.text(g,font,"Node "+(hover+1)+": "+active[hover]+"°",x+W/2,y+181,WorkshopUi.PAPER);
  g.drawString(font,"Override",x+115,y+209,WorkshopUi.PAPER,false);g.drawString(font,"Reset",x+29,y+209,WorkshopUi.PAPER,false);g.drawString(font,"Cancel",x+214,y+209,WorkshopUi.PAPER,false);g.drawString(font,"Apply",x+306,y+209,WorkshopUi.PAPER,false);
 }
}
