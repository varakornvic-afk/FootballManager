package football.logic;

import football.model.*;
import org.junit.jupiter.api.Test;

import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

/**
 * เช็กโบนัส/โทษจากค่า Defense: แผน Counter Attack ดูแบ็ก (FULLBACK) และแผน Possession ดูกองหน้า (STRIKER, FRONTWING) เป็นส่วนแบ่งการบุกใน TacticalEdge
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
            case 6 -> new int[]{4, 4, 3, 3, 4, 6};
            case 9 -> new int[]{3, 3, 3, 3, 3, 9};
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

    /** โอกาสทำประตูของคู่แข่ง (ผู้ยิง Wide Play มาตรฐาน) เมื่อยิงใส่ทีม defender */
    private static double chanceAgainst(TeamSetup defender) {
        TeamSetup attacker = team("S", new WidePlay(), new Formation442(), Set.of(), 4);
        return MatchEngine.shotConversionChance(attacker, defender, shooter(attacker));
    }

    private static final Set<Position> FB = Set.of(Position.FULLBACK);
    private static final Set<Position> FWD = Set.of(Position.STRIKER, Position.FRONTWING);

    @Test
    void counterAttackRewardsGoodFullbackDefenseButNeverPunishes() {
        Formation f = new Formation442();
        TeamSetup refTeam = team("A", new CounterAttack(), f, FB, 4);
        TeamSetup goodTeam = team("A", new CounterAttack(), f, FB, 9);
        TeamSetup badTeam = team("A", new CounterAttack(), f, FB, 1);
        double ref = chanceAgainst(refTeam);
        double at4 = MatchEngine.counterFullbackDefenseBonus(4);

        assertTrue(chanceAgainst(goodTeam) < ref, "solid fullbacks must lower the opponent's chance against Counter Attack");
        assertEquals(ref, chanceAgainst(badTeam), EPS, "leaky fullbacks are not punished (Defense outfield no longer feeds the shot block)");
        // แยกผลของ defenseBlock (Saving GK) ออก เหลือเฉพาะโบนัสแบ็กของ Counter
        assertEquals(-(MatchEngine.COUNTER_FB_DEFENSE_MAX - at4), tacticPart(goodTeam, refTeam), EPS, "bonus is capped");
        assertEquals(0.0, tacticPart(badTeam, refTeam), EPS, "no extra penalty below the neutral value");

        TeamSetup fiveTeam = team("A", new CounterAttack(), f, FB, 5);
        assertEquals(-(MatchEngine.counterFullbackDefenseBonus(5) - at4), tacticPart(fiveTeam, refTeam), EPS);
    }

    /** ผลต่างโอกาสยิงของ t เทียบ ref โดยหักส่วนที่มาจาก defenseBlock ออก */
    private static double tacticPart(TeamSetup t, TeamSetup ref) {
        double blockEffect = -(MatchEngine.defenseBlock(t) - MatchEngine.defenseBlock(ref)) * MatchEngine.SHOT_SKILL_PER_POINT;
        return chanceAgainst(t) - chanceAgainst(ref) - blockEffect;
    }

    @Test
    void counterFullbackBonusOnlyAboveNeutral() {
        assertEquals(0, MatchEngine.counterFullbackDefenseBonus(MatchEngine.NEUTRAL_FB_DEFENSE), EPS);
        assertEquals(0.06 * 1.0, MatchEngine.counterFullbackDefenseBonus(MatchEngine.NEUTRAL_FB_DEFENSE + 1), EPS);
        assertEquals(0.0, MatchEngine.counterFullbackDefenseBonus(MatchEngine.NEUTRAL_FB_DEFENSE - 1), EPS);
        assertEquals(0.0, MatchEngine.counterFullbackDefenseBonus(1), EPS);
        assertEquals(0.07, MatchEngine.counterFullbackDefenseBonus(9), EPS);
    }

    @Test
    void counterAttackIgnoresFullbackDefenseWhenNoFullbackOnPitch() {
        Formation f = new Formation343(); // ไม่มี FULLBACK
        double a = chanceAgainst(team("A", new CounterAttack(), f, FB, 8));
        double b = chanceAgainst(team("A", new CounterAttack(), f, FB, 1));
        assertEquals(a, b, EPS);
    }

    @Test
    void counterFullbackDefenseOnlyCountsWhenDefending() {
        Formation f = new Formation442();
        assertEquals(chance(team("A", new CounterAttack(), f, FB, 8)), chance(team("A", new CounterAttack(), f, FB, 1)), EPS);
    }

    @Test
    void possessionIgnoresFullbackDefense() {
        Formation f = new Formation442();
        assertEquals(chance(team("A", new Possession(), f, FB, 8)),
                chance(team("A", new Possession(), f, FB, 1)), EPS);
    }

    /** ส่วนแบ่งการบุกจากฝีมือตามแผน (tacticSkill) ของ attacker เทียบทีมรับมาตรฐาน */
    private static double skill(TeamSetup attacker) {
        TeamSetup defender = team("D", new WidePlay(), new Formation442(), Set.of(), 4);
        return TacticalEdge.of(attacker, defender).tacticSkill();
    }

    @Test
    void forwardDefenseNoLongerChangesPossessionAttacks() {
        Formation f = new Formation433();
        assertEquals(skill(team("A", new Possession(), f, FWD, 5)), skill(team("A", new Possession(), f, FWD, 1)), EPS);
    }

    @Test
    void forwardDefenseNoLongerChangesPossessionShotConversion() {
        Formation f = new Formation433();
        assertEquals(chance(team("A", new Possession(), f, FWD, 5)), chance(team("A", new Possession(), f, FWD, 1)), EPS);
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
        assertEquals(skill(team("A", new CounterAttack(), f, FWD, 5)), skill(team("A", new CounterAttack(), f, FWD, 1)), EPS);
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

    private static double fullbackShare(Formation f, int[] fbStats) {
        return TacticalEdge.of(wideTeam(f, fbStats), wideTeam(f, BAL)).tacticSkill();
    }

    @Test
    void widePlayRewardsGoodFullbackPassingAndPunishesBad() {
        Formation f = new Formation442();
        // Passing 8 => (8 - 4.25) * 0.025 = 0.094 ชนเพดาน / Passing 1 => ติดเพดานฝั่งลบ
        assertEquals(TacticalEdge.WIDE_FB_PASSING_MAX, fullbackShare(f, FB_PASS_GOOD), EPS, "good passing is capped");
        assertEquals(-TacticalEdge.WIDE_FB_PASSING_MAX, fullbackShare(f, FB_PASS_BAD), EPS, "bad passing is capped");
    }

    @Test
    void widePlayFullbackPassingFollowsPerPointRateInsideTheCap() {
        Formation f = new Formation442();
        double base = fullbackShare(f, BAL);   // Passing 4: (4 - 4.25) * 0.025
        double above = fullbackShare(f, FB_PASS_ONE_ABOVE); // Passing 5
        assertEquals((4 - TacticalEdge.NEUTRAL_FB_PASSING) * TacticalEdge.WIDE_FB_PASSING_PER_POINT, base, EPS);
        assertEquals(TacticalEdge.WIDE_FB_PASSING_PER_POINT, above - base, EPS);
    }

    @Test
    void widePlayIgnoresFullbackPassingWhenNoFullbackOnPitch() {
        Formation f = new Formation343(); // ไม่มี FULLBACK
        assertEquals(0.0, fullbackShare(f, FB_PASS_GOOD), EPS);
        assertEquals(0.0, fullbackShare(f, FB_PASS_BAD), EPS);
    }

    @Test
    void fullbackPassingDoesNotChangeGoalConversion() {
        Formation f = new Formation442();
        assertEquals(chance(wideTeam(f, FB_PASS_GOOD)), chance(wideTeam(f, FB_PASS_BAD)), EPS);
    }

    @Test
    void averagePassingReadsOnlyTheRequestedPositions() {
        TeamSetup t = wideTeam(new Formation442(), FB_PASS_GOOD);
        assertEquals(8.0, MatchEngine.averagePassing(t, Position.FULLBACK), EPS);
        assertEquals(0.0, MatchEngine.averagePassing(t, Position.FRONTWING), EPS); // 4-4-2 ไม่มี FRONTWING
    }
}
