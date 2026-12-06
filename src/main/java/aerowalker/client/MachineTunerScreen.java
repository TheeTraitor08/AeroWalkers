package aerowalker.client;
import com.simibubi.create.foundation.gui.AllIcons;
import com.simibubi.create.foundation.gui.widget.IconButton;
import com.simibubi.create.foundation.gui.widget.ScrollInput;
import aerowalker.legs.MachineSettings;
import net.createmod.catnip.gui.AbstractSimiScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;
import java.util.*;
import java.util.function.IntFunction;
public final class MachineTunerScreen extends AbstractSimiScreen {
 private static final int W=260,H=200;
 private final MachineSettings.Values initial;
 private final List<Row> rows=new ArrayList<>();
 private record Row(int index,String name,int x,int y,int w,ScrollInput input,IntFunction<String> label){}
 public static void open(MachineSettings.Values v){if(MachineSettings.valid(v.kind(),v.data()))Minecraft.getInstance().setScreen(new MachineTunerScreen(v));}
 private MachineTunerScreen(MachineSettings.Values v){super(Component.literal("Machine Tuner"));initial=v;}
 @Override protected void init(){setWindowSize(W,H);super.init();rows.clear();int kind=initial.kind();
  if(kind==MachineSettings.GYRO){row(0,"Strength",25,200,6,35,122,v->v+"%");row(1,"Responsiveness",25,200,132,35,122,v->v+"%");row(2,"Max correction",25,200,69,81,122,v->v+"%");}
  else if(kind==MachineSettings.OFFSETTER){row(0,"X rotation",-75,75,69,28,122,v->v+"°");row(1,"Y rotation",-75,75,69,74,122,v->v+"°");row(2,"Z rotation",-75,75,69,120,122,v->v+"°");}
  else if(kind==MachineSettings.FOOT){row(0,"Foot mode",0,1,69,35,122,v->v==0?"Adaptive":"Static");}
  else if(kind==MachineSettings.REDSTONE){String[] names={"Front","Back","Left","Right","Top","Bottom"};for(int i=0;i<6;i++){int y=29+i*23;row(i,names[i],0,MachineSettings.ACTIONS.length-1,6,y,170,v->MachineSettings.ACTIONS[v]);row(i+6,"Max",1,15,181,y,73,v->Integer.toString(v));}}
  else{row(0,"Link mode",0,1,6,35,122,v->v==0?"Solid":"Free");row(1,"Resistance",0,200,132,35,122,v->v+"%");row(2,"Min length",50,600,6,81,122,v->String.format(Locale.ROOT,"%.2f m",v/100d));row(3,"Max length",50,600,132,81,122,v->String.format(Locale.ROOT,"%.2f m",v/100d));}
  button(7,174,AllIcons.I_REFRESH,"Reset",()->{int[] d=MachineSettings.defaults(kind);for(var r:rows)r.input.setState(d[r.index]);});button(108,174,AllIcons.I_CONFIG_BACK,"Cancel",this::onClose);button(194,174,AllIcons.I_CONFIRM,"Apply",this::apply);
 }
 private void button(int x,int y,AllIcons icon,String name,Runnable cb){var b=new IconButton(guiLeft+x,guiTop+y,icon);b.setToolTip(Component.literal(name));b.withCallback(cb);addRenderableWidget(b);}
 private void row(int i,String name,int lo,int hi,int x,int y,int w,IntFunction<String> format){int ht=initial.kind()==MachineSettings.REDSTONE?19:32;final int left=guiLeft+x+2,top=guiTop+y+2,width=w-4,height=ht-4;ScrollInput in=initial.kind()==MachineSettings.OFFSETTER?new ScrollInput(guiLeft+x+2,guiTop+y+2,w-4,ht-4){
  private boolean dragging;private void adjust(double px){setState(lo+(int)Math.round((hi-lo)*Math.max(0,Math.min(1,(px-left-5)/(width-10d)))));}
  @Override public boolean mouseClicked(double px,double py,int button){dragging=button==0&&active&&visible&&px>=left&&px<left+width&&py>=top&&py<top+height;if(dragging){adjust(px);return true;}return false;}
  @Override public boolean mouseDragged(double px,double py,int button,double dx,double dy){if(!dragging||button!=0)return false;adjust(px);return true;}
  @Override public boolean mouseReleased(double px,double py,int button){boolean was=dragging;dragging=false;return was;}
  }:new ScrollInput(guiLeft+x+2,guiTop+y+2,w-4,ht-4);in.withRange(lo,hi+1).titled(Component.literal(name)).format(v->Component.literal(format.apply(v))).withShiftStep(hi-lo>25?5:1).setState(initial.data()[i]);rows.add(new Row(i,name,x,y,w,in,format));addRenderableWidget(in);}
 private int[] state(){int[] v=initial.data().clone();for(var row:rows)v[row.index]=row.input.getState();return v;}
 private void apply(){int[] v=state();if(MachineSettings.valid(initial.kind(),v)){PacketDistributor.sendToServer(new MachineSettings.Apply(new MachineSettings.Values(initial.pos(),initial.kind(),v)));onClose();}}
 @Override protected void renderWindow(GuiGraphics g,int mx,int my,float partial){int x=guiLeft,y=guiTop,k=initial.kind();WorkshopUi.frame(g,font,k==1?"Kinetic Stabilizer":k==2?"Redstone Controller":k==4?"Dynamic Offsetter":k==5?"Dynamic Foot":"Chain Winch",x,y,W,H,k==1?"kinetic_stabilizer":k==2?"redstone_controller":k==4||k==5?"dynamic_offsetter":"chain_winch");for(var row:rows){int h=k==2?21:42;WorkshopUi.panel(g,x+row.x,y+row.y,row.w,h,WorkshopUi.COPPER);WorkshopUi.inset(g,x+row.x+3,y+row.y+3,row.w-6,k==2?15:19);if(k==MachineSettings.OFFSETTER){int v=row.input.getState();int px=x+row.x+9+(int)Math.round((row.w-18)*(v+75)/150d);g.fill(x+row.x+9,y+row.y+12,x+row.x+row.w-9,y+row.y+14,0xff82715c);WorkshopUi.panel(g,px-5,y+row.y+6,11,13,WorkshopUi.GOLD);WorkshopUi.text(g,font,row.name+"  "+v+"°",x+row.x+row.w/2,y+row.y+29,WorkshopUi.PAPER);}else{WorkshopUi.text(g,font,k==2?row.name+": "+row.label.apply(row.input.getState()):row.label.apply(row.input.getState()),x+row.x+row.w/2,y+row.y+6,WorkshopUi.PAPER);if(k!=2)WorkshopUi.text(g,font,row.name,x+row.x+row.w/2,y+row.y+29,WorkshopUi.PAPER);}}
  if(k==1){int[] v=state();WorkshopUi.text(g,font,String.format(Locale.ROOT,"Stress impact: %.2f SU/RPM",aerowalker.StabilizerEntity.stress(v)),x+W/2,y+137,WorkshopUi.PAPER);}else if(k==3){if(!MachineSettings.valid(k,state()))WorkshopUi.text(g,font,"Minimum length must not exceed maximum",x+W/2,y+152,0xffffa58e);}
  g.drawString(font,"Reset",x+29,y+179,WorkshopUi.PAPER,false);g.drawString(font,"Cancel",x+130,y+179,WorkshopUi.PAPER,false);g.drawString(font,"Apply",x+216,y+179,WorkshopUi.PAPER,false);
 }
}
