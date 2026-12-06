package aerowalker.client;

import com.simibubi.create.foundation.gui.AllIcons;
import com.simibubi.create.foundation.gui.widget.IconButton;
import com.simibubi.create.foundation.gui.widget.ScrollInput;
import aerowalker.legs.TuningPackets;
import aerowalker.legs.ContactSuspension;
import net.createmod.catnip.gui.AbstractSimiScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;
import java.util.ArrayList;
import java.util.List;
import java.util.function.IntFunction;

public final class LimbTunerScreen extends AbstractSimiScreen {
 private static final int W=244,H=237;
 private final TuningPackets.Values initial;
 private final boolean suspensionPage;
 private ScrollInput pageButton;
 private ScrollInput curveButton;
 private int[] curve;private aerowalker.animation.LegCurveProfile legCurves;
 private record Row(String name,DragInput input,IntFunction<String> label,int x,int y,int w,int min,int max,boolean choice){}
 private final List<Row> rows=new ArrayList<>();
 private static final String[] GAITS={"Automatic","Digitigrade","Spider-like","Wave","Bipedal","Crab","Quadruped","Tripod","Crawl","Trot","Gallop"};
 private static final String[] DIRS={"Core facing","North","East","South","West"};
 public static void open(TuningPackets.Values v){Minecraft.getInstance().setScreen(new LimbTunerScreen(v));}
 private LimbTunerScreen(TuningPackets.Values v){this(v,false);}
 private LimbTunerScreen(TuningPackets.Values v,boolean suspensionPage){super(Component.literal("Tuner"));initial=v;this.suspensionPage=suspensionPage&&!v.joint();curve=v.curve().clone();legCurves=v.legCurves();}
 @Override protected void init(){
  setWindowSize(W,H);super.init();rows.clear();curveButton=null;pageButton=null;
  if(initial.joint()){
   row("Rest angle",-90,90,initial.rest(),65,28,114,v->v+"°",false);
   row("Minimum angle",-175,175,initial.min(),5,72,114,v->v+"°",false);
   row("Maximum angle",-175,175,initial.max(),125,72,114,v->v+"°",false);
   row("Limb type",0,1,initial.style(),5,116,114,v->v==0?"Leg":"Arm",true);
   row("Joint speed",50,150,initial.stride(),5,160,114,v->v+"%",false);
   row("Responsiveness",50,150,initial.lift(),125,160,114,v->v+"%",false);
  }else if(suspensionPage){
   var t=initial.suspension();
   row("Suspension",50,150,t.stiffness(),5,28,114,v->v+"%",false);
   row("Damping",50,150,t.damping(),125,28,114,v->v+"%",false);
   row("Weight shift",0,150,t.transfer(),5,72,114,v->v+"%",false);
   row("Landing cushion",0,150,t.landing(),125,72,114,v->v+"%",false);
  }else{
   row("Walk Style",0,GAITS.length-1,initial.style()==1?4:Math.max(0,initial.style()-(initial.style()>1?1:0)),5,28,114,v->GAITS[v],true);
   row("Walking direction",0,4,initial.rest(),125,28,114,v->v==0&&calcifer()?"Calcifer":DIRS[v],true);
   row("Stride length",50,150,initial.stride(),5,72,114,v->v+"%",false);
   row("Step height",50,150,initial.lift(),125,72,114,v->v+"%",false);
   row("Step frequency",50,150,initial.cycle(),5,116,114,v->v+"%",false);
   row("Arm speed",25,400,initial.armSpeed(),125,116,114,v->v+"%",false);

  }
  if(initial.joint()){curveButton=new ScrollInput(guiLeft+125,guiTop+116,114,40){@Override public boolean mouseClicked(double x,double y,int button){if(!active||!visible||button!=0||x<guiLeft+125||x>=guiLeft+239||y<guiTop+116||y>=guiTop+156)return false;editCurve();return true;}};curveButton.titled(Component.literal("Edit animation curve"));addRenderableWidget(curveButton);rows.get(3).input().calling(v->refreshMode());refreshMode();}
  if(!initial.joint()){
   pageButton=new ScrollInput(guiLeft+5,guiTop+160,234,40){@Override public boolean mouseClicked(double x,double y,int button){if(!active||!visible||button!=0||x<guiLeft+5||x>=guiLeft+239||y<guiTop+160||y>=guiTop+200)return false;var v=snapshot();if(v!=null)Minecraft.getInstance().setScreen(new LimbTunerScreen(v,!suspensionPage));return true;}};
   pageButton.titled(Component.literal(suspensionPage?"Walk Style":"Suspension settings"));addRenderableWidget(pageButton);
  }
  icon(7,214,AllIcons.I_REFRESH,"Reset values",this::reset);
  icon(104,214,AllIcons.I_CONFIG_BACK,"Cancel",this::onClose);
  icon(177,214,AllIcons.I_CONFIRM,"Apply settings",this::apply);
 }
 private void icon(int x,int y,AllIcons icon,String label,Runnable action){IconButton b=new IconButton(guiLeft+x,guiTop+y,icon);b.setToolTip(Component.literal(label));b.withCallback(action);addRenderableWidget(b);}
 private void row(String name,int min,int max,int state,int x,int y,int w,IntFunction<String> label,boolean choice){
  DragInput in=new DragInput(guiLeft+x+6,guiTop+y+5,w-12,17,min,max,choice);
  in.withRange(min,max+1).titled(Component.literal(name)).format(n->Component.literal(label.apply(n))).withShiftStep(max-min>20?5:1).setState(state);
  rows.add(new Row(name,in,label,x,y,w,min,max,choice));addRenderableWidget(in);
 }
 private static final class DragInput extends ScrollInput {
  private final int sx,sy,sw,sh,lo,hi;private final boolean choice;
  DragInput(int x,int y,int w,int h,int lo,int hi,boolean choice){super(x,y,w,h);sx=x;sy=y;sw=w;sh=h;this.lo=lo;this.hi=hi;this.choice=choice;}
  private void drag(double x){setState(lo+(int)Math.round((hi-lo)*Math.max(0,Math.min(1,(x-sx-5)/(sw-10.0)))));}
  @Override public boolean mouseClicked(double x,double y,int button){if(!active||!visible||x<sx||x>=sx+sw||y<sy||y>=sy+sh||button<0||button>1)return false;if(choice){int delta=button==1||x<sx+sw/2.0?-1:1;setState(lo+Math.floorMod(getState()-lo+delta,hi-lo+1));}else drag(x);return true;}
  @Override public boolean mouseDragged(double x,double y,int button,double dx,double dy){if(!active||!visible||choice||button!=0)return false;drag(x);return true;}
 }
 private void refreshMode(){if(curveButton==null||rows.size()<4)return;curveButton.visible=true;curveButton.active=true;}
 private void editCurve(){var v=snapshot();if(v==null)return;if(v.style()==1)ArmCurveScreen.open(v.curve(),v.min(),v.max(),edited->open(new TuningPackets.Values(v.pos(),v.joint(),v.physical(),v.stride(),v.lift(),v.cycle(),v.style(),v.min(),v.max(),v.rest(),edited,v.armSpeed(),v.legCurves())));else LegCurveScreen.open(v.legCurves(),v.min(),v.max(),edited->open(new TuningPackets.Values(v.pos(),v.joint(),v.physical(),v.stride(),v.lift(),v.cycle(),v.style(),v.min(),v.max(),v.rest(),v.curve(),v.armSpeed(),edited)));}
 private void reset(){int[] v=initial.joint()?new int[]{0,-175,175,0,100,100}:suspensionPage?new int[]{100,100,100,100}:new int[]{0,0,100,100,100,100};for(int i=0;i<v.length;i++)rows.get(i).input().setState(v[i]);curve=aerowalker.animation.AnimationProgram.defaultCurve();legCurves=legCurves.update(0,legCurves.defaults());refreshMode();}
 private int state(int i){return rows.get(i).input().getState();}
 private TuningPackets.Values snapshot(){
  TuningPackets.Values v;
  if(initial.joint()){if(state(1)>state(2)||state(0)<state(1)||state(0)>state(2))return null;v=new TuningPackets.Values(initial.pos(),true,false,state(4),state(5),100,state(3),state(1),state(2),state(0),curve.clone(),100,legCurves);}
  else if(suspensionPage)v=new TuningPackets.Values(initial.pos(),false,false,initial.stride(),initial.lift(),initial.cycle(),initial.style(),-175,175,initial.rest(),initial.curve(),initial.armSpeed(),initial.legCurves(),new ContactSuspension.Tuning(state(0),state(1),state(2),state(3),true));
  else v=new TuningPackets.Values(initial.pos(),false,false,state(2),state(3),state(4),state(0)==0?0:state(0)+1,-175,175,state(1),aerowalker.animation.AnimationProgram.defaultCurve(),state(5),initial.legCurves(),initial.suspension());
  return v.valid()?v:null;
 }
 private void apply(){var v=snapshot();if(v!=null){PacketDistributor.sendToServer(new TuningPackets.Apply(v));onClose();}}
 private boolean calcifer(){var level=Minecraft.getInstance().level;return level!=null&&level.getBlockState(initial.pos()).getBlock() instanceof aerowalker.engine.content.CalciferCoreBlock;}
 private String jointTitle(){var level=Minecraft.getInstance().level;return level==null?"Limb Joint":level.getBlockState(initial.pos()).getBlock().getName().getString();}
 @Override protected void renderWindow(GuiGraphics g,int mouseX,int mouseY,float partial){
  int x=guiLeft,y=guiTop;WorkshopUi.frame(g,font,initial.joint()?jointTitle():calcifer()?"Calcifer":"Walker Core",x,y,W,H,initial.joint()?"tuner":calcifer()?"calcifer_core":"walker_core");
  refreshMode();for(var r:rows){int xx=x+r.x(),yy=y+r.y(),w=r.w();WorkshopUi.panel(g,xx,yy,w,40,WorkshopUi.COPPER);WorkshopUi.inset(g,xx+6,yy+5,w-12,17);
   int val=r.input().getState();if(r.choice()){WorkshopUi.text(g,font,"<",xx+13,yy+10,WorkshopUi.GOLD);WorkshopUi.text(g,font,r.label().apply(val),xx+w/2,yy+10,WorkshopUi.PAPER);WorkshopUi.text(g,font,">",xx+w-13,yy+10,WorkshopUi.GOLD);}
   else {int p=xx+11+(int)Math.round((w-22)*(val-r.min())/(double)(r.max()-r.min()));g.fill(xx+12,yy+12,xx+w-12,yy+14,0xff82715c);WorkshopUi.panel(g,p-5,yy+7,11,13,WorkshopUi.GOLD);}
   WorkshopUi.text(g,font,r.choice()?r.name():r.name()+" "+r.label().apply(val),xx+w/2,yy+27,WorkshopUi.PAPER);
  }
  if(pageButton!=null){WorkshopUi.panel(g,x+5,y+160,234,40,WorkshopUi.COPPER);WorkshopUi.inset(g,x+11,y+165,222,17);WorkshopUi.text(g,font,suspensionPage?"<  Walk Style":"Suspension settings  >",x+W/2,y+170,WorkshopUi.PAPER);WorkshopUi.text(g,font,suspensionPage?"Leg motion and direction":"Weight shift and landing",x+W/2,y+187,WorkshopUi.PAPER);}
  if(curveButton!=null&&curveButton.visible){WorkshopUi.panel(g,x+125,y+116,114,40,WorkshopUi.COPPER);WorkshopUi.inset(g,x+131,y+121,102,17);WorkshopUi.text(g,font,"Edit curve",x+182,y+126,WorkshopUi.PAPER);WorkshopUi.text(g,font,"Animation",x+182,y+143,WorkshopUi.PAPER);}
  if(initial.joint()){String msg=state(1)>state(2)?"Minimum must not exceed maximum":state(0)<state(1)||state(0)>state(2)?"Rest angle must be within limits":"";if(!msg.isEmpty())WorkshopUi.text(g,font,msg,x+W/2,y+199,0xffffa58e);}
  g.drawString(font,"Reset",x+29,y+219,WorkshopUi.PAPER,false);g.drawString(font,"Cancel",x+126,y+219,WorkshopUi.PAPER,false);g.drawString(font,"Apply",x+199,y+219,WorkshopUi.PAPER,false);
 }
}
