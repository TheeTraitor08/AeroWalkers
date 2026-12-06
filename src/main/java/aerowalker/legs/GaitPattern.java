package aerowalker.legs;
public final class GaitPattern {
 private GaitPattern() {}
 public static int maxSwing(String style, int count, int nativeLimit) {
  if (count <= 1) return 1;
  return switch (style) {
   case "crawl", "wave" -> 1;
   case "trot", "gallop" -> count <= 3 ? 1 : count / 2;
   default -> nativeLimit;
  };
 }
 public static boolean compatible(String style, int rankA, int sideA, int rankB, int sideB, int count) {
  if (count <= 3 || style.equals("crawl") || style.equals("wave")) return false;
  if (style.equals("trot") || style.equals("tripod") || (style.equals("spider") && count==6)) return Math.floorMod(rankA+(sideA>0?1:0),2)==Math.floorMod(rankB+(sideB>0?1:0),2);
  if (style.equals("gallop") && count==4) return rankA==rankB && sideA!=sideB;
  return !(sideA==sideB && Math.abs(rankA-rankB)==1) && !(sideA!=sideB && rankA==rankB);
 }
}
