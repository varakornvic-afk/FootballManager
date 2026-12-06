package football.logic;

import football.model.*;
import org.junit.jupiter.api.Test;

import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

class SubstitutionAdvisorTest {

    private static Player p(String name, Position pos, int stamina, Map<Position, PositionFit> alt) {
        int rest = 24 - stamina;
        return new Player(name, pos, rest / 5 + (rest % 5 > 0 ? 1 : 0), rest / 5 + (rest % 5 > 1 ? 1 : 0),
                rest / 5 + (rest % 5 > 2 ? 1 : 0), stamina, rest / 5 + (rest % 5 > 3 ? 1 : 0), rest / 5, alt);
    }

    private static GoalKeeper gk(String name, int stamina) {
        int rest = 24 - stamina;
        return new GoalKeeper(name, rest / 6, rest / 6, rest / 6, stamina, rest / 6, rest / 6, rest - 5 * (rest / 6));
    }

    private static Map<Slot, Player> lineup(Player... players) {
        Map<Slot, Player> m = new LinkedHashMap<>();
        Position[] slots = {Position.CENTER_BACK, Position.MIDFIELD, Position.STRIKER};
        for (int i = 0; i < players.length; i++) m.put(new Slot(slots[i], Side.CENTER, i), players[i]);
        return m;
    }

    @Test
    void picksTheMostTiredStarterAndTheBestFittingBenchPlayer() {
        Player cb = p("CB", Position.CENTER_BACK, 8, Map.of());
        Player mf = p("MF", Position.MIDFIELD, 3, Map.of());
        Player st = p("ST", Position.STRIKER, 8, Map.of());
        Player benchFresh = p("Wing", Position.FRONTWING, 9, Map.of());          // ยืน MF = แดง
        Player benchFit = p("Mid", Position.MIDFIELD, 5, Map.of());              // ตรงช่อง = เขียว
        Player[] r = SubstitutionAdvisor.recommend(lineup(cb, mf, st), List.of(benchFresh, benchFit),
                Set.of(), Set.of());
        assertSame(mf, r[0]);
        assertSame(benchFit, r[1]);
    }

    @Test
    void yellowCardMakesAStarterMoreLikelyToGo() {
        Player a = p("A", Position.CENTER_BACK, 6, Map.of());
        Player b = p("B", Position.MIDFIELD, 5, Map.of());
        Player sub = p("Sub", Position.CENTER_BACK, 8, Map.of(Position.MIDFIELD, PositionFit.GOOD));
        Player[] r = SubstitutionAdvisor.recommend(lineup(a, b), List.of(sub), Set.of(), Set.of("A"));
        assertSame(a, r[0]); // 6-2 = 4 < 5
    }

    @Test
    void neverPairsAGoalkeeperWithAnOutfielder() {
        Player keeper = gk("GK", 2);
        Player cb = p("CB", Position.CENTER_BACK, 8, Map.of());
        Map<Slot, Player> l = new LinkedHashMap<>();
        l.put(new Slot(Position.GOALKEEPER, Side.CENTER, 0), keeper);
        l.put(new Slot(Position.CENTER_BACK, Side.CENTER, 0), cb);
        Player outBench = p("Out", Position.CENTER_BACK, 9, Map.of());
        Player[] r = SubstitutionAdvisor.recommend(l, List.of(outBench), Set.of(), Set.of());
        assertSame(cb, r[0]);  // GK เหนื่อยสุดแต่ไม่มี GK สำรอง จึงข้ามไปคนถัดไป
        assertSame(outBench, r[1]);
        Player[] r2 = SubstitutionAdvisor.recommend(l, List.of(gk("BGK", 9), outBench), Set.of(), Set.of());
        assertSame(keeper, r2[0]);
    }

    @Test
    void unavailablePlayersAreSkippedAndNullWhenNoPair() {
        Player cb = p("CB", Position.CENTER_BACK, 3, Map.of());
        Player sub = p("Sub", Position.CENTER_BACK, 9, Map.of());
        assertNull(SubstitutionAdvisor.recommend(lineup(cb), List.of(sub), Set.of(sub), Set.of()));
        assertNull(SubstitutionAdvisor.recommend(lineup(cb), List.of(), Set.of(), Set.of()));
    }

    @Test
    void equalFitFallsBackToTheFreshestBenchPlayer() {
        Player cb = p("CB", Position.CENTER_BACK, 3, Map.of());
        Player s1 = p("S1", Position.CENTER_BACK, 5, Map.of());
        Player s2 = p("S2", Position.CENTER_BACK, 9, Map.of());
        assertSame(s2, SubstitutionAdvisor.recommend(lineup(cb), List.of(s1, s2), Set.of(), Set.of())[1]);
    }

    @Test
    void noRecommendationWhenEveryReplacementIsRed() {
        Player cb = p("CB", Position.CENTER_BACK, 3, Map.of());
        Player mf = p("MF", Position.MIDFIELD, 8, Map.of());
        Player wing = p("Wing", Position.FRONTWING, 9, Map.of());   // แดงทั้งที่ช่อง CB และ MF
        assertNull(SubstitutionAdvisor.recommend(lineup(cb, mf), List.of(wing), Set.of(), Set.of()));
    }

    @Test
    void skipsAStarterWhoseBestReplacementIsRedAndRecommendsTheNextOne() {
        Player cb = p("CB", Position.CENTER_BACK, 3, Map.of());
        Player mf = p("MF", Position.MIDFIELD, 8, Map.of());
        Player mid = p("Mid", Position.MIDFIELD, 9, Map.of());      // เขียวที่ช่อง MF แต่แดงที่ช่อง CB
        Player[] r = SubstitutionAdvisor.recommend(lineup(cb, mf), List.of(mid), Set.of(), Set.of());
        assertSame(mf, r[0]);
        assertSame(mid, r[1]);
    }

    @Test
    void orangeReplacementIsStillRecommended() {
        Player cb = p("CB", Position.CENTER_BACK, 3, Map.of());
        Player sub = p("Sub", Position.MIDFIELD, 9, Map.of(Position.CENTER_BACK, PositionFit.FAIR));
        Player[] r = SubstitutionAdvisor.recommend(lineup(cb), List.of(sub), Set.of(), Set.of());
        assertSame(sub, r[1]);
    }
}
