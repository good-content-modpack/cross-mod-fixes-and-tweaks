package com.goodcontent.crossmodfixes.api;

import com.goodcontent.crossmodfixes.api.event.MobOffspringAdmissionEvent;
import org.junit.jupiter.api.Test;
import java.util.ArrayList;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

class OffspringCompletionTest {
    @Test void actualResultCompletesOnceAndRejectsLateSubscribers() {
        // Entity tokens are deliberately unused: this exercises callback lifecycle without a world.
        MobOffspringAdmissionEvent event = new MobOffspringAdmissionEvent(null, null);
        List<Boolean> results = new ArrayList<>(); event.onCompletion(results::add);
        event.complete(false);
        assertEquals(List.of(false), results);
        assertThrows(IllegalStateException.class, () -> event.complete(true));
        assertThrows(IllegalStateException.class, () -> event.onCompletion(results::add));
    }
    @Test void nullSubscriberFailsDuringDispatchWithoutPoisoningEarlierCallbacks() {
        var event = new MobOffspringAdmissionEvent(null, null);
        List<Boolean> results = new ArrayList<>();
        event.onCompletion(results::add);
        assertThrows(NullPointerException.class, () -> CausalMobSpawns.completeInsertion(() -> {
            event.onCompletion(null);
            return true;
        }, event));
        assertEquals(List.of(false), results);
    }

    @Test void completionFailureIsSuppressedOnTheOriginalInsertionFailure() {
        var event = new MobOffspringAdmissionEvent(null, null);
        var insertion = new IllegalArgumentException("insertion");
        var rollback = new IllegalStateException("rollback");
        List<Boolean> results = new ArrayList<>();
        event.onCompletion(result -> { throw rollback; });
        event.onCompletion(results::add);
        var failure = assertThrows(IllegalArgumentException.class,
                () -> CausalMobSpawns.completeInsertion(() -> { throw insertion; }, event));
        assertSame(insertion, failure);
        assertArrayEquals(new Throwable[]{ rollback }, failure.getSuppressed());
        assertEquals(List.of(false), results);
        assertThrows(IllegalStateException.class, () -> event.complete(false));
    }

    @Test void aBrokenSubscriberCannotSkipAnotherAccountsRollback() {
        MobOffspringAdmissionEvent event = new MobOffspringAdmissionEvent(null, null);
        List<Boolean> results = new ArrayList<>();
        event.onCompletion(inserted -> { throw new IllegalStateException("broken external consumer"); });
        event.onCompletion(results::add);
        assertThrows(IllegalStateException.class, () -> event.complete(false));
        assertEquals(List.of(false), results);
    }
}
