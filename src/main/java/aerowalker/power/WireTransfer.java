package aerowalker.power;
import java.util.function.IntUnaryOperator;

public final class WireTransfer {
 private WireTransfer(){}
 public static int clamp(int value,int cap){return Math.max(0,Math.min(Math.max(0,cap),value));}
 public static int send(int buffer,int limit,IntUnaryOperator demand,IntUnaryOperator extract,IntUnaryOperator receive){
  int stored=clamp(buffer,limit),want=clamp(demand.applyAsInt(limit),limit);
  if(want==0)return stored;
  if(stored<want)stored+=clamp(extract.applyAsInt(want-stored),want-stored);
  int offer=Math.min(stored,want);
  return offer==0?stored:stored-clamp(receive.applyAsInt(offer),offer);
 }
}
