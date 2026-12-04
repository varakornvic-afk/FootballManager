package football.logic;

import football.event.MatchEvent;
import football.event.MatchEvent.EventType;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class MatchHalfResultTest {

    private static MatchEvent goal() {
        return new MatchEvent(5, "Home", null, EventType.GOAL, "goal");
    }

    @Test
    void storesEvents() {
        MatchEvent goal = goal();
        MatchHalfResult result = new MatchHalfResult(List.of(goal));

        assertEquals(List.of(goal), result.getEvents());
    }

    @Test
    void nullEventsBecomeAnEmptyList() {
        MatchHalfResult result = new MatchHalfResult(null);

        assertTrue(result.getEvents().isEmpty());
    }

    @Test
    void eventsAreCopiedSoLaterChangesDoNotLeakIn() {
        List<MatchEvent> source = new ArrayList<>();
        source.add(goal());
        MatchHalfResult result = new MatchHalfResult(source);

        source.add(goal());

        assertEquals(1, result.getEvents().size());
    }

    @Test
    void returnedEventListCannotBeModified() {
        MatchHalfResult result = new MatchHalfResult(List.of(goal()));

        assertThrows(UnsupportedOperationException.class, () -> result.getEvents().add(goal()));
    }
}
