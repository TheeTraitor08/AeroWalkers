package aerowalker.legs;
public final class JointClassification {private JointClassification(){} public static boolean isLimbBlock(Object block){return block instanceof aerowalker.engine.content.LegJointBlock;} public static boolean isChainJoint(Object block){return isLimbBlock(block);}}
