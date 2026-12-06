package aerowalker.legs;


public final class AssemblyAttachmentPolicy {
    private AssemblyAttachmentPolicy() {}

    public static boolean canSelect(boolean validBlock, boolean excluded, boolean explicitlyGlued, boolean glueOverrideAllowed) {
        return validBlock && (!excluded || explicitlyGlued && glueOverrideAllowed);
    }

    public static boolean permitsWithMode(boolean strict, boolean sharedGlue, boolean nativeA, boolean nativeB,
                                          boolean gluedA, boolean gluedB, boolean jointA, boolean jointB,
                                          boolean mountedA, boolean mountedB, boolean belowFoot, boolean aboveFoot) {
        if (sharedGlue) return true;
        if (belowFoot) return false;
        if (permits(false, nativeA, nativeB, gluedA, gluedB, jointA, jointB, mountedA, mountedB, false)) return true;
        return !strict && (aboveFoot || !gluedA && !gluedB);
    }

    public static boolean permits(boolean sharedGlue, boolean nativeA, boolean nativeB,
                                  boolean gluedA, boolean gluedB, boolean jointA, boolean jointB,
                                  boolean mountedA, boolean mountedB, boolean belowFoot) {
        if (sharedGlue) return true;
        if (belowFoot) return false;


        if (mountedA && (nativeB || gluedB) || mountedB && (nativeA || gluedA)) return true;
        if (nativeA && nativeB) return !gluedA || !gluedB;
        if (nativeA == nativeB) return false;


        return nativeA ? !jointA && !gluedA && gluedB : !jointB && !gluedB && gluedA;
    }
}
