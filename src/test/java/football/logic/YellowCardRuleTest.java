package football.logic;

import football.event.MatchEvent;
import football.model.*;
import org.junit.jupiter.api.Test;

import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

/**
 * เช็กกฎใบเหลืองสองใบ = ใบแดง: นับต่อคนต่อทีม (นักเตะชื่อเดียวกันคนละฝั่งไม่นับรวมกัน)
 * นับข้ามครึ่งแรก-ครึ่งหลังของแมตช์เดียวกัน และผู้รักษาประตูไม่โดนไล่ออก
 */
class YellowCardRuleTest {

    private static final int SEEDS = 1500;
    private static final int[] NORMAL = {4, 4, 4, 4, 4, 4};

    private static TeamSetup team(String prefix) {
        Formation formation = new Formation442();
        List<Player> starters = new ArrayList<>();
        starters.add(new GoalKeeper(prefix + "GK", 2, 3, 2, 3, 2, 3, 9));
        List<Player> bench = new ArrayList<>();
        int n = 0;
        for (Position pos : Position.values()) {
            if (pos == Position.GOALKEEPER) continue;
            for (int i = 0; i < formation.getSlots().count(pos); i++) {
                starters.add(new Player(prefix + "F" + n++, pos, 4, 4, 4, 4, 4, 4));
            }
        }
        for (int i = 0; i < 5; i++) {
            bench.add(new Player(prefix + "B" + i, starters.get(1 + 2 * i).getPosition(), 4, 4, 4, 4, 4, 4));
        }
        return TeamSetup.create(new CounterAttack(), formation, Stance.NORMAL, starters, bench);
    }

    /** เล่นครบสองครึ่งด้วยเอนจินตัวเดียว (เหมือน Match จริง) แล้วคืนเหตุการณ์ทั้งหมดตามลำดับ */
    private static List<MatchEvent> fullMatch(long seed, TeamSetup home, TeamSetup away) {
        MatchEngine engine = new MatchEngine(seed);
        List<MatchEvent> all = new ArrayList<>(engine.generateHalfEvents(1, 45, home, away));
        all.addAll(engine.generateHalfEvents(46, 90, home, away));
        return all;
    }

    private static String key(MatchEvent ev) {
        return ev.getTeamName() + ":" + ev.getPlayer().getName();
    }

    private static boolean isSecondYellowRed(MatchEvent ev) {
        return ev.getEventType() == MatchEvent.EventType.RED_CARD
                && ev.getDescription().contains("Second yellow");
    }

    @Test
    void secondYellowForTheSamePlayerIsARedCard() {
        int secondYellowReds = 0;
        for (long seed = 1; seed <= SEEDS; seed++) {
            Map<String, Integer> yellows = new HashMap<>();
            for (MatchEvent ev : fullMatch(seed, team("S"), team("T"))) {
                if (ev.getEventType() == MatchEvent.EventType.YELLOW_CARD) {
                    int count = yellows.merge(key(ev), 1, Integer::sum);
                    assertEquals(1, count, "a second yellow must not stay a yellow (seed " + seed + ", " + key(ev) + ")");
                } else if (isSecondYellowRed(ev)) {
                    int earlier = yellows.getOrDefault(key(ev), 0);
                    assertEquals(1, earlier,
                            "second-yellow red needs exactly one earlier yellow (seed " + seed + ", " + key(ev) + ")");
                    yellows.remove(key(ev));
                    secondYellowReds++;
                }
            }
        }
        assertTrue(secondYellowReds > 0, "the second-yellow rule never fired in " + SEEDS + " matches");
    }

    @Test
    void sameNamedPlayersOnBothSidesDoNotShareYellowCards() {
        // ทั้งสองทีมใช้คำนำหน้าเดียวกัน = ชื่อนักเตะซ้ำกันทุกตำแหน่ง (เหมือน Ronny9 ได้ลงทั้งสองฝั่ง)
        boolean sawOneYellowEachWithoutRed = false;
        for (long seed = 1; seed <= SEEDS; seed++) {
            Map<String, Integer> yellows = new HashMap<>();
            Set<String> sentOffBySecondYellow = new HashSet<>();
            for (MatchEvent ev : fullMatch(seed, team("X"), team("X"))) {
                if (ev.getEventType() == MatchEvent.EventType.YELLOW_CARD) {
                    yellows.merge(key(ev), 1, Integer::sum);
                } else if (isSecondYellowRed(ev)) {
                    int earlier = yellows.getOrDefault(key(ev), 0);
                    assertEquals(1, earlier,
                            "red must come from the same side's own earlier yellow (seed " + seed + ", " + key(ev) + ")");
                    yellows.remove(key(ev));
                    sentOffBySecondYellow.add(ev.getPlayer().getName());
                }
            }
            for (String name : new TreeSet<>(namesOf(yellows.keySet()))) {
                if (yellows.getOrDefault("Home:" + name, 0) == 1
                        && yellows.getOrDefault("Away:" + name, 0) == 1
                        && !sentOffBySecondYellow.contains(name)) {
                    sawOneYellowEachWithoutRed = true;
                }
            }
        }
        assertTrue(sawOneYellowEachWithoutRed,
                "expected a match where same-named players on both sides each got one yellow and nobody was sent off");
    }

    private static Set<String> namesOf(Set<String> keys) {
        Set<String> names = new HashSet<>();
        for (String k : keys) names.add(k.substring(k.indexOf(':') + 1));
        return names;
    }

    @Test
    void goalkeeperIsNeverSentOffBySecondYellow() {
        for (long seed = 1; seed <= SEEDS; seed++) {
            for (MatchEvent ev : fullMatch(seed, team("S"), team("T"))) {
                if (ev.getEventType() == MatchEvent.EventType.RED_CARD) {
                    assertTrue(ev.getPlayer().getPosition() != Position.GOALKEEPER,
                            "goalkeeper sent off (seed " + seed + ")");
                }
            }
        }
    }

    @Test
    void yellowCountsDoNotCarryOverToANewMatch() {
        // เอนจินใหม่ (แมตช์ใหม่) เริ่มนับใบเหลืองจาก 0 ผลต้องเหมือนกันเมื่อใช้ seed เดิม
        // สร้างทีมใหม่ทุกแมตช์ เพราะ GK เหนื่อยจากการเซฟและมีผลต่อเกม (ทีมเดิมจะไม่สดเหมือนเดิม)
        for (long seed = 1; seed <= 200; seed++) {
            List<MatchEvent> first = fullMatch(seed, team("S"), team("T"));
            List<MatchEvent> second = fullMatch(seed, team("S"), team("T"));
            assertEquals(first.size(), second.size(), "seed " + seed);
            for (int i = 0; i < first.size(); i++) {
                assertEquals(first.get(i).getEventType(), second.get(i).getEventType(), "seed " + seed + " event " + i);
            }
        }
    }
}
