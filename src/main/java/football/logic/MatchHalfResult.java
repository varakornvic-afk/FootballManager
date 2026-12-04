package football.logic;

import football.event.MatchEvent;

import java.util.Collections;
import java.util.List;

/**
 * ผลของการจำลองหนึ่งครึ่ง คือรายการเหตุการณ์ทั้งหมดในครึ่งนั้น (ประตูนับจากเหตุการณ์ GOAL)
 */
public class MatchHalfResult {
    private final List<MatchEvent> events;

    public MatchHalfResult(List<MatchEvent> events) {
        this.events = events != null ? List.copyOf(events) : Collections.emptyList();
    }

    public List<MatchEvent> getEvents() {
        return events;
    }
}