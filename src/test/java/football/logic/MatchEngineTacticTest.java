package football.logic;

import football.event.MatchEvent;
import football.model.*;
import org.junit.jupiter.api.Test;

import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

/**
 * เช็กว่าแผน (beats/exposure), ฟอร์เมชัน (control/attack/defense/fitFor), ความเข้ากับแผนของตัวผู้เล่น,
 * คู่ปะทะตามตำแหน่ง (ST-CB, FW-FB, MW-MF), ฝีมือผู้ยิงกับแนวรับ, Stance, ใบแดง และการลงผิดตำแหน่ง
 * มีผลต่อ MatchEngine / TacticalEdge จริง
 */
class MatchEngineTacticTest {

    private static final double EPS = 1e-9;

    private static final List<Position> OUTFIELD_POSITIONS = Arrays.stream(Position.values())
            .filter(p -> p != Position.GOALKEEPER)
            .toList();

    // ค่าพลังรวม 24 เหมือนกันทุกแบบ (pace, passing, heading, stamina, shoot, defense)
    private static final int[] NORMAL = {4, 4, 4, 4, 4, 4};
    private static final int[] FAST   = {8, 3, 3, 4, 2, 4};
    private static final int[] SLOW   = {2, 5, 4, 4, 5, 4};

    // ตัวช่วยสร้างผู้เล่นและทีม

    /** สร้างชุดค่าพลังรวม 24 (stamina 4 คงที่ shoot คิดจากส่วนที่เหลือ) */
    private static int[] stats(int pace, int passing, int heading, int defense) {
        int shoot = 20 - pace - passing - heading - defense;
        if (shoot < 1) throw new IllegalArgumentException("stats exceed the 24-point budget");
        return new int[]{pace, passing, heading, 4, shoot, defense};
    }

    private static Player outfield(String name, Position position, int[] s) {
        return new Player(name, position, s[0], s[1], s[2], s[3], s[4], s[5]);
    }

    private static Player defaultKeeper(String prefix) {
        return new GoalKeeper(prefix + "GK", 2, 3, 2, 3, 2, 3, 9);
    }

    private static Player strongKeeper(String prefix) {
        return new GoalKeeper(prefix + "GK", 2, 2, 2, 3, 2, 3, 10); // saving 10
    }

    /** GK ที่ปรับแค่ passing (ค่าพลังรวมยัง 24 โดยหัก saving ออกตามส่วนที่เพิ่ม) */
    private static Player keeperWithPassing(String prefix, int passing) {
        return new GoalKeeper(prefix + "GK", 2, passing, 2, 3, 2, 3, 12 - passing);
    }

    private static Player weakKeeper(String prefix) {
        return new GoalKeeper(prefix + "GK", 6, 5, 4, 3, 2, 1, 3);  // saving 3
    }

    /** ตำแหน่งผู้เล่นสนาม 10 คน ตรงตามสล็อตของฟอร์เมชันพอดี */
    private static List<Position> slotPositions(Formation formation) {
        List<Position> list = new ArrayList<>();
        for (Position p : OUTFIELD_POSITIONS) {
            for (int i = 0; i < formation.getSlots().count(p); i++) list.add(p);
        }
        return list;
    }

    /** ตัวจริงสนาม 10 คนตามสล็อต ใช้ค่าพลัง base ยกเว้นตำแหน่งที่กำหนดเองใน custom */
    private static List<Player> lineup(String prefix, Formation f, int[] base, Map<Position, int[]> custom) {
        List<Position> positions = slotPositions(f);
        List<Player> list = new ArrayList<>();
        for (int i = 0; i < positions.size(); i++) {
            Position pos = positions.get(i);
            list.add(outfield(prefix + "F" + i, pos, custom.getOrDefault(pos, base)));
        }
        return list;
    }

    private static List<Player> lineup(String prefix, Formation f, Map<Position, int[]> custom) {
        return lineup(prefix, f, NORMAL, custom);
    }

    /** สร้างทีมจากผู้เล่นสนาม 10 คน (ตัวสำรอง 5 คนมีสัดส่วนตำแหน่งเหมือนตัวจริง ค่าพลังปกติ) */
    private static TeamSetup teamOf(String prefix, Tactic tactic, Formation formation, Stance stance,
                                    List<Player> outfield10, Player keeper) {
        List<Player> starters = new ArrayList<>();
        starters.add(keeper);
        starters.addAll(outfield10);
        List<Player> bench = new ArrayList<>();
        for (int i = 0; i < 5; i++) {
            bench.add(outfield(prefix + "B" + i, outfield10.get(2 * i).getPosition(), NORMAL));
        }
        return TeamSetup.create(tactic, formation, stance, starters, bench);
    }

    private static TeamSetup team(String prefix, Tactic tactic, Formation formation, Stance stance,
                                  int[] starterStats, int[] benchStats, List<Position> positions) {
        List<Player> starters = new ArrayList<>();
        starters.add(defaultKeeper(prefix));
        for (int i = 0; i < 10; i++) {
            starters.add(outfield(prefix + "F" + i, positions.get(i), starterStats));
        }
        List<Player> bench = new ArrayList<>();
        for (int i = 0; i < 5; i++) {
            bench.add(outfield(prefix + "B" + i, positions.get(2 * i), benchStats));
        }
        return TeamSetup.create(tactic, formation, stance, starters, bench);
    }

    private static TeamSetup team(String prefix, Tactic tactic, Formation formation, Stance stance) {
        return team(prefix, tactic, formation, stance, NORMAL, NORMAL, slotPositions(formation));
    }

    private static TeamSetup team(String prefix, Tactic tactic, Stance stance) {
        return team(prefix, tactic, new Formation442(), stance);
    }

    /** ทีม 4-4-2 แผน Counter Attack ค่าพลังปกติ ตัวสนามค่าพลัง base ทั้งหมด */
    private static TeamSetup plainTeam(String prefix, Formation f, int[] base, Player keeper) {
        return teamOf(prefix, new CounterAttack(), f, Stance.NORMAL, lineup(prefix, f, base, Map.of()), keeper);
    }

    // ชนะทางแผน / exposure

    @Test
    void identicalTeamsAreEven() {
        TeamSetup a = team("H", new CounterAttack(), Stance.NORMAL);
        TeamSetup b = team("A", new CounterAttack(), Stance.NORMAL);

        assertEquals(0.5, MatchEngine.homeEventShare(a, b), EPS);
    }

    @Test
    void winningTheTacticMatchupGivesMoreChances() {
        TeamSetup counter = team("H", new CounterAttack(), Stance.NORMAL);
        // Possession ที่แนวหลังจ่ายไม่เก่ง (Passing 2) และกองหน้า Defense 1 ไม่ได้โบนัสตามแผน จึงเหลือแค่ผลแพ้ทาง Counter
        Formation f = new Formation442();
        Map<Position, int[]> plainSkill = Map.of(
                Position.CENTER_BACK, stats(4, 2, 3, 3), Position.FULLBACK, stats(4, 2, 3, 3),
                Position.STRIKER, stats(4, 4, 4, 1));
        TeamSetup possession = teamOf("A", new Possession(), f, Stance.NORMAL, lineup("A", f, plainSkill), defaultKeeper("A"));

        assertTrue(MatchEngine.homeEventShare(counter, possession) > 0.5);
        assertTrue(MatchEngine.homeEventShare(possession, counter) < 0.5);
    }

    @Test
    void tacticCycleIsComplete() {
        Tactic counter = new CounterAttack();
        Tactic possession = new Possession();
        Tactic wide = new WidePlay();

        assertTrue(counter.beats(possession));
        assertTrue(possession.beats(wide));
        assertTrue(wide.beats(counter));
        assertFalse(possession.beats(counter));
        assertFalse(wide.beats(possession));
        assertFalse(counter.beats(wide));
    }

    @Test
    void sharesAreMirrorImages() {
        TeamSetup counter = team("H", new CounterAttack(), new Formation532(), Stance.ALL_OUT_ATTACK);
        TeamSetup possession = team("A", new Possession(), new Formation433(), Stance.NORMAL);

        double homeSide = MatchEngine.homeEventShare(counter, possession);
        double awaySide = MatchEngine.homeEventShare(possession, counter);

        assertEquals(1.0, homeSide + awaySide, EPS);
    }

    @Test
    void beingBeatenCostsMoreWithAHighExposureFormation() {
        TeamSetup counter = team("H", new CounterAttack(), Stance.NORMAL);
        // Possession ถูก Counter Attack ชนะทาง: 4-4-2 (exposure 0.5) vs 3-4-3 (exposure 1.5)
        TeamSetup safe = team("A", new Possession(), new Formation442(), Stance.NORMAL);
        TeamSetup exposed = team("B", new Possession(), new Formation343(), Stance.NORMAL);

        double lossWhenSafe = TacticalEdge.of(safe, counter).tacticMatchup();
        double lossWhenExposed = TacticalEdge.of(exposed, counter).tacticMatchup();

        assertEquals(-TacticalEdge.TACTIC_WIN_SHARE * 0.5, lossWhenSafe, EPS);
        assertEquals(-TacticalEdge.TACTIC_WIN_SHARE * 1.5, lossWhenExposed, EPS);
        assertTrue(MatchEngine.homeEventShare(counter, exposed) > MatchEngine.homeEventShare(counter, safe));
    }

    @Test
    void widePlayBeatsCounterAttackByLessThanTheOtherMatchups() {
        Formation f = new Formation442(); // exposure 0.5
        TeamSetup wide = team("W", new WidePlay(), f, Stance.NORMAL);
        TeamSetup counter = team("C", new CounterAttack(), f, Stance.NORMAL);
        TeamSetup possession = team("P", new Possession(), f, Stance.NORMAL);

        double wideBeatsCounter = TacticalEdge.of(wide, counter).tacticMatchup();
        double possessionBeatsWide = TacticalEdge.of(possession, wide).tacticMatchup();

        // Wide ชนะ Counter ได้ (0.04 - 0.02) x exposure ส่วน Counter แพ้เต็ม 0.04 x exposure
        assertEquals((TacticalEdge.TACTIC_WIN_SHARE - TacticalEdge.WIDE_VS_COUNTER_REDUCTION) * 0.5, wideBeatsCounter, EPS);
        assertEquals(-TacticalEdge.TACTIC_WIN_SHARE * 0.5, TacticalEdge.of(counter, wide).tacticMatchup(), EPS);
        // คู่อื่นยังชนะเต็มค่าเดิม
        assertEquals(TacticalEdge.TACTIC_WIN_SHARE * 0.5, possessionBeatsWide, EPS);
        assertTrue(wideBeatsCounter < possessionBeatsWide);
    }

    // ฟอร์เมชัน

    @Test
    void specialistFormationGivesABonusAndOffPlanFormationACost() {
        TeamSetup possessionIn433 = team("H", new Possession(), new Formation433(), Stance.NORMAL);
        TeamSetup counterIn433 = team("H", new CounterAttack(), new Formation433(), Stance.NORMAL);
        TeamSetup versatile = team("H", new Possession(), new Formation442(), Stance.NORMAL);
        TeamSetup opponent = team("A", new CounterAttack(), Stance.NORMAL);

        assertEquals(0.03, TacticalEdge.of(possessionIn433, opponent).formationFit(), EPS);
        assertEquals(-0.01, TacticalEdge.of(counterIn433, opponent).formationFit(), EPS);
        assertEquals(0.0, TacticalEdge.of(versatile, opponent).formationFit(), EPS);
    }

    @Test
    void formationDoesNotChangeTheShotChanceByItself() {
        // ฟอร์เมชันไม่มีค่าโจมตี/ป้องกันของตัวเองแล้ว ผู้ยิงและทีมรับเดียวกันได้โอกาสเท่ากันไม่ว่าฟอร์เมชันไหน
        TeamSetup attack343 = team("H", new CounterAttack(), new Formation343(), Stance.NORMAL);
        TeamSetup attack532 = team("H", new CounterAttack(), new Formation532(), Stance.NORMAL);
        TeamSetup defender = team("A", new CounterAttack(), new Formation442(), Stance.NORMAL);

        double with343 = MatchEngine.shotConversionChance(attack343, defender, attack343.getStarters().get(1));
        double with532 = MatchEngine.shotConversionChance(attack532, defender, attack532.getStarters().get(1));

        assertEquals(with343, with532, EPS);
    }

    // ฝีมือผู้ยิงกับแนวรับ

    @Test
    void anAverageTeamHasAnAverageDefenseBlock() {
        TeamSetup average = team("A", new CounterAttack(), Stance.NORMAL);

        // 1.8 x (Saving / 2) ของ GK ในทีมทดสอบ (Defense ตัวสนามไม่นับ)
        assertEquals(MatchEngine.KEEPER_BLOCK_WEIGHT * (9 / 2.0), MatchEngine.defenseBlock(average), EPS);
        assertEquals(MatchEngine.NEUTRAL_BLOCK, MatchEngine.defenseBlock(average), 0.3);
    }

    @Test
    void outfieldDefenseDoesNotChangeTheDefenseBlock() {
        Formation f = new Formation442();
        TeamSetup low = team("L", new CounterAttack(), f, Stance.NORMAL, new int[]{4, 4, 4, 4, 7, 1}, NORMAL, slotPositions(f));
        TeamSetup high = team("H", new CounterAttack(), f, Stance.NORMAL, new int[]{4, 4, 4, 4, 1, 7}, NORMAL, slotPositions(f));
        assertEquals(MatchEngine.defenseBlock(low), MatchEngine.defenseBlock(high), EPS);
    }

    @Test
    void aTiredGoalkeeperMakesTheDefenseBlockWeaker() {
        TeamSetup team = team("A", new CounterAttack(), Stance.NORMAL);
        double fresh = MatchEngine.defenseBlock(team);

        Player keeper = team.getStarters().stream()
                .filter(p -> p.getPosition() == Position.GOALKEEPER).findFirst().orElseThrow();
        keeper.setStamina(0);

        // Saving 9 ที่หมดแรงใช้ได้แค่ GOALKEEPER_MIN_FACTOR ของค่าเดิม
        double expectedLoss = MatchEngine.KEEPER_BLOCK_WEIGHT * (9 / 2.0) * (1 - Fatigue.GOALKEEPER_MIN_FACTOR);
        assertEquals(fresh - expectedLoss, MatchEngine.defenseBlock(team), EPS);
    }

    @Test
    void aBetterShooterScoresMoreOften() {
        Player sharp = outfield("HI", Position.STRIKER, new int[]{3, 3, 3, 4, 7, 4});
        Player blunt = outfield("LO", Position.STRIKER, new int[]{5, 5, 4, 4, 1, 5});
        TeamSetup attacker = team("H", new CounterAttack(), Stance.NORMAL);
        TeamSetup defender = team("A", new CounterAttack(), Stance.NORMAL);

        assertTrue(MatchEngine.shotConversionChance(attacker, defender, sharp)
                > MatchEngine.shotConversionChance(attacker, defender, blunt));
    }

    /** ทีม 4-4-2 (ST 2 ตัว) ที่ ST ทุกตัว Pace ตามกำหนด */
    private static TeamSetup strikersWithPace(String prefix, Tactic tactic, int pace) {
        Formation f = new Formation442();
        return teamOf(prefix, tactic, f, Stance.NORMAL,
                lineup(prefix, f, Map.of(Position.STRIKER, stats(pace, 3, 3, 2))), defaultKeeper(prefix));
    }

    /** ทีมรับที่ CB Heading 5 = ค่ากลาง ไม่ให้โบนัส/โทษ Heading ของ CB ปนในการเทียบ */
    private static TeamSetup neutralHeadingDefender(String prefix, Tactic tactic, Stance stance) {
        Formation f = new Formation442();
        return teamOf(prefix, tactic, f, stance,
                lineup(prefix, f, Map.of(Position.CENTER_BACK, new int[]{4, 4, 5, 4, 3, 4})), defaultKeeper(prefix));
    }

    @Test
    void counterAttackRewardsAFastStrikerLineAndNothingElse() {
        // ผู้ยิง ST กับ FW ค่าพลังเท่ากัน (Shoot ต่ำกว่าค่ากลาง ไม่ได้โบนัส Shoot) ต่างกันแค่ตำแหน่ง
        Player striker = outfield("ST", Position.STRIKER, new int[]{9, 3, 3, 4, 2, 3});
        Player frontwing = outfield("FW", Position.FRONTWING, new int[]{9, 3, 3, 4, 2, 3});
        TeamSetup defender = team("A", new CounterAttack(), Stance.NORMAL);

        double[][] cases = {{9, MatchEngine.COUNTER_STRIKER_MAX}, // (9 - 6.5) x 0.06 = 0.15 ชนเพดาน 0.08
                {8, MatchEngine.COUNTER_STRIKER_MAX},              // (8 - 6.5) x 0.06 = 0.09 ชนเพดาน
                {7, MatchEngine.COUNTER_STRIKER_PER_POINT * (7 - MatchEngine.NEUTRAL_ST_PACE)}, // Pace 7 => 0.03
                {6, 0.0}, {4, 0.0}};                              // ไม่เกินค่ากลาง ไม่ได้ ไม่ถูกหัก
        for (double[] c : cases) {
            TeamSetup counter = strikersWithPace("H" + (int) c[0], new CounterAttack(), (int) c[0]);
            double bonus = MatchEngine.shotConversionChance(counter, defender, striker)
                    - MatchEngine.shotConversionChance(counter, defender, frontwing);
            assertEquals(c[1], bonus, EPS, "ST pace " + c[0]);
        }
        // แผนอื่นไม่ได้โบนัสนี้ (เทียบ ST ผู้ยิงกับ FW ที่มีค่าพลังเท่ากัน ต่างกันแค่ตำแหน่ง)
        TeamSetup wide = strikersWithPace("W", new WidePlay(), 9);
        TeamSetup neutralDefender = neutralHeadingDefender("N", new CounterAttack(), Stance.NORMAL);
        assertEquals(0.0, MatchEngine.shotConversionChance(wide, neutralDefender, striker)
                - MatchEngine.shotConversionChance(wide, neutralDefender, frontwing), EPS);
    }

    @Test
    void counterStrikerPaceBonusUsesTheAverageOfAllStrikers() {
        Formation f = new Formation442();
        Player striker = outfield("ST", Position.STRIKER, new int[]{9, 3, 3, 4, 2, 3});
        Player frontwing = outfield("FW", Position.FRONTWING, new int[]{9, 3, 3, 4, 2, 3});
        TeamSetup defender = team("A", new CounterAttack(), Stance.NORMAL);
        // ST ตัวหนึ่ง Pace 9 อีกตัว Pace 3: เฉลี่ย 6 => ไม่ถึงเกณฑ์ 6.5 ต้องเร็วทั้งคู่
        List<Player> mixed = new ArrayList<>(lineup("M", f, Map.of()));
        int st = 0;
        for (int i = 0; i < mixed.size(); i++) {
            if (mixed.get(i).getPosition() == Position.STRIKER) {
                mixed.set(i, outfield("MS" + i, Position.STRIKER, stats(st++ == 0 ? 9 : 3, 3, 3, 2)));
            }
        }
        TeamSetup counter = teamOf("M", new CounterAttack(), f, Stance.NORMAL, mixed, defaultKeeper("M"));
        assertEquals(6.0, MatchEngine.averageStrikerPace(counter), EPS);
        assertEquals(0.0, MatchEngine.shotConversionChance(counter, defender, striker)
                - MatchEngine.shotConversionChance(counter, defender, frontwing), EPS);
    }

    @Test
    void counterAttackHasNoFlatBonusOnEveryShot() {
        Player shooter = outfield("S", Position.MIDFIELD, NORMAL);
        TeamSetup counter = team("H", new CounterAttack(), Stance.NORMAL);
        TeamSetup possession = team("P", new Possession(), Stance.NORMAL);
        TeamSetup wide = team("W", new WidePlay(), Stance.NORMAL);
        TeamSetup counterDefender = team("A", new CounterAttack(), Stance.NORMAL);

        // เทียบกับแผนเดียวกันที่ไม่มีผลชนะทาง: Counter เจอ Counter vs Wide เจอ Wide
        double counterVsCounter = MatchEngine.shotConversionChance(counter, counterDefender, shooter);
        double wideVsWide = MatchEngine.shotConversionChance(wide, team("B", new WidePlay(), Stance.NORMAL), shooter);
        double possessionVsPossession = MatchEngine.shotConversionChance(possession, team("C", new Possession(), Stance.NORMAL), shooter);

        // Counter vs Counter: ผู้ยิงเป็นกองกลาง ไม่ได้โบนัส ST และไม่มีโบนัสพื้นฐาน; ต่างจาก Wide vs Wide แค่แบ็ก Defense 4 ของ Counter ฝั่งรับ
        assertEquals(wideVsWide - MatchEngine.counterFullbackDefenseBonus(4),
                counterVsCounter, EPS);
        // Possession ก็ไม่มีโบนัสยิงเข้าพื้นฐานเช่นกัน
        assertEquals(wideVsWide, possessionVsPossession, EPS);
    }

    @Test
    void counterAttackGivesNoExtraBonusForSharpShootingStrikers() {
        // Pace เท่ากัน ต่าง Shoot เท่านั้น: ส่วนต่างระหว่าง Counter กับ Wide ต้องเท่ากันไม่ว่า ST ยิงคมแค่ไหน
        Player sharp = outfield("S1", Position.STRIKER, new int[]{5, 3, 3, 4, 8, 1});
        Player plain = outfield("S3", Position.STRIKER, new int[]{5, 4, 3, 4, 5, 3});
        TeamSetup counter = team("H", new CounterAttack(), Stance.NORMAL);
        TeamSetup wide = team("W", new WidePlay(), Stance.NORMAL);
        TeamSetup defender = neutralHeadingDefender("A", new CounterAttack(), Stance.PARK_THE_BUS);

        double sharpGap = MatchEngine.shotConversionChance(counter, defender, sharp)
                - MatchEngine.shotConversionChance(wide, defender, sharp);
        double plainGap = MatchEngine.shotConversionChance(counter, defender, plain)
                - MatchEngine.shotConversionChance(wide, defender, plain);
        assertEquals(plainGap, sharpGap, EPS);
        assertEquals(-MatchEngine.TACTIC_WIN_GOAL, plainGap, EPS);
    }

    @Test
    void wideGainsMoreAttacksFromFastFrontwings() {
        Formation f = new Formation343(); // มี FW 2 ตัว
        TeamSetup opponent = team("A", new WidePlay(), Stance.NORMAL);
        TeamSetup normal = teamOf("N", new WidePlay(), f, Stance.NORMAL, lineup("N", f, Map.of()), defaultKeeper("N"));
        TeamSetup fast = teamOf("F", new WidePlay(), f, Stance.NORMAL,
                lineup("F", f, Map.of(Position.FRONTWING, stats(9, 3, 3, 3))), defaultKeeper("F"));    // Pace 9
        TeamSetup veryFast = teamOf("V", new WidePlay(), f, Stance.NORMAL,
                lineup("V", f, Map.of(Position.FRONTWING, stats(10, 3, 3, 3))), defaultKeeper("V"));  // Pace 10
        TeamSetup slow = teamOf("S", new WidePlay(), f, Stance.NORMAL,
                lineup("S", f, Map.of(Position.FRONTWING, stats(2, 5, 4, 3))), defaultKeeper("S"));   // Pace 2
        TeamSetup counterFast = teamOf("C", new CounterAttack(), f, Stance.NORMAL,
                lineup("C", f, Map.of(Position.FRONTWING, stats(9, 3, 3, 3))), defaultKeeper("C"));

        double base = TacticalEdge.of(normal, opponent).tacticSkill();
        // Pace 8: (8 - 7.0) * 0.02 = 0.02 (Pace เกิน 7 ถึงเริ่มได้โบนัส)
        TeamSetup medium = teamOf("M", new WidePlay(), f, Stance.NORMAL,
                lineup("M", f, Map.of(Position.FRONTWING, stats(8, 3, 3, 3))), defaultKeeper("M"));
        assertEquals((8 - TacticalEdge.NEUTRAL_FW_PACE) * TacticalEdge.WIDE_FW_PACE_PER_POINT,
                TacticalEdge.of(medium, opponent).tacticSkill() - base, EPS);
        // Pace 9: (9 - 7.0) * 0.02 = 0.04 => ชนเพดาน 0.03
        assertEquals(TacticalEdge.WIDE_FW_PACE_MAX, TacticalEdge.of(fast, opponent).tacticSkill() - base, EPS);
        // (10 - 7.0) * 0.02 = 0.06 => ชนเพดาน 0.03
        assertEquals(TacticalEdge.WIDE_FW_PACE_MAX, TacticalEdge.of(veryFast, opponent).tacticSkill() - base, EPS);
        // FW ช้าไม่ถูกหัก
        assertEquals(0.0, TacticalEdge.of(slow, opponent).tacticSkill() - base, EPS);
        // แผนอื่นไม่ได้โบนัสนี้
        assertEquals(0.0, TacticalEdge.of(counterFast, opponent).tacticSkill(), EPS);
        // ไม่แตะโอกาสยิงเข้า
        Player shooter = outfield("S", Position.MIDFIELD, NORMAL);
        assertEquals(MatchEngine.shotConversionChance(normal, opponent, shooter),
                MatchEngine.shotConversionChance(fast, opponent, shooter), EPS);
    }

    @Test
    void wideGainsMoreAttacksFromMidwingsWhoPassWellWithoutAnyPenalty() {
        Formation f = new Formation442(); // MW 2 ตัว
        TeamSetup opponent = team("A", new WidePlay(), Stance.NORMAL);
        TeamSetup normal = teamOf("N", new WidePlay(), f, Stance.NORMAL, lineup("N", f, Map.of()), defaultKeeper("N")); // MW Passing 4
        TeamSetup good = teamOf("G", new WidePlay(), f, Stance.NORMAL,
                lineup("G", f, Map.of(Position.MIDWING, stats(4, 6, 3, 2))), defaultKeeper("G"));  // MW Passing 6
        TeamSetup great = teamOf("H", new WidePlay(), f, Stance.NORMAL,
                lineup("H", f, Map.of(Position.MIDWING, stats(4, 9, 3, 2))), defaultKeeper("H"));  // MW Passing 9
        TeamSetup poor = teamOf("P", new WidePlay(), f, Stance.NORMAL,
                lineup("P", f, Map.of(Position.MIDWING, stats(4, 1, 3, 2))), defaultKeeper("P"));  // MW Passing 1
        TeamSetup counterGood = teamOf("C", new CounterAttack(), f, Stance.NORMAL,
                lineup("C", f, Map.of(Position.MIDWING, stats(4, 6, 3, 2))), defaultKeeper("C"));

        double base = TacticalEdge.of(normal, opponent).tacticSkill();
        // (6 - 5.5) * 0.04
        assertEquals((6 - TacticalEdge.NEUTRAL_MW_PASSING) * TacticalEdge.WIDE_MW_PASSING_PER_POINT,
                TacticalEdge.of(good, opponent).tacticSkill() - base, EPS);
        // (9 - 5.5) * 0.04 = 0.14 => ชนเพดาน
        assertEquals(TacticalEdge.WIDE_MW_PASSING_MAX, TacticalEdge.of(great, opponent).tacticSkill() - base, EPS);
        // MW จ่ายแย่ไม่ถูกหัก
        assertEquals(0.0, TacticalEdge.of(poor, opponent).tacticSkill() - base, EPS);
        // แผนอื่นไม่ได้โบนัสนี้
        assertEquals(0.0, TacticalEdge.of(counterGood, opponent).tacticSkill(), EPS);
        // เพดานของ MW สูงกว่าของแบ็ก
        assertTrue(TacticalEdge.WIDE_MW_PASSING_MAX > TacticalEdge.WIDE_FB_PASSING_MAX);
    }

    @Test
    void wideFrontwingPaceIgnoredWhenNoFrontwingOnPitch() {
        Formation f = new Formation442(); // ไม่มี FRONTWING
        TeamSetup opponent = team("A", new WidePlay(), Stance.NORMAL);
        TeamSetup a = teamOf("A", new WidePlay(), f, Stance.NORMAL,
                lineup("A", f, Map.of(Position.FRONTWING, stats(10, 3, 3, 3))), defaultKeeper("A"));
        TeamSetup b = teamOf("B", new WidePlay(), f, Stance.NORMAL, lineup("B", f, Map.of()), defaultKeeper("B"));
        assertEquals(TacticalEdge.of(b, opponent).tacticSkill(), TacticalEdge.of(a, opponent).tacticSkill(), EPS);
    }

    /** แนวหลัง 4-4-2 = CB 2 + FB 2 (4 คน; GK คิดแยก) กำหนด Passing ของ CB และ FB */
    private static Map<Position, int[]> backline(int centreBackPassing, int fullbackPassing) {
        return Map.of(Position.CENTER_BACK, stats(4, centreBackPassing, 3, 3),
                Position.FULLBACK, stats(4, fullbackPassing, 3, 3));
    }

    @Test
    void possessionGainsMoreAttacksFromAStrongPassingBackline() {
        Formation f = new Formation442();
        TeamSetup opponent = team("A", new Possession(), Stance.NORMAL);
        TeamSetup plain = teamOf("P", new Possession(), f, Stance.NORMAL, lineup("P", f, backline(2, 2)), defaultKeeper("P"));
        TeamSetup good = teamOf("G", new Possession(), f, Stance.NORMAL, lineup("G", f, backline(4, 4)), defaultKeeper("G"));
        TeamSetup great = teamOf("H", new Possession(), f, Stance.NORMAL, lineup("H", f, backline(5, 4)), defaultKeeper("H"));

        // แนวหลัง (CB 2 ตัว + FB 2 ตัว Passing 2) = 8/4 = 2.0 ต่ำกว่าค่ากลาง 3.4 => โดนโทษเต็มเพดาน และ GK Passing 3 ต่ำกว่า 3.5 => โดนโทษของ GK ด้วย (ซ้อนกัน)
        assertEquals(8.0 / 4, TacticalEdge.averageBacklinePassing(plain), EPS);
        double keeperPenalty = (TacticalEdge.NEUTRAL_KEEPER_PASSING - 3) * TacticalEdge.POSSESSION_KEEPER_PASSING_PENALTY_PER_POINT;
        assertEquals(-TacticalEdge.POSSESSION_PASSING_PENALTY_MAX - keeperPenalty, TacticalEdge.of(plain, opponent).tacticSkill(), EPS);
        // CB และ FB Passing 4: 16/4 = 4.0 => (4.0 - 3.4) x 0.08
        assertEquals((16.0 / 4 - TacticalEdge.NEUTRAL_BACKLINE_PASSING) * TacticalEdge.POSSESSION_PASSING_PER_POINT - keeperPenalty,
                TacticalEdge.of(good, opponent).tacticSkill(), EPS);
        // CB Passing 5, FB Passing 4: (10 + 8)/4 = 4.5 => (4.5 - 3.4) x 0.08
        assertEquals((18.0 / 4 - TacticalEdge.NEUTRAL_BACKLINE_PASSING) * TacticalEdge.POSSESSION_PASSING_PER_POINT - keeperPenalty,
                TacticalEdge.of(great, opponent).tacticSkill(), EPS);
        // แนวหลังจ่ายเก่งมาก (Passing 9 ทั้ง CB และ FB) ชนเพดาน
        TeamSetup allPassers = teamOf("Z", new Possession(), f, Stance.NORMAL, lineup("Z", f, backline(9, 9)), defaultKeeper("Z"));
        assertEquals(TacticalEdge.POSSESSION_PASSING_MAX - keeperPenalty, TacticalEdge.of(allPassers, opponent).tacticSkill(), EPS);
        // กองกลางจ่ายเก่งไม่ช่วยโบนัสนี้ (ดูเฉพาะ GK/CB/FB)
        TeamSetup midfieldPassers = teamOf("M", new Possession(), f, Stance.NORMAL,
                lineup("M", f, Map.of(Position.CENTER_BACK, stats(4, 2, 3, 3), Position.FULLBACK, stats(4, 2, 3, 3),
                        Position.MIDFIELD, stats(4, 9, 3, 2))), defaultKeeper("M"));
        assertEquals(TacticalEdge.of(plain, opponent).tacticSkill(), TacticalEdge.of(midfieldPassers, opponent).tacticSkill(), EPS);
        // เข้าส่วนแบ่งเหตุการณ์ของทีม (total รวมค่านี้)
        assertTrue(TacticalEdge.of(great, opponent).total() > TacticalEdge.of(plain, opponent).total());
    }

    @Test
    void possessionKeeperPassingHasItsOwnMultiplierAndIgnoresOtherTactics() {
        Formation f = new Formation442();
        TeamSetup opponent = team("A", new Possession(), Stance.NORMAL);
        // CB และ FB Passing 3.4 ไม่ได้ (ใช้ int) จึงใช้ Passing 4 ทั้งหมดแล้วหักส่วนของ CB/FB ออก
        double backlineBonus = (4 - TacticalEdge.NEUTRAL_BACKLINE_PASSING) * TacticalEdge.POSSESSION_PASSING_PER_POINT;
        TeamSetup poorKeeper = teamOf("N", new Possession(), f, Stance.NORMAL, lineup("N", f, backline(4, 4)), keeperWithPassing("N", 3));
        TeamSetup goodKeeper = teamOf("O", new Possession(), f, Stance.NORMAL, lineup("O", f, backline(4, 4)), keeperWithPassing("O", 4));
        TeamSetup passingKeeper = teamOf("G", new Possession(), f, Stance.NORMAL, lineup("G", f, backline(4, 4)), keeperWithPassing("G", 9));
        TeamSetup awfulKeeper = teamOf("W", new Possession(), f, Stance.NORMAL, lineup("W", f, backline(4, 4)), new GoalKeeper("WGK", 2, 1, 2, 5, 2, 3, 9));

        // GK Passing 3: (3.5 - 3) x 0.01 โทษ
        assertEquals(backlineBonus - (TacticalEdge.NEUTRAL_KEEPER_PASSING - 3) * TacticalEdge.POSSESSION_KEEPER_PASSING_PENALTY_PER_POINT,
                TacticalEdge.of(poorKeeper, opponent).tacticSkill(), EPS);
        // GK Passing 1: (3.5 - 1) x 0.01 = 0.025 ชนเพดานโทษ 0.02
        assertEquals(backlineBonus - TacticalEdge.POSSESSION_KEEPER_PASSING_PENALTY_MAX,
                TacticalEdge.of(awfulKeeper, opponent).tacticSkill(), EPS);
        // GK Passing 4: (4 - 3.5) x 0.03 โบนัส
        assertEquals(backlineBonus + (4 - TacticalEdge.NEUTRAL_KEEPER_PASSING) * TacticalEdge.POSSESSION_KEEPER_PASSING_PER_POINT,
                TacticalEdge.of(goodKeeper, opponent).tacticSkill(), EPS);
        // GK Passing 9 ชนเพดานของ GK
        assertEquals(backlineBonus + TacticalEdge.POSSESSION_KEEPER_PASSING_MAX,
                TacticalEdge.of(passingKeeper, opponent).tacticSkill(), EPS);
        // โทษเบากว่าโบนัส
        assertTrue(TacticalEdge.POSSESSION_KEEPER_PASSING_PENALTY_MAX < TacticalEdge.POSSESSION_KEEPER_PASSING_MAX);
        assertTrue(TacticalEdge.POSSESSION_PASSING_PENALTY_MAX < TacticalEdge.POSSESSION_PASSING_MAX);
        // Counter ไม่ได้โบนัสนี้ Wide ดูเฉพาะ Passing ของแบ็ก (ไม่นับ MF/GK): แบ็ก Passing 4 = (4 - 4.25) x 0.025
        TeamSetup counterPasser = teamOf("H", new CounterAttack(), f, Stance.NORMAL,
                lineup("H", f, Map.of(Position.MIDFIELD, stats(2, 9, 3, 2))), keeperWithPassing("H", 9));
        TeamSetup widePasser = teamOf("W", new WidePlay(), f, Stance.NORMAL,
                lineup("W", f, Map.of(Position.MIDFIELD, stats(4, 9, 3, 2))), keeperWithPassing("W", 9));
        assertEquals(0.0, TacticalEdge.of(counterPasser, opponent).tacticSkill(), EPS);
        assertEquals((4 - TacticalEdge.NEUTRAL_FB_PASSING) * TacticalEdge.WIDE_FB_PASSING_PER_POINT,
                TacticalEdge.of(widePasser, opponent).tacticSkill(), EPS);
    }

    private static TeamSetup counterWithPace(String prefix, Tactic tactic, int mfPace, int stPace) {
        Formation f = new Formation442();
        return teamOf(prefix, tactic, f, Stance.NORMAL, lineup(prefix, f, Map.of(
                Position.MIDFIELD, stats(mfPace, 3, 3, 2),
                Position.STRIKER, stats(stPace, 3, 3, 2))), defaultKeeper(prefix));
    }

    @Test
    void counterGivesMoreAttacksWhenMidfieldAndStrikersAreFast() {
        TeamSetup opponent = team("A", new Possession(), Stance.NORMAL);
        double base = TacticalEdge.of(counterWithPace("B", new CounterAttack(), 4, 4), opponent).tacticSkill();
        assertEquals(0.0, base, EPS); // ไม่เกินค่ากลาง ไม่มีโทษ

        // MF Pace 5: (5 - 4.5) x 0.04
        assertEquals((5 - TacticalEdge.NEUTRAL_MF_PACE) * TacticalEdge.COUNTER_MF_PACE_PER_POINT,
                TacticalEdge.of(counterWithPace("C", new CounterAttack(), 5, 4), opponent).tacticSkill(), EPS);
        // MF Pace 9 ชนเพดาน
        assertEquals(TacticalEdge.COUNTER_MF_PACE_MAX,
                TacticalEdge.of(counterWithPace("D", new CounterAttack(), 9, 4), opponent).tacticSkill(), EPS);
        // ST Pace 7: (7 - 6.5) x 0.03
        assertEquals((7 - MatchEngine.NEUTRAL_ST_PACE) * TacticalEdge.COUNTER_ST_PACE_PER_POINT,
                TacticalEdge.of(counterWithPace("E", new CounterAttack(), 4, 7), opponent).tacticSkill(), EPS);
        // ST Pace 10 ชนเพดาน
        assertEquals(TacticalEdge.COUNTER_ST_PACE_MAX,
                TacticalEdge.of(counterWithPace("F", new CounterAttack(), 4, 10), opponent).tacticSkill(), EPS);
        // สองโบนัสซ้อนกัน
        assertEquals(TacticalEdge.COUNTER_MF_PACE_MAX + TacticalEdge.COUNTER_ST_PACE_MAX,
                TacticalEdge.of(counterWithPace("G", new CounterAttack(), 9, 10), opponent).tacticSkill(), EPS);
    }

    @Test
    void fastMidfieldDoesNotHelpTacticsOtherThanCounter() {
        TeamSetup opponent = team("A", new Possession(), Stance.NORMAL);
        for (Tactic t : new Tactic[]{new Possession(), new WidePlay()}) {
            assertEquals(TacticalEdge.of(counterWithPace("S", t, 4, 4), opponent).tacticSkill(),
                    TacticalEdge.of(counterWithPace("T", t, 9, 10), opponent).tacticSkill(), EPS);
        }
    }

    @Test
    void possessionLinkupDoesNotChangeShotConversion() {
        Player shooter = outfield("S", Position.MIDFIELD, NORMAL);
        Formation f = new Formation433();
        TeamSetup defender = team("A", new Possession(), Stance.NORMAL);
        // โบนัส ST-FW มีผลแค่โอกาสได้บุก (TacticalEdge) ไม่ยุ่งกับโอกาสยิงเข้า
        assertEquals(MatchEngine.shotConversionChance(linkup("B", new Possession(), f, 3, 5), defender, shooter),
                MatchEngine.shotConversionChance(linkup("C", new Possession(), f, 3, 9), defender, shooter), EPS);
    }

    @Test
    void possessionLinkupAlsoGivesMoreAttacksOnlyWhenStrikerPassesAndFrontwingsShootWell() {
        Formation f = new Formation433();
        TeamSetup opponent = team("A", new Possession(), Stance.NORMAL);
        // ทีมอ้างอิง: FW Shoot 5 (ค่ากลาง) จึงไม่ได้โบนัสนี้ ใช้เทียบค่า Passing ทั้งทีมเท่ากัน
        double base = TacticalEdge.of(linkup("B", new Possession(), f, 3, 5), opponent).tacticSkill();
        double sharp = TacticalEdge.of(linkup("C", new Possession(), f, 3, 6), opponent).tacticSkill();
        double veryShar = TacticalEdge.of(linkup("D", new Possession(), f, 3, 9), opponent).tacticSkill();
        double lowPass = TacticalEdge.of(linkup("E", new Possession(), f, 2, 9), opponent).tacticSkill();
        double passingGap = lowPass - base; // ST Passing 2 ต่ำกว่า 3: ต่างจาก base แค่ Passing เฉลี่ยทั้งทีม (ไม่มีโบนัสคู่ ST-FW)

        // FW Shoot 6: (6 - 5.0) x 0.03 เพิ่มจากฐาน (Passing ทั้งทีมของสองทีมนี้เท่ากันเพราะต่างกันที่ Shoot เท่านั้น)
        assertEquals(TacticalEdge.POSSESSION_LINKUP_SHARE_PER_POINT, sharp - base, EPS);
        // FW Shoot 9: (9 - 5.0) x 0.03 = 0.12 => ชนเพดาน 0.06
        assertEquals(TacticalEdge.POSSESSION_LINKUP_SHARE_MAX, veryShar - base, EPS);
        // ST Passing 2 ไม่ผ่านเงื่อนไขแรก ไม่ได้โบนัสคู่ แม้ FW ยิงคม
        assertTrue(lowPass < veryShar, "pair bonus requires ST passing >= 3");
        assertEquals(0.0, passingGap, EPS);
    }

    @Test
    void possessionLinkupIgnoredWhenNoFrontwingOnPitch() {
        Player shooter = outfield("S", Position.MIDFIELD, NORMAL);
        Formation f = new Formation442(); // ไม่มี FW
        TeamSetup defender = team("A", new Possession(), Stance.NORMAL);
        TeamSetup passer = teamOf("P", new Possession(), f, Stance.NORMAL,
                lineup("P", f, Map.of(Position.STRIKER, stats(4, 3, 3, 2), Position.FRONTWING, stats(4, 3, 2, 4))), defaultKeeper("P"));
        TeamSetup plain = teamOf("N", new Possession(), f, Stance.NORMAL,
                lineup("N", f, Map.of(Position.STRIKER, stats(4, 2, 3, 2))), defaultKeeper("N"));
        assertEquals(MatchEngine.shotConversionChance(plain, defender, shooter),
                MatchEngine.shotConversionChance(passer, defender, shooter), EPS);
    }

    /** ST Passing/FW Shoot ตามกำหนด; defense เท่ากันหมดเพื่อไม่ให้โบนัส Defense ของกองหน้าปนเข้ามา */
    private static TeamSetup linkup(String prefix, Tactic tactic, Formation f, int stPassing, int fwShoot) {
        // stats(pace, passing, heading, defense): shoot = 20 - ที่เหลือ
        int[] st = stats(4, stPassing, 3, 2);
        int heading = 20 - 4 - 3 - 2 - fwShoot; // ให้ shoot = fwShoot
        int[] fw = stats(4, 3, heading, 2);
        return teamOf(prefix, tactic, f, Stance.NORMAL,
                lineup(prefix, f, Map.of(Position.STRIKER, st, Position.FRONTWING, fw)), defaultKeeper(prefix));
    }

    @Test
    void possessionPassingDoesNotChangeGoalConversion() {
        Player shooter = outfield("S", Position.STRIKER, NORMAL);
        Formation f = new Formation442();
        TeamSetup defender = team("A", new Possession(), Stance.NORMAL);
        TeamSetup plain = teamOf("P", new Possession(), f, Stance.NORMAL, lineup("P", f, Map.of()), defaultKeeper("P"));
        TeamSetup great = teamOf("H", new Possession(), f, Stance.NORMAL,
                lineup("H", f, Map.of(Position.MIDFIELD, stats(2, 9, 3, 2))), defaultKeeper("H"));
        assertEquals(MatchEngine.shotConversionChance(plain, defender, shooter),
                MatchEngine.shotConversionChance(great, defender, shooter), EPS);
    }

    @Test
    void widePlayGivesHeadingStrikersASmallBonusOnly() {
        Player aerial = outfield("ST", Position.STRIKER, new int[]{3, 3, 6, 4, 4, 4});        // Heading 6
        Player aerialFrontwing = outfield("FW", Position.FRONTWING, new int[]{3, 3, 6, 4, 4, 4});
        Player weakAir = outfield("WK", Position.STRIKER, new int[]{3, 3, 2, 4, 4, 8});       // Heading 2
        Player weakAirFrontwing = outfield("WF", Position.FRONTWING, new int[]{3, 3, 2, 4, 4, 8});
        TeamSetup wide = team("W", new WidePlay(), Stance.NORMAL);
        TeamSetup counter = team("C", new CounterAttack(), Stance.NORMAL);
        TeamSetup defender = neutralHeadingDefender("A", new WidePlay(), Stance.NORMAL);

        double wideBonus = MatchEngine.shotConversionChance(wide, defender, aerial)
                - MatchEngine.shotConversionChance(wide, defender, aerialFrontwing);
        double weakDiff = MatchEngine.shotConversionChance(wide, defender, weakAir)
                - MatchEngine.shotConversionChance(wide, defender, weakAirFrontwing);

        // (6 - 3.5) * 0.02 = 0.05 => เท่าเพดาน 0.05; FW ไม่ได้ ST ที่โหม่งต่ำไม่โดนหัก
        assertEquals(MatchEngine.WIDE_HEADING_MAX, wideBonus, EPS);
        // Heading 5 อยู่ในเพดาน: (5 - 3.5) * 0.02 = 0.03
        Player mid = outfield("MS", Position.STRIKER, new int[]{3, 3, 5, 4, 5, 4});
        Player midFrontwing = outfield("MF", Position.FRONTWING, new int[]{3, 3, 5, 4, 5, 4});
        assertEquals((5 - MatchEngine.NEUTRAL_ST_HEADING) * MatchEngine.WIDE_HEADING_PER_POINT,
                MatchEngine.shotConversionChance(wide, defender, mid)
                        - MatchEngine.shotConversionChance(wide, defender, midFrontwing), EPS);
        assertEquals(0.0, weakDiff, EPS);
        assertTrue(counter.getTactic() instanceof CounterAttack);
    }

    @Test
    void wideStrikerBonusDoesNotApplyToOtherTactics() {
        Player aerial = outfield("ST", Position.STRIKER, new int[]{3, 3, 6, 4, 4, 4});
        Player aerialFrontwing = outfield("FW", Position.FRONTWING, new int[]{3, 3, 6, 4, 4, 4});
        TeamSetup possession = team("P", new Possession(), Stance.NORMAL);
        TeamSetup defender = team("A", new Possession(), Stance.NORMAL);

        assertEquals(0.0, MatchEngine.shotConversionChance(possession, defender, aerial)
                - MatchEngine.shotConversionChance(possession, defender, aerialFrontwing), EPS);
    }

    @Test
    void widePlayInFiveThreeTwoLosesTwoPercent() {
        TeamSetup wide532 = team("H", new WidePlay(), new Formation532(), Stance.NORMAL);
        TeamSetup possession532 = team("H", new Possession(), new Formation532(), Stance.NORMAL);
        TeamSetup opponent = team("A", new Possession(), Stance.NORMAL);

        assertEquals(-0.02, TacticalEdge.of(wide532, opponent).formationFit(), EPS);
        assertEquals(-0.01, TacticalEdge.of(possession532, opponent).formationFit(), EPS); // Possession ไม่โดน -2%
    }

    @Test
    void aTiredTeamGetsFewerChances() {
        TeamSetup fresh = team("A", new CounterAttack(), Stance.NORMAL);
        TeamSetup tired = team("H", new CounterAttack(), Stance.NORMAL);
        for (Player p : tired.getStarters()) {
            if (p.getPosition() != Position.GOALKEEPER) p.setStamina(0);
        }

        // หมดแรงทั้งทีม (0.7) => (0.7 - 1.0) x 0.10 = -3 จุด
        assertEquals(-0.03, TacticalEdge.of(tired, fresh).fatigue(), EPS);
        assertEquals(0.0, TacticalEdge.of(fresh, tired).fatigue(), EPS);
        assertEquals(0.5 - 0.03, MatchEngine.homeEventShare(tired, fresh), EPS);
        assertEquals(0.5 + 0.03, MatchEngine.homeEventShare(fresh, tired), EPS);
    }

    @Test
    void aTiredShooterScoresLessOften() {
        Player fresh = outfield("F", Position.STRIKER, new int[]{3, 3, 3, 4, 7, 4});
        Player tired = outfield("T", Position.STRIKER, new int[]{3, 3, 3, 4, 7, 4});
        tired.setStamina(0);
        TeamSetup attacker = team("H", new Possession(), Stance.NORMAL);
        TeamSetup defender = team("A", new Possession(), Stance.NORMAL);

        assertTrue(MatchEngine.shotConversionChance(attacker, defender, tired)
                < MatchEngine.shotConversionChance(attacker, defender, fresh));
    }

    @Test
    void tiredPlayersTakeFewerShots() {
        int freshShots = 0;
        int tiredShots = 0;
        for (long seed = 0; seed < 1500; seed++) {
            Formation f = new Formation442();
            List<Player> outfield = lineup("H", f, Map.of());
            Position pos0 = outfield.get(0).getPosition();
            Position pos1 = outfield.get(1).getPosition();
            Player fresh = outfield("FRESH", pos0, new int[]{3, 3, 3, 4, 7, 4});
            Player tired = outfield("TIRED", pos1, new int[]{3, 3, 3, 4, 7, 4});
            tired.setStamina(0);
            outfield.set(0, fresh);
            outfield.set(1, tired);
            TeamSetup home = teamOf("H", new CounterAttack(), f, Stance.NORMAL, outfield, defaultKeeper("H"));
            TeamSetup away = team("A", new CounterAttack(), Stance.NORMAL);

            for (MatchEvent ev : new MatchEngine(seed).generateHalfEvents(1, 45, home, away)) {
                if (ev.getEventType() != MatchEvent.EventType.GOAL && ev.getEventType() != MatchEvent.EventType.SAVE) continue;
                if (ev.getPlayer() == null) continue;
                if ("FRESH".equals(ev.getPlayer().getName())) freshShots++;
                if ("TIRED".equals(ev.getPlayer().getName())) tiredShots++;
            }
        }

        assertTrue(freshShots > tiredShots,
                "a rested player should shoot more than an exhausted one: " + freshShots + " vs " + tiredShots);
    }

    @Test
    void strongDefendersMakeScoringHarder() {
        TeamSetup attacker = team("H", new CounterAttack(), Stance.NORMAL);
        Player shooter = attacker.getStarters().get(1);

        TeamSetup solid = plainTeam("S", new Formation442(), stats(4, 4, 4, 7), defaultKeeper("S"));
        TeamSetup leaky = plainTeam("L", new Formation442(), stats(4, 4, 4, 2), defaultKeeper("L"));

        assertTrue(MatchEngine.shotConversionChance(attacker, solid, shooter)
                < MatchEngine.shotConversionChance(attacker, leaky, shooter));
    }

    @Test
    void aBetterGoalkeeperMakesScoringHarder() {
        TeamSetup attacker = team("H", new CounterAttack(), Stance.NORMAL);
        Player shooter = attacker.getStarters().get(1);

        TeamSetup withStrongKeeper = plainTeam("S", new Formation442(), NORMAL, strongKeeper("S"));
        TeamSetup withWeakKeeper = plainTeam("W", new Formation442(), NORMAL, weakKeeper("W"));

        assertTrue(MatchEngine.shotConversionChance(attacker, withStrongKeeper, shooter)
                < MatchEngine.shotConversionChance(attacker, withWeakKeeper, shooter));
    }

    @Test
    void shotsAreMoreLikelyToScoreWhenTheAttackerWinsTheTacticMatchup() {
        TeamSetup counter = team("H", new CounterAttack(), Stance.NORMAL);
        TeamSetup possession = team("A", new Possession(), Stance.NORMAL);

        double counterShoots = MatchEngine.shotConversionChance(counter, possession, counter.getStarters().get(1));
        double possessionShoots = MatchEngine.shotConversionChance(possession, counter, possession.getStarters().get(1));

        // ตัวผู้ยิง/แนวรับเหมือนกัน ต่างกันแค่ผลชนะทาง (+3 จุด vs -3 จุด)
        // Counter ป้องกันด้วยแบ็ก Defense 4 ต่ำกว่าค่ากลาง 4.8 => หลังรั่ว Possession ยิงเข้าง่ายขึ้น
        assertEquals(2 * MatchEngine.TACTIC_WIN_GOAL
                        + MatchEngine.counterFullbackDefenseBonus(4),
                counterShoots - possessionShoots, EPS);
    }

    // คู่ปะทะตามตำแหน่ง

    @Test
    void strikerPaceAgainstCentreBacksIsCountedOnItsOwn() {
        Formation f = new Formation442(); // ST 2, CB 2
        TeamSetup defender = teamOf("D", new CounterAttack(), f, Stance.NORMAL, lineup("D", f, Map.of()), defaultKeeper("D"));
        TeamSetup normal = teamOf("A", new CounterAttack(), f, Stance.NORMAL, lineup("A", f, Map.of()), defaultKeeper("A"));
        TeamSetup quick = teamOf("B", new CounterAttack(), f, Stance.NORMAL,
                lineup("B", f, Map.of(Position.STRIKER, stats(5, 3, 4, 4))), defaultKeeper("B"));

        // Pace ST +1 แต้มเหนือ CB (Heading เท่าเดิม) => เพิ่ม ST_CB_SHARE_PER_POINT
        double diff = TacticalEdge.of(quick, defender).duels() - TacticalEdge.of(normal, defender).duels();

        assertEquals(TacticalEdge.ST_CB_SHARE_PER_POINT, diff, EPS);
    }

    @Test
    void strikerHeadingAgainstCentreBacksIsCountedOnItsOwn() {
        Formation f = new Formation442();
        TeamSetup defender = teamOf("D", new CounterAttack(), f, Stance.NORMAL, lineup("D", f, Map.of()), defaultKeeper("D"));
        TeamSetup normal = teamOf("A", new CounterAttack(), f, Stance.NORMAL, lineup("A", f, Map.of()), defaultKeeper("A"));
        TeamSetup weak = teamOf("B", new CounterAttack(), f, Stance.NORMAL,
                lineup("B", f, Map.of(Position.STRIKER, stats(4, 3, 3, 4))), defaultKeeper("B"));

        // Heading ST -1 แต้ม (Pace เท่าเดิม) => ลด ST_CB_SHARE_PER_POINT
        double diff = TacticalEdge.of(weak, defender).duels() - TacticalEdge.of(normal, defender).duels();

        assertEquals(-TacticalEdge.ST_CB_SHARE_PER_POINT, diff, EPS);
    }

    @Test
    void strikerCentreBackPaceShareIsCapped() {
        Formation f = new Formation442();
        TeamSetup defender = teamOf("D", new CounterAttack(), f, Stance.NORMAL, lineup("D", f, Map.of()), defaultKeeper("D"));
        TeamSetup normal = teamOf("A", new CounterAttack(), f, Stance.NORMAL, lineup("A", f, Map.of()), defaultKeeper("A"));
        TeamSetup rocket = teamOf("B", new CounterAttack(), f, Stance.NORMAL,
                lineup("B", f, Map.of(Position.STRIKER, stats(9, 2, 4, 4))), defaultKeeper("B"));

        // Pace +5 แต่ได้ไม่เกินเพดาน: ST ปกติ (ส่วนต่าง 0) อยู่ที่ -NEUTRAL x อัตรา
        double diff = TacticalEdge.of(rocket, defender).duels() - TacticalEdge.of(normal, defender).duels();

        assertEquals(TacticalEdge.ST_CB_MAX + TacticalEdge.NEUTRAL_ST_CB_PACE * TacticalEdge.ST_CB_SHARE_PER_POINT,
                diff, EPS);
    }

    @Test
    void centreBackPaceCannotMakeUpForPoorHeading() {
        Formation f = new Formation442();
        TeamSetup striker = teamOf("S", new CounterAttack(), f, Stance.NORMAL,
                lineup("S", f, Map.of(Position.STRIKER, stats(5, 2, 2, 4))), defaultKeeper("S"));
        TeamSetup fastBacks = teamOf("F", new CounterAttack(), f, Stance.NORMAL,
                lineup("F", f, Map.of(Position.CENTER_BACK, stats(6, 4, 2, 4))), defaultKeeper("F"));
        TeamSetup headerBacks = teamOf("H", new CounterAttack(), f, Stance.NORMAL,
                lineup("H", f, Map.of(Position.CENTER_BACK, stats(2, 4, 6, 4))), defaultKeeper("H"));

        // Pace + Heading ของ CB เท่ากัน (8) แต่คิดแยกกันแล้วผลไม่เท่ากัน
        double vsFast = TacticalEdge.of(striker, fastBacks).duels();
        double vsHeader = TacticalEdge.of(striker, headerBacks).duels();

        assertTrue(Math.abs(vsFast - vsHeader) > 0.01);
    }

    @Test
    void forwardPaceAgainstFullbacksChangesTheEdge() {
        Formation attackF = new Formation433(); // FW 2
        Formation defendF = new Formation442(); // FB 2
        TeamSetup defender = teamOf("D", new CounterAttack(), defendF, Stance.NORMAL, lineup("D", defendF, Map.of()), defaultKeeper("D"));
        TeamSetup normal = teamOf("A", new CounterAttack(), attackF, Stance.NORMAL, lineup("A", attackF, Map.of()), defaultKeeper("A"));
        TeamSetup quick = teamOf("B", new CounterAttack(), attackF, Stance.NORMAL,
                lineup("B", attackF, Map.of(Position.FRONTWING, stats(5, 3, 4, 4))), defaultKeeper("B")); // Pace 5 Shoot 4

        // ค่าบุกของ FW = 0.6 Pace + 0.4 Passing : Pace +1 (+0.6) และ Passing -1 (-0.4) => เพิ่ม 0.2 แต้ม x น้ำหนักคู่ FW-FB
        double diff = TacticalEdge.of(quick, defender).duels() - TacticalEdge.of(normal, defender).duels();

        assertEquals(TacticalEdge.FW_FB_WEIGHT * (TacticalEdge.WING_PACE_WEIGHT - TacticalEdge.WING_PASSING_WEIGHT)
                * TacticalEdge.DUEL_SHARE_PER_POINT, diff, EPS);
    }

    @Test
    void wingerPassingAgainstMidfieldDefenseChangesTheEdge() {
        Formation attackF = new Formation343(); // MW 2
        Formation defendF = new Formation442(); // MF 2
        TeamSetup defender = teamOf("D", new CounterAttack(), defendF, Stance.NORMAL, lineup("D", defendF, Map.of()), defaultKeeper("D"));
        TeamSetup normal = teamOf("A", new CounterAttack(), attackF, Stance.NORMAL, lineup("A", attackF, Map.of()), defaultKeeper("A"));
        TeamSetup creative = teamOf("B", new CounterAttack(), attackF, Stance.NORMAL,
                lineup("B", attackF, Map.of(Position.MIDWING, stats(4, 6, 4, 4))), defaultKeeper("B"));

        // MW Passing 6 เทียบ MF Defense 4 (และค่าผสมคู่ MW-FB เพิ่มด้วย) => duel รวมต้องดีขึ้น
        // (ไม่เทียบค่าตรง ๆ เพราะผลรวมของทีมค่าพลัง 4 ล้วนชนเพดานรวม)
        double diff = TacticalEdge.of(creative, defender).duels() - TacticalEdge.of(normal, defender).duels();

        assertTrue(diff > 0);
        // เพดานของผลที่เพิ่มได้: MW-MF (Passing +2) + MW-FB (ค่าผสม +1) + กลางสู้กลาง (Passing เฉลี่ย +1 ถึง +2)
        double most = TacticalEdge.MW_MF_WEIGHT * 2.0 * TacticalEdge.DUEL_SHARE_PER_POINT
                + TacticalEdge.MW_FB_WEIGHT * 1.0 * TacticalEdge.DUEL_SHARE_PER_POINT
                + TacticalEdge.MIDFIELD_PASSING_WEIGHT * 2.0 * TacticalEdge.DUEL_SHARE_PER_POINT;
        assertTrue(diff <= most + EPS);
    }

    @Test
    void aDuelIsSkippedWhenTheDefendingGroupIsMissing() {
        Formation attackF = new Formation433(); // FW 2
        Formation defendF = new Formation343(); // FB 0 => ไม่มีคู่ FW-FB
        TeamSetup defender = teamOf("D", new CounterAttack(), defendF, Stance.NORMAL, lineup("D", defendF, Map.of()), defaultKeeper("D"));
        TeamSetup normal = teamOf("A", new CounterAttack(), attackF, Stance.NORMAL, lineup("A", attackF, Map.of()), defaultKeeper("A"));
        TeamSetup quick = teamOf("B", new CounterAttack(), attackF, Stance.NORMAL,
                lineup("B", attackF, Map.of(Position.FRONTWING, stats(8, 3, 3, 3))), defaultKeeper("B"));

        assertEquals(TacticalEdge.of(normal, defender).duels(), TacticalEdge.of(quick, defender).duels(), EPS);
    }

    @Test
    void totalDuelEdgeIsCapped() {
        Formation f = new Formation442(); // ST 2, CB 2, MW 2, MF 2
        TeamSetup defender = teamOf("D", new CounterAttack(), f, Stance.NORMAL,
                lineup("D", f, Map.of(Position.CENTER_BACK, stats(2, 3, 2, 8))), defaultKeeper("D"));
        TeamSetup attacker = teamOf("A", new CounterAttack(), f, Stance.NORMAL,
                lineup("A", f, Map.of(Position.STRIKER, stats(8, 3, 5, 1), Position.MIDWING, stats(4, 8, 2, 2),
                        Position.CENTER_BACK, stats(2, 3, 2, 8))), // CB แกร่งของเราด้วย: ได้โบนัส Defense เต็มเพดาน (นับแยกจากเพดานคู่ปะทะ)
                defaultKeeper("A"));

        double duels = TacticalEdge.of(attacker, defender).duels();

        assertEquals(TacticalEdge.DUELS_TOTAL_MAX + TacticalEdge.CB_DEFENSE_MAX, duels, EPS);
    }

    // GK ที่ Pace + Defense สูงออกมาตัดบอลได้

    private static Player keeperWithSweep(String prefix, int pace, int defense) {
        // เหลือแต้มเท่าไรใส่ Saving (ไม่เกิน 10) ที่เหลือใส่ Stamina ให้ผลรวมครบ 24
        int rest = 24 - pace - defense - 3 - 2 - 1;
        int saving = Math.min(10, rest - 1);
        return new GoalKeeper(prefix + "GK", pace, 3, 2, rest - saving, 1, defense, saving);
    }

    @Test
    void aSweepingKeeperGivesAnEdgeAgainstCounterAttack() {
        TeamSetup opponent = team("A", new CounterAttack(), Stance.NORMAL);
        TeamSetup sweeper = teamWithKeeper("S", new CounterAttack(), keeperWithSweep("S", 3, 3)); // (3+3)/2 = 3.0

        assertEquals(TacticalEdge.KEEPER_SWEEP_PER_POINT * (3.0 - TacticalEdge.NEUTRAL_KEEPER_SWEEP),
                TacticalEdge.of(sweeper, opponent).keeperSweeping(), EPS);
        // GK ระดับ 3.5 = (3 + 4)/2 => 1.0 x 0.06 ยังไม่ถึงเพดาน 0.07
        TeamSetup mid = teamWithKeeper("M", new CounterAttack(), keeperWithSweep("M", 3, 4));
        assertEquals(TacticalEdge.KEEPER_SWEEP_PER_POINT * (3.5 - TacticalEdge.NEUTRAL_KEEPER_SWEEP),
                TacticalEdge.of(mid, opponent).keeperSweeping(), EPS);
        // Noyer ใหม่ (3 + 5)/2 = 4.0 => 1.5 x 0.06 = 0.09 ชนเพดาน 0.07
        TeamSetup noyer = teamWithKeeper("N", new CounterAttack(), keeperWithSweep("N", 3, 5));
        assertEquals(TacticalEdge.KEEPER_SWEEP_MAX, TacticalEdge.of(noyer, opponent).keeperSweeping(), EPS);
    }

    @Test
    void aSlowKeeperWhoDoesNotReadTheGameLosesShare() {
        TeamSetup opponent = team("A", new CounterAttack(), Stance.NORMAL);
        TeamSetup poor = teamWithKeeper("P", new CounterAttack(), keeperWithSweep("P", 1, 2)); // 1.5

        // (2.5 - 1.5) x 0.12 = 0.12 => ชนเพดานโทษ 0.06
        assertEquals(-TacticalEdge.KEEPER_SWEEP_PENALTY_MAX, TacticalEdge.of(poor, opponent).keeperSweeping(), EPS);
        assertTrue(TacticalEdge.KEEPER_SWEEP_PENALTY_MAX < TacticalEdge.KEEPER_SWEEP_MAX);
    }

    @Test
    void keeperSweepingOnlyMattersAgainstCounterAttack() {
        Tactic[] others = {new Possession(), new WidePlay()};
        for (Tactic t : others) {
            TeamSetup opponent = team("A", t, Stance.NORMAL);
            TeamSetup sweeper = teamWithKeeper("S", new CounterAttack(), keeperWithSweep("S", 3, 4));
            TeamSetup poor = teamWithKeeper("P", new CounterAttack(), keeperWithSweep("P", 1, 2));
            assertEquals(0.0, TacticalEdge.of(sweeper, opponent).keeperSweeping(), EPS);
            assertEquals(0.0, TacticalEdge.of(poor, opponent).keeperSweeping(), EPS);
        }
    }

    @Test
    void anAverageKeeperIsNeutralForSweeping() {
        TeamSetup opponent = team("A", new CounterAttack(), Stance.NORMAL);
        assertEquals(0.0, TacticalEdge.of(team("D", new CounterAttack(), Stance.NORMAL), opponent).keeperSweeping(), EPS); // pace 2 def 3
    }

    @Test
    void keeperSweepingIsCapped() {
        TeamSetup opponent = team("A", new CounterAttack(), Stance.NORMAL);
        TeamSetup extreme = teamWithKeeper("E", new CounterAttack(), keeperWithSweep("E", 6, 6));
        assertEquals(TacticalEdge.KEEPER_SWEEP_MAX, TacticalEdge.of(extreme, opponent).keeperSweeping(), EPS);
    }

    private static TeamSetup teamWithKeeper(String prefix, Tactic tactic, Player keeper) {
        Formation f = new Formation442();
        return teamOf(prefix, tactic, f, Stance.NORMAL, lineup(prefix, f, Map.of()), keeper);
    }

    // Stance

    @Test
    void allOutAttackGetsMoreChancesAndParkTheBusGetsFewer() {
        TeamSetup normal = team("A", new CounterAttack(), Stance.NORMAL);

        TeamSetup attacking = team("H", new CounterAttack(), Stance.ALL_OUT_ATTACK);
        TeamSetup defending = team("H", new CounterAttack(), Stance.PARK_THE_BUS);

        assertTrue(MatchEngine.homeEventShare(attacking, normal) > 0.5);
        assertTrue(MatchEngine.homeEventShare(defending, normal) < 0.5);
    }

    @Test
    void allOutAttackConcedesEasierAndParkTheBusConcedesHarder() {
        TeamSetup shooter = team("A", new CounterAttack(), Stance.NORMAL);
        Player taker = shooter.getStarters().get(1);

        TeamSetup exposed = team("H", new CounterAttack(), Stance.ALL_OUT_ATTACK);
        TeamSetup normal = team("N", new CounterAttack(), Stance.NORMAL);
        TeamSetup parked = team("P", new CounterAttack(), Stance.PARK_THE_BUS);

        double base = MatchEngine.shotConversionChance(shooter, normal, taker);
        assertEquals(base + MatchEngine.STANCE_GOAL, MatchEngine.shotConversionChance(shooter, exposed, taker), EPS);
        assertEquals(base - MatchEngine.STANCE_GOAL, MatchEngine.shotConversionChance(shooter, parked, taker), EPS);
    }

    // ใบแดง / จำนวนคน

    @Test
    void playingWithTenMenLowersTheShare() {
        TeamSetup full = team("A", new CounterAttack(), Stance.NORMAL);
        TeamSetup home = team("H", new CounterAttack(), Stance.NORMAL);
        TeamSetup tenMen = home.withoutPlayer(home.getStarters().get(1));

        assertTrue(MatchEngine.homeEventShare(tenMen, full) < 0.5);
        assertTrue(MatchEngine.homeEventShare(full, tenMen) > 0.5);
    }

    @Test
    void shareNeverLeavesTheAllowedRange() {
        TeamSetup strong = team("H", new CounterAttack(), new Formation532(), Stance.ALL_OUT_ATTACK,
                FAST, SLOW, slotPositions(new Formation532()));
        TeamSetup weak = team("A", new Possession(), new Formation343(), Stance.PARK_THE_BUS);
        for (int i = 1; i <= 4; i++) weak = weak.withoutPlayer(weak.getStarters().get(1));

        assertTrue(MatchEngine.homeEventShare(strong, weak) <= MatchEngine.MAX_SHARE + EPS);
        assertTrue(MatchEngine.homeEventShare(weak, strong) >= MatchEngine.MIN_SHARE - EPS);
    }

    // ลงผิดตำแหน่ง: ค่าพลังของคนนั้นลดตามระดับความผิด

    private static int countWithFactor(TeamSetup t, double factor) {
        return (int) t.getStarters().stream().filter(p -> Math.abs(t.performanceFactor(p) - factor) < EPS).count();
    }

    @Test
    void exactSlotLineupKeepsFullStats() {
        for (Formation f : List.of(new Formation442(), new Formation433(), new Formation343(), new Formation532())) {
            TeamSetup t = team("H", new CounterAttack(), f, Stance.NORMAL);
            assertEquals(11, countWithFactor(t, 1.0), f.getName());
        }
    }

    @Test
    void aPlayerWithoutAnAlternativePositionIsRedEvenOnTheSameLine() {
        // 4-4-2 ต้องการ MF 2 + MW 2 : ใส่ MF 4 แทน (แถวกลางเหมือนกัน) => 2 คนยืนผิดช่องแต่แถวเดียวกัน
        Formation f = new Formation442();
        List<Position> positions = new ArrayList<>(slotPositions(f));
        positions.replaceAll(p -> p == Position.MIDWING ? Position.MIDFIELD : p);
        TeamSetup t = team("H", new CounterAttack(), f, Stance.NORMAL, NORMAL, NORMAL, positions);

        // ผู้เล่นที่ไม่มีตำแหน่งสำรองกำหนดไว้ ยืนผิดช่องถือว่าแดง (75%) แม้อยู่แถวเดียวกัน
        assertEquals(2, countWithFactor(t, PositionFit.POOR.factor()));
    }

    @Test
    void playingOnAnotherLineKeepsSeventyFivePercent() {
        // 4-4-2 ต้องการ CB 2 : ใส่ ST แทน 2 คน => ข้ามแถว
        Formation f = new Formation442();
        List<Position> positions = new ArrayList<>(slotPositions(f));
        int replaced = 0;
        for (int i = 0; i < positions.size() && replaced < 2; i++) {
            if (positions.get(i) == Position.CENTER_BACK) {
                positions.set(i, Position.STRIKER);
                replaced++;
            }
        }
        TeamSetup t = team("H", new CounterAttack(), f, Stance.NORMAL, NORMAL, NORMAL, positions);

        assertEquals(2, countWithFactor(t, PositionFit.POOR.factor()));
    }

    @Test
    void anOutOfPositionTeamIsWeakerThanAnInPositionTeam() {
        Formation f = new Formation442();
        TeamSetup inPosition = team("H", new CounterAttack(), f, Stance.NORMAL);
        List<Position> allStrikers = Collections.nCopies(10, Position.STRIKER);
        TeamSetup outOfPosition = team("H", new CounterAttack(), f, Stance.NORMAL, NORMAL, NORMAL, allStrikers);
        TeamSetup opponent = team("A", new CounterAttack(), f, Stance.NORMAL);

        assertEquals(3, countWithFactor(outOfPosition, 1.0)); // GK + ช่อง ST 2 ช่องที่ยืนถูก
        assertTrue(TacticalEdge.of(outOfPosition, opponent).total() < TacticalEdge.of(inPosition, opponent).total());
    }

    @Test
    void aRedCardDoesNotCountAsPlayingOutOfPosition() {
        TeamSetup t = team("H", new CounterAttack(), Stance.NORMAL);
        TeamSetup tenMen = t.withoutPlayer(t.getStarters().get(1));

        assertEquals(10, countWithFactor(tenMen, 1.0));
    }

    // ผลจริงในหลายแมตช์

    @Test
    void theFavouredTacticScoresMoreOverManyMatches() {
        TeamSetup counter = team("H", new CounterAttack(), Stance.NORMAL);
        TeamSetup possession = team("A", new Possession(), Stance.NORMAL);

        int counterGoals = 0;
        int possessionGoals = 0;
        for (long seed = 0; seed < 3000; seed++) {
            MatchEngine engine = new MatchEngine(seed);
            for (MatchEvent ev : engine.generateHalfEvents(1, 45, counter, possession)) {
                if (ev.getEventType() != MatchEvent.EventType.GOAL) continue;
                if ("Home".equalsIgnoreCase(ev.getTeamName())) counterGoals++;
                else possessionGoals++;
            }
        }

        assertTrue(counterGoals > possessionGoals,
                "Counter Attack should out-score Possession: " + counterGoals + " vs " + possessionGoals);
        // ไม่ใช่ว่าชนะขาดทุกครั้ง: ฝั่งแพ้ทางต้องยังทำประตูได้
        assertTrue(possessionGoals > 0);
    }

    @Test
    void playersWithHigherShootTakeMoreShots() {
        Formation f = new Formation442();
        List<Player> outfield = lineup("H", f, Map.of());
        Position hiPos = outfield.get(0).getPosition();
        Position loPos = outfield.get(1).getPosition();
        outfield.set(0, outfield("HI", hiPos, new int[]{3, 3, 3, 4, 7, 4}));
        outfield.set(1, outfield("LO", loPos, new int[]{5, 5, 4, 4, 1, 5}));
        TeamSetup home = teamOf("H", new CounterAttack(), f, Stance.NORMAL, outfield, defaultKeeper("H"));
        TeamSetup away = team("A", new CounterAttack(), Stance.NORMAL);

        int highShootShots = 0;
        int lowShootShots = 0;
        for (long seed = 0; seed < 2000; seed++) {
            MatchEngine engine = new MatchEngine(seed);
            for (MatchEvent ev : engine.generateHalfEvents(1, 45, home, away)) {
                if (ev.getEventType() != MatchEvent.EventType.GOAL && ev.getEventType() != MatchEvent.EventType.SAVE) continue;
                if (ev.getPlayer() == null) continue;
                if ("HI".equals(ev.getPlayer().getName())) highShootShots++;
                if ("LO".equals(ev.getPlayer().getName())) lowShootShots++;
            }
        }

        assertTrue(highShootShots > lowShootShots,
                "Shoot 7 should shoot more than Shoot 1: " + highShootShots + " vs " + lowShootShots);
    }

    @Test
    void goalkeepersCanShootButVeryRarely() {
        TeamSetup home = team("H", new CounterAttack(), Stance.NORMAL);
        TeamSetup away = team("A", new CounterAttack(), Stance.NORMAL);

        int goalkeeperShots = 0;
        int allShots = 0;
        for (long seed = 0; seed < 3000; seed++) {
            MatchEngine engine = new MatchEngine(seed);
            for (MatchEvent ev : engine.generateHalfEvents(1, 45, home, away)) {
                if (ev.getEventType() != MatchEvent.EventType.GOAL && ev.getEventType() != MatchEvent.EventType.SAVE) continue;
                if (ev.getPlayer() == null) continue;
                allShots++;
                if (ev.getPlayer().getPosition() == Position.GOALKEEPER) goalkeeperShots++;
            }
        }

        assertTrue(goalkeeperShots > 0, "goalkeepers should sometimes take a shot");
        assertTrue(goalkeeperShots < allShots / 10, "goalkeepers took too many shots: " + goalkeeperShots + " of " + allShots);
    }
}