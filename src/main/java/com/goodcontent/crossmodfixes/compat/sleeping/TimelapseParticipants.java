package com.goodcontent.crossmodfixes.compat.sleeping;

import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;

/** In-memory participation belongs to one provider timelapse and to exact online entities. */
final class TimelapseParticipants<T> {
    private Session<T> active;
    private boolean interrupted;

    record Session<T>(String id, Set<T> members) {
        boolean contains(T value) { return members.contains(value); }
    }
    record End<T>(Session<T> session, boolean successful) {}

    boolean active() { return active != null; }
    boolean includes(T entity) { return active != null && active.contains(entity); }

    Session<T> begin(Iterable<T> online, Predicate<T> sleeping) {
        if (active != null) throw new IllegalStateException("Timelapse already active");
        Set<T> selected = Collections.newSetFromMap(new IdentityHashMap<>());
        for (T player : online) if (sleeping.test(player)) selected.add(player);
        active = new Session<>(UUID.randomUUID().toString(), Collections.unmodifiableSet(selected));
        interrupted = false;
        return active;
    }

    void interrupt() { if (active != null) interrupted = true; }

    End<T> end(boolean daytime) {
        if (active == null) throw new IllegalStateException("No active timelapse");
        var finished = new End<>(active, daytime && !interrupted);
        active = null;
        interrupted = false;
        return finished;
    }
}
