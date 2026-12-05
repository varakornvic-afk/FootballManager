package football.logic;

import football.model.*;
import org.junit.jupiter.api.Test;

import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

/**
 * เช็กโบนัส/โทษจากค่า Defense: แผน Counter Attack ดูแบ็ก (FULLBACK) และแผน Possession ดูกองหน้า (STRIKER, FRONTWING)
 * สูงกว่าค่ากลางได้โบนัส ต่ำกว่าถูกหัก และถ้าไม่มีตัวในตำแหน่งนั้นก็ไม่คิด
 */
class DefenseBonusTest {

    private static final double EPS = 1e-9;
    private static final int[] BAL = {4, 4, 4, 4, 4, 4};

    /** stats = pace, passing, heading, stamina, shoot, defense (ผลรวมต้อง 24) */
    private static int[] withDefense(int defense) {
        return switch (defense) {
            case 1 -> new int[]{5, 5, 5, 5, 3, 1};
            case 2 -> new int[]{5, 5, 4, 5, 3, 2};
            case 4 -> BAL;
            case 5 -> new int[]{4, 4, 4, 3, 4, 5};
            case 8 -> new int[]{3, 3, 3, 4, 3, 8};
            default -> throw new IllegalArgumentException();
        };
    }

    /** ทีมที่ทุกคนใช้ค่า BAL ยกเว้นตำแหน่ง target ที่ใช้ Defense ตามที่กำหนด */
    private static TeamSetup team(String prefix, Tactic tactic, Formation formation, Set<Position> target, int defense) {
        List<Player> starters = new ArrayList<>();
        starters.add(new GoalKeeper(prefix + "GK", 2, 3, 2, 3, 2, 3, 9));
        int n = 0;
        for (Position pos : Position.values()) {
            if (pos == Position.GOALKEEPER) continue;
            for (int i = 0; i < formation.getSlots().count(pos); i++) {
                int[] q = target.contains(pos) ? withDefense(defense) : BAL;
                starters.add(new Player(prefix + "F" + n++, pos, q[0], q[1], q[2], q[3], q[4], q[5]));
            }
        }
        List<Player> bench = new ArrayList<>();
        for (int i = 0; i < 5; i++) {
            bench.add(new Player(prefix + "B" + i, starters.get(1 + 2 * i).getPosition(), 4, 4, 4, 4, 4, 4));
        }
        return TeamSetup.create(tactic, formation, Stance.NORMAL, starters, bench);
    }

    private static Player shooter(TeamSetup t) {
        return t.getStarters().stream().filter(p -> p.getPosition() == Position.MIDFIELD).findFirst().orElseThrow();
    }

    private static double chance(TeamSetup attacker) {
        TeamSetup defender = team("D", new WidePlay(), new Formation442(), Set.of(), 4);
        return MatchEngine.shotConversionChance(attacker, defender, shooter(attacker));
    }

    private static final Set<Position> FB = Set.of(Position.FULLBACK);
    private static final Set<Position> FWD = Set.of(Position.STRIKER, Position.FRONTWING);

    @Test
    void counterAttackRewardsGoodFullbackDefenseAndPunishesBad() {
        Formation f = new Formation442();
        double neutral = chance(team("A", new CounterAttack(), f, FB, 4));
        double good = chance(team("A", new CounterAttack(), f, FB, 8));
        double bad = chance(team("A", new CounterAttack(), f, FB, 1));

        assertTrue(good > neutral, "good fullback defense must help Counter Attack");
        assertTrue(bad < neutral, "bad fullback defense must hurt Counter Attack");
        assertEquals(MatchEngine.COUNTER_FB_DEFENSE_MAX, good - neutral, EPS, "bonus is capped");
        assertEquals(-MatchEngine.COUNTER_FB_DEFENSE_MAX, bad - neutral, EPS, "penalty is capped too");

        // ต่างจากค่ากลาง 1 แต้ม (Defense 5 เทียบ 4) ได้ 0.02 ตามอัตราต่อแต้ม
        double slightlyGood = chance(team("A", new CounterAttack(), f, FB, 5));
        assertEquals(MatchEngine.COUNTER_FB_DEFENSE_PER_POINT, slightlyGood - neutral, EPS);
    }

    @Test
    void counterAttackIgnoresFullbackDefenseWhenNoFullbackOnPitch() {
        Formation f = new Formation343(); // ไม่มี FULLBACK
        double a = chance(team("A", new CounterAttack(), f, FB, 8));
        double b = chance(team("A", new CounterAttack(), f, FB, 1));
        assertEquals(a, b, EPS);
    }

    @Test
    void possessionIgnoresFullbackDefense() {
        Formation f = new Formation442();
        assertEquals(chance(team("A", new Possession(), f, FB, 8)), chance(team("A", new Possession(), f, FB, 1)), EPS);
    }

    @Test
    void possessionRewardsGoodForwardDefenseAndPunishesBad() {
        Formation f = new Formation433(); // มีทั้ง ST และ FW
        double good = chance(team("A", new Possession(), f, FWD, 5));
        double bad = chance(team("A", new Possession(), f, FWD, 1));
        double two = chance(team("A", new Possession(), f, FWD, 2));

        assertTrue(good > two, "higher forward defense helps");
        assertTrue(two > bad, "each point counts");
        assertTrue(good - bad <= 2 * MatchEngine.POSSESSION_FWD_DEFENSE_MAX + EPS, "bonus plus penalty stay within cap");
        assertTrue(bad < chance(team("A", new Possession(), f, Set.of(), 4)), "very low forward defense is below neutral");
    }

    @Test
    void averageDefenseIsZeroWhenNobodyPlaysThePosition() {
        TeamSetup t = team("A", new Possession(), new Formation442(), FWD, 5); // 4-4-2 ไม่มี FRONTWING
        assertEquals(0.0, MatchEngine.averageDefense(t, Position.FRONTWING), EPS);
        assertEquals(5.0, MatchEngine.averageDefense(t, Position.STRIKER, Position.FRONTWING), EPS);
    }

    @Test
    void counterAttackIgnoresForwardDefense() {
        Formation f = new Formation433();
        assertEquals(chance(team("A", new CounterAttack(), f, FWD, 5)), chance(team("A", new CounterAttack(), f, FWD, 1)), EPS);
    }

    // Wide Play: Passing ของแบ็ก (stats = pace, passing, heading, stamina, shoot, defense)

    private static TeamSetup wideTeam(Formation f, int[] fbStats) {
        List<Player> starters = new ArrayList<>();
        starters.add(new GoalKeeper("WGK", 2, 3, 2, 3, 2, 3, 9));
        int n = 0;
        for (Position pos : Position.values()) {
            if (pos == Position.GOALKEEPER) continue;
            for (int i = 0; i < f.getSlots().count(pos); i++) {
                int[] q = pos == Position.FULLBACK ? fbStats : BAL;
                starters.add(new Player("W" + n++, pos, q[0], q[1], q[2], q[3], q[4], q[5]));
            }
        }
        List<Player> bench = new ArrayList<>();
        for (int i = 0; i < 5; i++) bench.add(new Player("WB" + i, starters.get(1 + 2 * i).getPosition(), 4, 4, 4, 4, 4, 4));
        return TeamSetup.create(new WidePlay(), f, Stance.NORMAL, starters, bench);
    }

    private static final int[] FB_PASS_GOOD = {3, 8, 3, 3, 3, 4};
    private static final int[] FB_PASS_BAD = {5, 1, 5, 5, 4, 4};
    private static final int[] FB_PASS_ONE_ABOVE = {4, 5, 4, 3, 4, 4}; // Passing 5 (สูงกว่าค่ากลาง 4.25 อยู่ 0.75)

    @Test
    void widePlayRewardsGoodFullbackPassingAndPunishesBad() {
        Formation f = new Formation442();
        double neutral = chance(wideTeam(f, BAL));
        double good = chance(wideTeam(f, FB_PASS_GOOD));
        double bad = chance(wideTeam(f, FB_PASS_BAD));

        assertEquals(MatchEngine.WIDE_FB_PASSING_MAX, good - neutral
                + (4 - MatchEngine.NEUTRAL_FB_PASSING) * MatchEngine.WIDE_FB_PASSING_PER_POINT, EPS,
                "good passing is capped");
        assertEquals(-MatchEngine.WIDE_FB_PASSING_MAX, bad - neutral
                + (4 - MatchEngine.NEUTRAL_FB_PASSING) * MatchEngine.WIDE_FB_PASSING_PER_POINT, EPS,
                "bad passing is capped");
        assertTrue(good > neutral && neutral > bad);
    }

    @Test
    void widePlayFollowsPerPointRateInsideTheCap() {
        Formation f = new Formation442();
        double base = chance(wideTeam(f, BAL));
        double above = chance(wideTeam(f, FB_PASS_ONE_ABOVE));
        assertEquals(MatchEngine.WIDE_FB_PASSING_PER_POINT, above - base, EPS);
    }

    @Test
    void widePlayIgnoresFullbackPassingWhenNoFullbackOnPitch() {
        Formation f = new Formation343(); // ไม่มี FULLBACK
        assertEquals(chance(wideTeam(f, FB_PASS_GOOD)), chance(wideTeam(f, FB_PASS_BAD)), EPS);
    }

    @Test
    void averagePassingReadsOnlyTheRequestedPositions() {
        TeamSetup t = wideTeam(new Formation442(), FB_PASS_GOOD);
        assertEquals(8.0, MatchEngine.averagePassing(t, Position.FULLBACK), EPS);
        assertEquals(0.0, MatchEngine.averagePassing(t, Position.FRONTWING), EPS); // 4-4-2 ไม่มี FRONTWING
    }
}
