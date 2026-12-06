package aerowalker.engine.walker;

import java.util.Set;


final class LiveLimbLayout {
    static final int SPLIT = -1, REJECT = -2;
    private LiveLimbLayout() {}
    static int choose(int source, int parentSource, int plannedParent, Integer oldChild, Set<Integer> retained) {
        if (oldChild != null && oldChild == source && source != 0) {

            if (plannedParent != parentSource || !retained.add(source)) return REJECT;
            return source;
        }

        return source == parentSource ? SPLIT : REJECT;
    }
    static boolean covers(Set<Integer> populated, Set<Integer> retained) {
        for (int i : populated) if (i != 0 && !retained.contains(i)) return false;
        return true;
    }
}
