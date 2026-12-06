package football.logic;

import football.event.MatchEvent;
import football.event.MatchEvent.EventType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class MatchStatisticsTest {

    private static MatchEvent event(String team, EventType type, String description) {
        return new MatchEvent(10, team, null, type, description);
    }

    @Test
    void noEventsGivesZerosAndEvenPossession() {
        MatchStatistics stats = MatchStatistics.calculate(List.of());

        assertEquals(0, stats.getHomeShots());
        assertEquals(0, stats.getAwayShots());
        assertEquals(0, stats.getHomeSaves());
        assertEquals(0, stats.getAwaySaves());
        assertEquals(50, stats.getHomePossessionPercent());
        assertEquals(50, stats.getAwayPossessionPercent());
    }

    @Test
    void nullEventListIsTreatedAsEmpty() {
        MatchStatistics stats = MatchStatistics.calculate(null);

        assertEquals(50, stats.getHomePossessionPercent());
        assertEquals(0, stats.getHomeShots());
    }

    @Test
    void goalsSavesAndPenaltiesCountAsShots() {
        List<MatchEvent> events = List.of(
                event("Home", EventType.GOAL, ""),
                event("Home", EventType.SAVE, ""),
                event("Away", EventType.PENALTY, ""));

        MatchStatistics stats = MatchStatistics.calculate(events);

        assertEquals(2, stats.getHomeShots());
        assertEquals(1, stats.getAwayShots());
    }

    @Test
    void savesBelongToTheGoalkeeperOfTheOpposingTeam() {
        MatchStatistics stats = MatchStatistics.calculate(List.of(
                event("Home", EventType.SAVE, "Shot saved by GK"),      // GK ทีมเยือนเซฟ
                event("Home", EventType.SAVE, "Shot saved by GK"),
                event("Away", EventType.SAVE, "Shot saved by GK"),      // GK ทีมเหย้าเซฟ
                event("Away", EventType.PENALTY, "Penalty saved by GK"), // จุดโทษถูกเซฟ
                event("Home", EventType.GOAL, "GOAL!"),                 // ประตูไม่นับเป็นเซฟ
                event("Away", EventType.PENALTY, "Penalty scored")));   // จุดโทษเข้าไม่นับเป็นเซฟ

        assertEquals(2, stats.getHomeSaves());
        assertEquals(2, stats.getAwaySaves());
    }

    @Test
    void scoringChanceTextCountsAsShotButNotASave() {
        MatchStatistics stats = MatchStatistics.calculate(List.of(
                event("Home", EventType.FOUL, "Messi creates a clear scoring chance"),
                event("Away", EventType.FOUL, "Haaland builds up an attack")));

        assertEquals(1, stats.getHomeShots());
        assertEquals(0, stats.getHomeSaves());
        assertEquals(1, stats.getAwayShots());
        assertEquals(0, stats.getAwaySaves());
    }

    @Test
    void foulsWithoutAttackTextAreNotShots() {
        MatchStatistics stats = MatchStatistics.calculate(List.of(
                event("Home", EventType.FOUL, "late tackle")));

        assertEquals(0, stats.getHomeShots());
        assertEquals(50, stats.getHomePossessionPercent());
    }

    @Test
    void cardsAreCountedPerTeam() {
        MatchStatistics stats = MatchStatistics.calculate(List.of(
                event("Home", EventType.YELLOW_CARD, ""),
                event("Home", EventType.YELLOW_CARD, ""),
                event("Away", EventType.YELLOW_CARD, ""),
                event("Home", EventType.RED_CARD, ""),
                event("Away", EventType.RED_CARD, "")));

        assertEquals(2, stats.getHomeYellowCards());
        assertEquals(1, stats.getAwayYellowCards());
        assertEquals(1, stats.getHomeRedCards());
        assertEquals(1, stats.getAwayRedCards());
    }

    @Test
    void possessionFollowsShareOfAttacksAndAddsUpToHundred() {
        MatchStatistics stats = MatchStatistics.calculate(List.of(
                event("Home", EventType.GOAL, ""),
                event("Home", EventType.SAVE, ""),
                event("Home", EventType.SAVE, ""),
                event("Away", EventType.GOAL, "")));

        // บุก 3:1 ถ่วงค่ากลางทีมละ 3 → (3+3)/(4+6) = 60%
        assertEquals(60, stats.getHomePossessionPercent());
        assertEquals(40, stats.getAwayPossessionPercent());
    }

    @Test
    void fewAttacksNeverGiveHundredPercent() {
        MatchStatistics stats = MatchStatistics.calculate(List.of(
                event("Home", EventType.GOAL, "")));

        // บุก 1:0 → (1+3)/(1+6) = 57% ไม่ใช่ 100%
        assertEquals(57, stats.getHomePossessionPercent());
        assertEquals(43, stats.getAwayPossessionPercent());
    }

    @Test
    void manyAttacksApproachTheRawShare() {
        java.util.ArrayList<MatchEvent> events = new java.util.ArrayList<>();
        for (int i = 0; i < 12; i++) events.add(event("Home", EventType.SAVE, ""));
        for (int i = 0; i < 4; i++) events.add(event("Away", EventType.SAVE, ""));

        MatchStatistics stats = MatchStatistics.calculate(events);

        // บุก 12:4 → (12+3)/(16+6) = 68% (ใกล้ 75% มากขึ้นเมื่อโอกาสบุกเยอะ)
        assertEquals(68, stats.getHomePossessionPercent());
        assertEquals(100, stats.getHomePossessionPercent() + stats.getAwayPossessionPercent());
    }

    @Test
    void teamNameIsCaseInsensitiveAndUnknownNamesCountAsAway() {
        MatchStatistics stats = MatchStatistics.calculate(List.of(
                event("home", EventType.GOAL, ""),
                event(null, EventType.GOAL, "")));

        assertEquals(1, stats.getHomeShots());
        assertEquals(1, stats.getAwayShots());
    }
}
