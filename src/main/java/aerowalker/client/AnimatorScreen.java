package aerowalker.client;
import aerowalker.animation.*;
import com.simibubi.create.foundation.gui.AllIcons;
import com.simibubi.create.foundation.gui.widget.IconButton;
import com.simibubi.create.foundation.gui.widget.ScrollInput;
import com.simibubi.create.foundation.gui.widget.SelectionScrollInput;
import net.createmod.catnip.gui.AbstractSimiScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;
import java.util.*;
import java.util.function.IntConsumer;
import java.util.function.IntFunction;

public final class AnimatorScreen extends AbstractSimiScreen {
 private static final int W=270,H=247,VISIBLE=5,TOP=40,ROW=32;
 private static final int[] COMMAND_ORDER={AnimationProgram.MOVE,AnimationProgram.DELAY,AnimationProgram.WAIT_PULSE,AnimationProgram.MOVE_UNTIL_PULSE,AnimationProgram.RESTART,AnimationProgram.GOTO};
 private static final String[] SHORT={"Turn","","","Go to","End","Delay","Await pulse","Turn / pulse","Restart"};
 private final AnimatorPackets.Values initial;private final int[] program;private int first;private boolean rebuild;
 public static void open(AnimatorPackets.Values v){if(AnimationProgram.valid(v.program()))Minecraft.getInstance().setScreen(new AnimatorScreen(v));}
 private AnimatorScreen(AnimatorPackets.Values v){super(Component.literal("Sequenced Animator"));initial=v;program=v.program().clone();}
 private int count(){return AnimationProgram.count(program);}
 private int maxFirst(){return Math.max(0,count()+1-VISIBLE);}
 private int address(int row){return AnimationProgram.address(first+row);}
 private static boolean turn(int c){return c==AnimationProgram.MOVE||c==AnimationProgram.MOVE_UNTIL_PULSE;}
 private void icon(int x,int y,AllIcons icon,String label,Runnable action){IconButton b=new IconButton(guiLeft+x,guiTop+y,icon);b.setToolTip(Component.literal(label));b.withCallback(action);addRenderableWidget(b);}
 @Override protected void init(){setWindowSize(W,H);super.init();rebuild=false;first=Math.min(first,maxFirst());
  var options=Arrays.stream(COMMAND_ORDER).mapToObj(c->Component.literal(AnimationProgram.COMMANDS[c])).toList();
  for(int r=0;r<VISIBLE&&first+r<count();r++){
   int a=address(r),y=TOP+r*ROW+4,cmd=program[a],chosen=0;for(int n=0;n<COMMAND_ORDER.length;n++)if(COMMAND_ORDER[n]==cmd)chosen=n;
   var instruction=new SelectionScrollInput(guiLeft+10,guiTop+y,94,17);instruction.forOptions(options).titled(Component.literal("Instruction")).setState(chosen).calling(v->{program[a]=COMMAND_ORDER[v];if(program[a]==AnimationProgram.GOTO)program[a+2]=Math.min(count()+1,program[a+2]);rebuild=true;});addRenderableWidget(instruction);
   if(turn(cmd)){
    var armOptions=new ArrayList<Component>();armOptions.add(Component.literal("All"));for(int i=1;i<=4;i++)armOptions.add(Component.literal("Arm "+i));
    var arm=new SelectionScrollInput(guiLeft+154,guiTop+y,42,17);arm.forOptions(armOptions).titled(Component.literal("Arm selection")).setState(program[a+7]).calling(v->{program[a+7]=v;rebuild=true;});addRenderableWidget(arm);
    int selected=program[a+7];int value=program[a+3+Math.max(0,selected-1)];
    number(108,y,42,-175,175,value,"Target angle",v->v+"°",v->{if(selected==0)for(int i=0;i<4;i++)program[a+3+i]=v;else program[a+2+selected]=v;});
    number(200,y,34,1,200,program[a+1],"Movement duration (ticks)",v->v+"t",v->program[a+1]=v);
   }else if(cmd==AnimationProgram.DELAY)number(108,y,42,1,200,program[a+1],"Timed delay",v->v+" ticks",v->program[a+1]=v);
   else if(cmd==AnimationProgram.GOTO)number(108,y,42,1,count()+1,program[a+2],"Go to step",v->"Step "+v,v->program[a+2]=v);
  }
  icon(7,223,AllIcons.I_REFRESH,"Reset",()->{System.arraycopy(AnimationProgram.defaults(),0,program,0,program.length);first=0;rebuild=true;});
  icon(105,223,AllIcons.I_CONFIG_BACK,"Cancel",this::onClose);
  icon(200,223,AllIcons.I_CONFIRM,"Apply",()->{if(AnimationProgram.valid(program)){PacketDistributor.sendToServer(new AnimatorPackets.Apply(new AnimatorPackets.Values(initial.pos(),initial.mask(),program.clone())));onClose();}});
 }
 private void number(int x,int y,int w,int lo,int hi,int value,String title,IntFunction<String> label,IntConsumer apply){var input=new ScrollInput(guiLeft+x,guiTop+y,w,17);input.withRange(lo,hi+1).titled(Component.literal(title)).format(v->Component.literal(label.apply(v))).withShiftStep(hi-lo>20?5:1).setState(value).calling(apply::accept);addRenderableWidget(input);}
 @Override public boolean mouseScrolled(double x,double y,double dx,double dy){
  if(dy!=0&&x>=guiLeft&&x<guiLeft+W&&y>=guiTop+TOP&&y<guiTop+TOP+ROW*VISIBLE){
   if(!Screen.hasControlDown()&&x<guiLeft+238&&super.mouseScrolled(x,y,dx,dy))return true;
   first=Math.max(0,Math.min(maxFirst(),first+(dy<0?1:-1)));rebuild=true;return true;
  }return super.mouseScrolled(x,y,dx,dy);
 }
 @Override public boolean mouseClicked(double x,double y,int button){
  if(button==0&&y>=guiTop+TOP&&y<guiTop+TOP+ROW*VISIBLE){
   int row=(int)(y-guiTop-TOP)/ROW+first;
   if(row<count()&&y<guiTop+TOP+(row-first)*ROW+21&&y>=guiTop+TOP+(row-first)*ROW+4&&x>=guiLeft+10&&x<guiLeft+104){
    int a=AnimationProgram.address(row),selected=0;for(int i=0;i<COMMAND_ORDER.length;i++)if(COMMAND_ORDER[i]==program[a])selected=i;
    program[a]=COMMAND_ORDER[Math.floorMod(selected+(x<guiLeft+57?-1:1),COMMAND_ORDER.length)];
    if(program[a]==AnimationProgram.GOTO)program[a+2]=Math.min(count()+1,program[a+2]);rebuild=true;return true;
   }
   if(x>=guiLeft+238&&x<guiLeft+253&&y>=guiTop+TOP+(row-first)*ROW+5&&y<guiTop+TOP+(row-first)*ROW+20){
    if(row==count()&&AnimationProgram.insert(program,row)){first=maxFirst();rebuild=true;return true;}
    if(row<count()&&AnimationProgram.remove(program,row)){first=Math.min(first,maxFirst());rebuild=true;return true;}
   }
   if(x>=guiLeft+259&&x<guiLeft+W){first=Math.max(0,Math.min(maxFirst(),(int)Math.round((y-guiTop-TOP)/(double)(ROW*VISIBLE-1)*maxFirst())));rebuild=true;return true;}
  }return super.mouseClicked(x,y,button);
 }
 @Override public void tick(){super.tick();if(rebuild){clearWidgets();init();}}
 private static final int TEXT=0xfff1e9d7, MUTED=0xffb9b8ae, ACCENT=0xffdfad7b;
 private void field(GuiGraphics g,int x,int y,int w,String value,boolean primary,boolean hover){
  int rim=primary?0xffad7951:0xff55575a;
  g.fill(x,y,x+w,y+17,0xff151719);
  g.fill(x+1,y+1,x+w-1,y+16,rim);
  g.fill(x+2,y+2,x+w-2,y+15,hover?0xff525150:primary?0xff3d3530:0xff373a3c);
  WorkshopUi.text(g,font,value,x+w/2,y+5,TEXT);
  if(primary){WorkshopUi.text(g,font,"<",x+6,y+5,ACCENT);WorkshopUi.text(g,font,">",x+w-6,y+5,ACCENT);}
 }
 private boolean over(int mx,int my,int x,int y,int w,int h){return mx>=x&&mx<x+w&&my>=y&&my<y+h;}
 private void key(GuiGraphics g,String label,int x,int y,boolean add,int mx,int my){
  boolean hover=over(mx,my,x,y,15,15);
  g.fill(x,y,x+15,y+15,0xff16191b);
  g.fill(x+1,y+1,x+14,y+14,add?0xffa87d52:0xff626567);
  g.fill(x+2,y+2,x+13,y+13,hover?0xff646467:add?0xff705139:0xff35393b);
  WorkshopUi.text(g,font,label,x+7,y+4,add?0xfff3d4a5:MUTED);
 }
 @Override protected void renderWindow(GuiGraphics g,int mx,int my,float partial){
  int x=guiLeft,y=guiTop;
  WorkshopUi.frame(g,font,"Sequenced Animator",x,y,W,H,"sequenced_animator");
  WorkshopUi.text(g,font,"Instruction",x+57,y+29,MUTED);
  WorkshopUi.text(g,font,"Value",x+129,y+29,MUTED);
  WorkshopUi.text(g,font,"Arm",x+175,y+29,MUTED);
  WorkshopUi.text(g,font,"Time",x+217,y+29,MUTED);
  for(int r=0;r<VISIBLE&&first+r<=count();r++){
   int a=address(r),cmd=program[a],yy=y+TOP+r*ROW, fy=yy+4;
   g.fill(x+6,yy,x+257,yy+30,0xff1c1f21);
   g.fill(x+7,yy+1,x+256,yy+29,0xff444749);
   g.fill(x+8,yy+2,x+255,yy+28,0xff303436);
   if(cmd==AnimationProgram.STOP){
    field(g,x+10,fy,224,"End - return to rest",false,false);
    if(count()<AnimationProgram.MAX_INSTRUCTIONS)key(g,"+",x+238,yy+5,true,mx,my);
    continue;
   }
   field(g,x+10,fy,94,SHORT[cmd],true,over(mx,my,x+10,fy,94,17));
   if(turn(cmd)){
    int arm=program[a+7],v=program[a+3+Math.max(0,arm-1)];
    boolean multi=arm==0&&(program[a+4]!=v||program[a+5]!=v||program[a+6]!=v);
    field(g,x+108,fy,42,multi?"Multi":v+"°",false,over(mx,my,x+108,fy,42,17));
    field(g,x+154,fy,42,arm==0?"All":"Arm "+arm,false,over(mx,my,x+154,fy,42,17));
    field(g,x+200,fy,34,program[a+1]+"t",false,over(mx,my,x+200,fy,34,17));
   }else if(cmd==AnimationProgram.DELAY)field(g,x+108,fy,42,program[a+1]+"t",false,over(mx,my,x+108,fy,42,17));
   else if(cmd==AnimationProgram.GOTO)field(g,x+108,fy,42,"#"+program[a+2],false,over(mx,my,x+108,fy,42,17));
   key(g,"-",x+238,yy+5,false,mx,my);
  }
  g.fill(x+259,y+TOP,x+266,y+TOP+ROW*VISIBLE,0xff1b1e20);
  int track=ROW*VISIBLE-4,thumb=Math.max(12,track*VISIBLE/Math.max(VISIBLE,count()+1));
  int offset=maxFirst()==0?0:(track-thumb)*first/maxFirst();
  if(maxFirst()>0)g.fill(x+261,y+TOP+2+offset,x+264,y+TOP+2+offset+thumb,0xff929594);
  g.drawString(font,"Linked arms",x+9,y+205,MUTED,false);
  for(int i=0;i<4;i++){
   int xx=x+76+i*11;
   g.fill(xx,y+203,xx+9,y+214,0xff151719);
   g.fill(xx+1,y+204,xx+8,y+213,((initial.mask()>>i)&1)!=0?0xff699578:0xff44494b);
   WorkshopUi.text(g,font,Integer.toString(i+1),xx+5,y+205,TEXT);
  }
  String steps=count()+" / "+AnimationProgram.MAX_INSTRUCTIONS;
  g.drawString(font,steps,x+W-12-font.width(steps),y+205,MUTED,false);

  g.drawString(font,"Reset",x+29,y+228,MUTED,false);
  g.drawString(font,"Cancel",x+127,y+228,MUTED,false);
  g.drawString(font,"Apply",x+222,y+228,TEXT,false);
 }
}
