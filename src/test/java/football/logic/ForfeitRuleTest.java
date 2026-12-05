package football.logic;

import football.event.MatchEvent;
import football.model.*;
import org.junit.jupiter.api.Test;

import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

/**
 * เช็กกฎใบแดงครบ 5 ใบ = ถูกปรับแพ้: ใบที่ 5 ของทีมต้องมีคำว่า FORFEITED เป็นเหตุการณ์สุดท้ายของครึ่งนั้น
 * และทีมที่ยังไม่ครบ 5 ใบต้องไม่โดนปรับแพ้
 */
class ForfeitRuleTest {

    private static final int SEEDS = 3000;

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

    /** เล่นทีละครึ่งด้วยเอนจินตัวเดียว หยุดทันทีเมื่อมีเหตุการณ์ปรับแพ้ (เหมือน UI) */
    private static List<MatchEvent> play(long seed, int limit) {
        TeamSetup home = team("H");
        TeamSetup away = team("A");
        MatchEngine engine = new MatchEngine(seed, limit);
        List<MatchEvent> all = new ArrayList<>();
        for (int[] half : new int[][]{{1, 45}, {46, 90}}) {
            List<MatchEvent> events = engine.generateHalfEvents(half[0], half[1], home, away);
            all.addAll(events);
            if (!events.isEmpty() && isForfeit(events.get(events.size() - 1))) break;
        }
        return all;
    }

    private static boolean isForfeit(MatchEvent ev) {
        return ev.getDescription().contains(MatchEngine.FORFEIT_MARK);
    }

    @Test
    void redCardLimitForfeitsAndNobodyElseIsForfeited() {
        for (int limit : new int[]{2, 3, MatchEngine.FORFEIT_RED_CARDS}) {
            checkLimit(limit);
        }
    }

    @Test
    void limitIsFiveRedCards() {
        assertEquals(5, MatchEngine.FORFEIT_RED_CARDS);
    }

    private void checkLimit(int limit) {
        int forfeits = 0;
        for (long seed = 1; seed <= SEEDS; seed++) {
            Map<String, Integer> reds = new HashMap<>();
            List<MatchEvent> events = play(seed, limit);
            for (int i = 0; i < events.size(); i++) {
                MatchEvent ev = events.get(i);
                if (ev.getEventType() == MatchEvent.EventType.RED_CARD) {
                    int count = reds.merge(ev.getTeamName(), 1, Integer::sum);
                    assertEquals(count >= limit, isForfeit(ev),
                            "forfeit mark must appear exactly on the 5th red card (seed " + seed + ")");
                    if (isForfeit(ev)) {
                        assertEquals(events.size() - 1, i, "forfeit must be the last event (seed " + seed + ")");
                        forfeits++;
                    }
                } else {
                    assertFalse(isForfeit(ev), "only a red card can forfeit (seed " + seed + ")");
                }
            }
            for (int count : reds.values()) {
                assertTrue(count <= limit, "no team may exceed the limit of red cards (seed " + seed + ")");
            }
        }
        if (limit <= 3) assertTrue(forfeits > 0, "forfeit never fired with limit " + limit);
    }
}
