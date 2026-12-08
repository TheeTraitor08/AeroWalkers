package aerowalker.engine.walker;

import java.util.*;
import java.util.function.Function;
import java.util.function.ToDoubleFunction;

final class DamageTopology {
    private DamageTopology() {}
    static <T> T nearest(Set<T> occupied,ToDoubleFunction<T> distance,Comparator<T> tie){
        return occupied.stream().min(Comparator.comparingDouble(distance).thenComparing(tie)).orElse(null);
    }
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
