package aerowalker.legs;
public interface FixedOffsetChain {
 void aw$lock(int index,double angle);
 void aw$axis(int index,double[] axis);
 void aw$copyLocks(FixedOffsetChain from);
 java.util.BitSet aw$mask();
 double aw$angle(int index);
 double aw$min(int index);
 double aw$max(int index);
}
