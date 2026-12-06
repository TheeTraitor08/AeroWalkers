package aerowalker.animation;

public final class AnimationProgram {
 public static final int NODES=10, CHANNELS=4, STEPS=33, WIDTH=8;
 public static final int MOVE=0,GOTO=3,STOP=4,DELAY=5,WAIT_PULSE=6,MOVE_UNTIL_PULSE=7,RESTART=8;
 public static final String[] COMMANDS={"Turn by angle","","","Go to step","End","Timed delay","Await new redstone pulse","Turn until new redstone pulse","Restart whole sequence"};
 private AnimationProgram(){}
 public static int[] defaultCurve(){return new int[NODES];}
 public static boolean validCurve(int[] c){if(c==null||c.length!=NODES)return false;for(int i=0;i<c.length;i++)if(c[i]<-175||c[i]>175)return false;return true;}
 public static double sample(int[] c,double phase){double p=(phase-Math.floor(phase))*NODES;int i=Math.min(NODES-1,(int)p);double t=p-i;t=t*t*(3-2*t);return c[i]+(c[(i+1)%NODES]-c[i])*t;}
 private static final int UNUSED=-1;
 public static final int MAX_INSTRUCTIONS=STEPS-1;
 public static int address(int row){return 1+row*WIDTH;}
 public static int count(int[] p){for(int i=0;i<STEPS;i++)if(p[address(i)]==STOP)return i;return MAX_INSTRUCTIONS;}
 public static boolean instruction(int c){return c==MOVE||c==DELAY||c==WAIT_PULSE||c==MOVE_UNTIL_PULSE||c==RESTART||c==GOTO;}
 private static void blank(int[] p,int i,int command){int a=address(i);java.util.Arrays.fill(p,a,a+WIDTH,0);p[a]=command;p[a+1]=20;p[a+2]=1;p[a+7]=1;}
 public static int[] defaults(){int[] p=new int[1+STEPS*WIDTH];for(int i=0;i<STEPS;i++)blank(p,i,i==0?STOP:UNUSED);return p;}
 public static boolean valid(int[] p){if(p==null||p.length!=1+STEPS*WIDTH||p[0]!=0)return false;int count=count(p);if(p[address(count)]!=STOP)return false;for(int s=0;s<STEPS;s++){int a=address(s);if(s<count?!instruction(p[a]):p[a]!=(s==count?STOP:UNUSED))return false;if(p[a+1]<1||p[a+1]>200||p[a+2]<1||p[a+2]>count+1)return false;if(p[a+7]<0||p[a+7]>CHANNELS)return false;for(int i=3;i<7;i++)if(p[a+i]<-175||p[a+i]>175)return false;}return true;}
 public static boolean insert(int[] p,int row){int n=count(p);if(n>=MAX_INSTRUCTIONS||row<0||row>n)return false;System.arraycopy(p,address(row),p,address(row+1),(n-row+1)*WIDTH);blank(p,row,MOVE);for(int i=0;i<=n;i++)if(i!=row&&p[address(i)]==GOTO&&p[address(i)+2]>=row+1)p[address(i)+2]++;return true;}
 public static boolean remove(int[] p,int row){int n=count(p);if(row<0||row>=n)return false;System.arraycopy(p,address(row+1),p,address(row),(n-row)*WIDTH);blank(p,n,UNUSED);for(int i=0;i<n-1;i++){int a=address(i);if(p[a]==GOTO&&p[a+2]>row+1)p[a+2]--;p[a+2]=Math.min(n,p[a+2]);}return true;}
 public static boolean enabled(int[] c){for(int n:c)if(n!=0)return true;return false;}
 public static int[] readCurve(int[] curve){return validCurve(curve)?curve.clone():defaultCurve();}
 public static int[] readProgram(int[] program){return valid(program)?program.clone():defaults();}
 public static final class Player {
  private boolean active,previous,entered,returning;private int mask;private int step,elapsed;private final double[] angles=new double[CHANNELS],from=new double[CHANNELS];
  public boolean active(){return active;}public boolean returning(){return returning;}public boolean controls(int i){return active&&(mask&(1<<i))!=0;}public int step(){return step;}public double angle(int i){return angles[i];}
  public void reset(){active=false;entered=false;returning=false;elapsed=0;step=0;previous=false;mask=0;}
  public void tick(int[] program,boolean signal,double[] actual){tick(program,signal,actual,new double[CHANNELS]);}
  public void tick(int[] program,boolean signal,double[] actual,double[] rest){
   boolean rising=signal&&!previous;previous=signal;boolean started=!active&&rising;
   if(started){active=true;step=0;elapsed=0;entered=false;returning=false;mask=0;System.arraycopy(actual,0,angles,0,CHANNELS);}
   if(!active)return;
   if(returning){boolean settled=true;for(int i=0;i<CHANNELS;i++)if((mask&(1<<i))!=0){angles[i]=rest[i];if(Math.abs(actual[i]-rest[i])>.5)settled=false;}if(settled||++elapsed>=200){active=false;returning=false;mask=0;}return;}
   if(step>count(program)){finish(rest);return;}

   int a=address(step);int command=program[a];
   switch(command){
    case MOVE,MOVE_UNTIL_PULSE->{
     int selected=program[a+7], selectedMask=selected==0?15:1<<(selected-1);
     if(!entered){for(int i=0;i<CHANNELS;i++)if((selectedMask&(1<<i))!=0&&(mask&(1<<i))==0)angles[i]=actual[i];System.arraycopy(angles,0,from,0,CHANNELS);mask|=selectedMask;entered=true;}
     if(command==MOVE_UNTIL_PULSE&&rising&&!started){advance();break;}
     elapsed=Math.min(program[a+1],elapsed+1);double t=elapsed/(double)program[a+1];t=t*t*(3-2*t);
     for(int i=0;i<CHANNELS;i++)if((selectedMask&(1<<i))!=0)angles[i]=from[i]+(program[a+3+i]-from[i])*t;
     if(command==MOVE&&elapsed>=program[a+1])advance();
    }
    case DELAY->{if(++elapsed>=program[a+1])advance();}
    case WAIT_PULSE->{if(rising&&!started)advance();}
    case RESTART->{step=0;entered=false;elapsed=0;}
    case GOTO->{step=program[a+2]-1;entered=false;elapsed=0;}
    case STOP->finish(rest);
    default->finish(rest);
   }
  }
  private void finish(double[] rest){if(mask==0){active=false;returning=false;return;}returning=true;elapsed=0;for(int i=0;i<CHANNELS;i++)if((mask&(1<<i))!=0)angles[i]=rest[i];}
  private void advance(){entered=false;elapsed=0;++step;}
 }
}
