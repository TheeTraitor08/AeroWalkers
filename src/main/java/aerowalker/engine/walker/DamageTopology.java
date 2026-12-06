package aerowalker.engine.walker;

import java.util.*;
import java.util.function.Function;

final class DamageTopology {
    private DamageTopology() {}
    static <T> List<Set<T>> components(Set<T> occupied,T preferred,Function<T,? extends Iterable<T>> neighbors) {
        var remaining=new HashSet<>(occupied);var result=new ArrayList<Set<T>>();
        while(!remaining.isEmpty()){
            T start=preferred!=null&&remaining.contains(preferred)?preferred:remaining.iterator().next();
            Set<T> component=new HashSet<>();ArrayDeque<T> queue=new ArrayDeque<>();
            remaining.remove(start);queue.add(start);component.add(start);
            while(!queue.isEmpty())for(T next:neighbors.apply(queue.removeFirst()))if(remaining.remove(next)){component.add(next);queue.addLast(next);}
            result.add(component);
        }
        return result;
    }
}
