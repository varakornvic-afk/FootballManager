package football.logic;

import football.model.*;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.ToDoubleFunction;
import java.util.function.ToIntFunction;

/**
 * ผลได้เปรียบ/เสียเปรียบทางแทคติกของ "ทีมหนึ่ง" เมื่อเจอกับอีกทีม (หน่วยเป็นสัดส่วน เช่น 0.04 = 4 จุดเปอร์เซ็นต์)
 * แยกเป็นองค์ประกอบ เพื่อให้ MatchEngine รวมเป็นโอกาสในแมตช์
 *
 * องค์ประกอบทั้งหมดคิดจากฝั่งตัวเองเทียบกับค่ากลาง จึงลบกันระหว่างสองทีมได้ผลที่สมมาตรกันเสมอ
 */
public final class TacticalEdge {

    // น้ำหนัก (ปรับจูนได้ที่นี่)
    static final double TACTIC_WIN_SHARE = 0.04;        // ชนะทางแผนได้ TACTIC_WIN_SHARE x exposure ของฟอร์เมชัน; แพ้เสียเท่ากัน
    static final double WIDE_VS_COUNTER_REDUCTION = 0.02; // Wide ชนะทาง Counter ได้น้อยลงเล็กน้อย (x exposure) ให้วงจรแพ้ชนะของสามแผนใกล้เคียงกัน
    static final double FORMATION_FIT_SHARE = 0.20;     // (fitFor - 1.0) x ค่านี้: 1.15 = +3, 1.00 = 0, 0.95 = -1, 0.90 = -2 จุด
    static final double STANCE_SHARE = 0.08;            // ALL_OUT_ATTACK +, PARK_THE_BUS -
    static final double FATIGUE_SHARE = 0.10;           // x (ตัวคูณความล้าเฉลี่ย - 1.0): หมดแรงทั้งทีม (0.7) = -3 จุด
    static final double MAN_SHARE = 0.03;               // ต่อผู้เล่นที่ขาดจาก 11 คน (ใบแดง)
    static final double POSSESSION_PASSING_PER_POINT = 0.08; // Possession: ต่อ 1 แต้ม Passing เฉลี่ยของแนวหลัง (CB + FB) ที่เกินค่ากลาง เริ่มบอลจากหลังได้ดี ได้บุกบ่อยขึ้น (ได้เฉพาะโบนัส)
    static final double POSSESSION_PASSING_MAX = 0.09;
    static final double POSSESSION_PASSING_PENALTY_PER_POINT = 0.03; // CB + FB จ่ายแย่กว่าค่ากลาง => เริ่มบอลจากหลังไม่ออก ถูกหัก (โทษเบากว่าโบนัส)
    static final double POSSESSION_PASSING_PENALTY_MAX = 0.03;
    // Possession: Passing ของ GK แยกต่างหาก (ค่าของ GK ติดกันและช่วงแคบ จึงใช้ตัวคูณของตัวเอง) ได้เฉพาะโบนัส
    static final double POSSESSION_KEEPER_PASSING_PER_POINT = 0.03;
    static final double POSSESSION_KEEPER_PASSING_MAX = 0.04;
    static final double POSSESSION_KEEPER_PASSING_PENALTY_PER_POINT = 0.01;
    static final double POSSESSION_KEEPER_PASSING_PENALTY_MAX = 0.02;
    static final double NEUTRAL_KEEPER_PASSING = 3.5;    // Passing เฉลี่ยของ GK ในพูล
    // Possession: ST จ่ายดี (Passing >= 3) คู่กับ FW ที่ยิงคม (Shoot เฉลี่ยเกินค่ากลาง) คอยต่อบอลให้ทีมบุกบ่อยขึ้นอีกชั้น (ซ้อนกับโบนัส Passing แนวหลัง)
    static final double POSSESSION_LINKUP_SHARE_PER_POINT = 0.03;
    static final double POSSESSION_LINKUP_SHARE_MAX = 0.06;
    static final double NEUTRAL_BACKLINE_PASSING = 3.4;  // Passing เฉลี่ยของ CB + FB ในพูลนักเตะ
    // Wide Play: แบ็กเปิดบอลริมเส้นดี (Passing เฉลี่ยเทียบค่ากลางของพูล ได้โบนัส/ถูกหัก) และปีกหน้าวิ่งเร็วเบียดริมเส้น ได้บุกบ่อยขึ้น
    static final double WIDE_FB_PASSING_PER_POINT = 0.025;
    static final double WIDE_FB_PASSING_MAX = 0.03;
    static final double NEUTRAL_FB_PASSING = 4.25;
    // Wide Play: ปีกกลาง (MIDWING) จ่ายบอลริมเส้นดี ได้เฉพาะโบนัส (ไม่มีโทษ) แรงกว่าแบ็กเล็กน้อย
    static final double WIDE_MW_PASSING_PER_POINT = 0.04;
    static final double WIDE_MW_PASSING_MAX = 0.04;
    static final double NEUTRAL_MW_PASSING = 5.5;       // MW ในพูล Passing 5-7 เฉลี่ย 6 คู่ MW ระดับเฉลี่ยได้โบนัสกลาง ๆ
    static final double WIDE_FW_PACE_PER_POINT = 0.02;
    static final double WIDE_FW_PACE_MAX = 0.03;
    static final double NEUTRAL_FW_PACE = 7.0;     // Passing เฉลี่ยของทีม 11 คนที่สุ่มจากพูลนักเตะ
    static final double COUNTER_MF_PACE_PER_POINT = 0.04; // Counter: MF ในสนามวิ่งเร็ว ไล่บอลและเปิดสวนได้ไว ได้บุกบ่อยขึ้น (ได้เฉพาะโบนัส)
    static final double COUNTER_MF_PACE_MAX = 0.06;
    static final double NEUTRAL_MF_PACE = 4.5;           // Pace เฉลี่ยของ MF ในพูล (ไม่นับ MW ซึ่งมีบทบาทใน Wide Play)
    static final double COUNTER_ST_PACE_PER_POINT = 0.03; // Counter: ST เร็ว ได้ส่วนแบ่งบุกเพิ่มนอกเหนือจากโอกาสยิงเข้า (ซ้อนกับโบนัสในการยิงได้)
    static final double COUNTER_ST_PACE_MAX = 0.04;
    static final double KEEPER_SWEEP_PER_POINT = 0.06;  // ต่อ 1 แต้ม (Pace + Defense) / 2 ของ GK เทียบค่ากลาง: ออกมากวาดบอลหลังแนวรับ ลดโอกาสบุกของ Counter (มีผลเฉพาะเมื่อคู่แข่งเล่น Counter)
    static final double KEEPER_SWEEP_MAX = 0.07;          // ฝั่งโบนัส
    static final double KEEPER_SWEEP_PENALTY_PER_POINT = 0.12; // ฝั่งโทษหนักขึ้น: GK ที่ไม่ออกมากวาดบอล (เช่น Check) เสียเปรียบชัดเมื่อเจอ Counter
    static final double KEEPER_SWEEP_PENALTY_MAX = 0.06;  // ฝั่งโทษเบากว่า
    static final double NEUTRAL_KEEPER_SWEEP = 2.5;     // GK ทั่วไป Pace 2 / Defense 3

    // คู่ปะทะตามตำแหน่ง (ฝ่ายบุกของเรา vs ฝ่ายรับของอีกทีม)
    static final double DUEL_SHARE_PER_POINT = 0.03;   // ต่อ 1 แต้มส่วนต่างค่าพลัง
    static final double DUEL_MAX = 0.04;                // เพดานต่อคู่
    static final double DUELS_TOTAL_MAX = 0.08;         // เพดานรวมทุกคู่
    // ส่วนต่างเฉลี่ยของพูลผู้เล่น (ไว้หักออก เพื่อให้ทีมเฉลี่ยเจอทีมเฉลี่ยได้ 0)
    // ST สู้ CB: Pace กับ Heading คิดแยกกัน (ส่วนต่างเฉลี่ย ST - CB) แต่ละอย่างมีค่ากลางและเพดานของตัวเอง
    static final double ST_CB_SHARE_PER_POINT = 0.02;
    static final double ST_CB_MAX = 0.03;
    static final double NEUTRAL_ST_CB_PACE = 1.0;       // Pace ST - Pace CB เฉลี่ยทั้งไฟล์ผู้เล่น
    static final double NEUTRAL_ST_CB_HEADING = -0.6;   // Heading ST - Heading CB เฉลี่ยทั้งไฟล์ผู้เล่น
    static final double NEUTRAL_FW_FB = 0.55;           // FW_ATTACK (0.6 Pace + 0.4 Passing) ของ FW - (Pace+Defense)/2 ของ FB เฉลี่ยทั้งไฟล์ผู้เล่น
    static final double NEUTRAL_MW_FB = 0.65;          // MW_ATTACK (สูตรเดียวกับ FW) ของ MW - (Pace+Defense)/2 ของ FB เฉลี่ยทั้งไฟล์ผู้เล่น
    static final double NEUTRAL_MW_MF = 1.83;           // MW_ATTACK ของ MW - (0.4 Pace + 0.6 Defense) ของ MF เฉลี่ยทั้งไฟล์ผู้เล่น
    static final double MF_DEFEND_PACE_WEIGHT = 0.4;    // ฝั่งรับของ MF: Defense หนักกว่า Pace นิดหน่อย
    static final double MF_DEFEND_DEFENSE_WEIGHT = 0.6;
    static final double FW_FB_WEIGHT = 0.8;             // น้ำหนักคู่ FW-FB (น้อยกว่า ST ที่ 1.0 เพราะ Shoot ของ FW ไม่อยู่ในคู่นี้)
    static final double MW_FB_WEIGHT = 0.6;             // น้ำหนักคู่ MW-FB
    static final double MW_MF_WEIGHT = 0.4;             // น้ำหนักคู่ MW-MF (รวมกับ MW-FB = 1.0 เท่ากับ FW และ ST)
    static final double MIDFIELD_PASSING_WEIGHT = 0.5;  // น้ำหนักคู่ Passing เฉลี่ยของกองกลาง (MF+MW) เทียบกับกองกลางอีกทีม
    // โบนัสแนวรับของ CB ตัวเอง (บวกเสริม ไม่เทียบกับ ST): Defense เฉลี่ยของ CB เหนือค่ากลาง
    static final double CB_DEFENSE_SHARE_PER_POINT = 0.05;
    static final double CB_DEFENSE_MAX = 0.06;
    static final double NEUTRAL_CB_DEFENSE = 6.8;

    private final double tacticMatchup;
    private final double formationFit;
    private final double duels;
    private final double stance;
    private final double manCount;
    private final double fatigue;       // ค่าลบเสมอ (หรือ 0)
    private final double tacticSkill; // ฝีมือผู้เล่นที่แผนนั้นพึ่งพา ทำให้ได้บุกบ่อยขึ้น: Possession = Passing ทั้งทีม, Wide = Passing แบ็ก + Passing ปีกกลาง + Pace ปีกหน้า (Counter = 0)
    private final double keeperSweeping; // จาก Pace + Defense ของผู้รักษาประตู (ออกมาตัดบอล)

    private TacticalEdge(double tacticMatchup, double formationFit,
                         double duels, double stance, double manCount,
                         double fatigue, double tacticSkill, double keeperSweeping) {
        this.tacticMatchup = tacticMatchup;
        this.formationFit = formationFit;
        this.duels = duels;
        this.stance = stance;
        this.manCount = manCount;
        this.fatigue = fatigue;
        this.tacticSkill = tacticSkill;
        this.keeperSweeping = keeperSweeping;
    }

    /** คำนวณผลของ team เมื่อเจอ opponent */
    public static TacticalEdge of(TeamSetup team, TeamSetup opponent) {
        Tactic tactic = team.getTactic();
        Tactic opposing = opponent.getTactic();
        Formation formation = team.getFormation();

        double matchup = 0;
        if (tactic.beats(opposing)) matchup += TACTIC_WIN_SHARE * formation.getExposure();
        if (opposing.beats(tactic)) matchup -= TACTIC_WIN_SHARE * formation.getExposure();
        if (tactic instanceof WidePlay && opposing instanceof CounterAttack) matchup -= WIDE_VS_COUNTER_REDUCTION * formation.getExposure();

        double fitFor = formation.fitFor(tactic);
        double formationFit = (fitFor - 1.0) * FORMATION_FIT_SHARE;
        double duels = duels(team, opponent);
        double stance = stanceShare(team.getStance());
        double men = (team.getStarters().size() - 11) * MAN_SHARE;
        double fatigue = (Fatigue.averageFactor(team) - 1.0) * FATIGUE_SHARE;
        double tacticSkill = tacticSkillShare(team);
        double sweeping = keeperSweepShare(team, opponent);

        return new TacticalEdge(matchup, formationFit, duels, stance, men, fatigue, tacticSkill, sweeping);
    }

    // การเข้าถึงแต่ละองค์ประกอบ (ใช้ในเทสต์และ UI)
    public double tacticMatchup() { return tacticMatchup; }
    public double formationFit() { return formationFit; }
    public double duels() { return duels; }
    public double stance() { return stance; }
    public double manCount() { return manCount; }
    public double fatigue() { return fatigue; }
    public double tacticSkill() { return tacticSkill; }
    public double keeperSweeping() { return keeperSweeping; }

    public double total() {
        return tacticMatchup + formationFit + duels
                + stance + manCount + fatigue + tacticSkill + keeperSweeping;
    }

    // คู่ปะทะตามตำแหน่ง

    /**
     * ฝ่ายบุกของ team สู้ฝ่ายรับของ opponent (ใช้ช่องที่ตัวจริงยืนอยู่)
     *   ST สู้ CB : ส่วนต่าง Pace และส่วนต่าง Heading (เฉลี่ยของ ST เทียบ CB) คิดแยกกัน แต่ละอย่างมีค่ากลางและเพดาน ST_CB_MAX ของตัวเอง
     *   โบนัสบวกเสริม: Defense เฉลี่ยของ CB ตัวเอง (CB_DEFENSE_SHARE_PER_POINT) นับแยก ไม่รวมในเพดานคู่ปะทะ DUELS_TOTAL_MAX
     *   FW สู้ FB : (0.6 Pace + 0.4 Passing) ของ FW เทียบ (Pace+Defense)/2 ของ FB แยกฝั่ง น้ำหนัก FW_FB_WEIGHT (0.8) (FW ซ้ายสู้ FB ขวาของอีกทีม และกลับกัน)
     *   MW สู้ FB : (0.6 Pace + 0.4 Passing) ของ MW เทียบ FB แบบเดียวกัน แต่น้ำหนัก MW_FB_WEIGHT (0.6)
     *   MW สู้ MF : (0.6 Pace + 0.4 Passing) ของ MW เทียบ (0.4 Pace + 0.6 Defense) ของ MF น้ำหนัก MW_MF_WEIGHT (0.4)
     *   กลางสู้กลาง: Passing เฉลี่ยของ (MF+MW) ตัวเองเทียบอีกทีม น้ำหนัก MIDFIELD_PASSING_WEIGHT (กันทีมที่ลงแต่กองกลางสายรับจ่ายไม่ดี)
     * ข้ามคู่ที่ฝั่งใดฝั่งหนึ่งไม่มีผู้เล่นในกลุ่มนั้น
     */
    private static double duels(TeamSetup team, TeamSetup opponent) {
        double total = 0;

        List<Player> strikers = byPosition(team, Position.STRIKER);
        List<Player> centreBacks = byPosition(opponent, Position.CENTER_BACK);
        if (!strikers.isEmpty() && !centreBacks.isEmpty()) {
            double paceDiff = average(team, strikers, Player::getPace) - average(opponent, centreBacks, Player::getPace);
            double headDiff = average(team, strikers, Player::getHeading) - average(opponent, centreBacks, Player::getHeading);
            total += strikerVsCentreBack(paceDiff - NEUTRAL_ST_CB_PACE) + strikerVsCentreBack(headDiff - NEUTRAL_ST_CB_HEADING);
        }

        // FW สู้ FB และ MW สู้ FB แยกตามฝั่ง (MW น้ำหนักน้อยกว่า เพราะเป็นกองกลางที่ขึ้นมาเล่นริม)
        total += sideDuel(team, opponent, Position.FRONTWING, FW_ATTACK, NEUTRAL_FW_FB, FW_FB_WEIGHT);
        total += sideDuel(team, opponent, Position.MIDWING, MW_ATTACK, NEUTRAL_MW_FB, MW_FB_WEIGHT);

        List<Player> wingers = byPosition(team, Position.MIDWING);
        List<Player> midfielders = byPosition(opponent, Position.MIDFIELD);
        if (!wingers.isEmpty() && !midfielders.isEmpty()) {
            double diff = averageOf(team, wingers, MW_ATTACK) - averageOf(opponent, midfielders, MF_DEFEND);
            total += MW_MF_WEIGHT * duelShare(diff - NEUTRAL_MW_MF);
        }

        // กลางสู้กลาง: Passing เฉลี่ยของ MF+MW (เทียบทีมกับทีม จึงไม่ต้องมีค่ากลาง)
        List<Player> ownMidfield = byPosition(team, Position.MIDFIELD);
        ownMidfield.addAll(wingers);
        List<Player> theirMidfield = byPosition(opponent, Position.MIDFIELD);
        theirMidfield.addAll(byPosition(opponent, Position.MIDWING));
        if (!ownMidfield.isEmpty() && !theirMidfield.isEmpty()) {
            double diff = average(team, ownMidfield, Player::getPassing) - average(opponent, theirMidfield, Player::getPassing);
            total += MIDFIELD_PASSING_WEIGHT * duelShare(diff);
        }

        total = clamp(total, -DUELS_TOTAL_MAX, DUELS_TOTAL_MAX);

        // โบนัสแนวรับของ CB ตัวเอง (บวกเสริม ไม่เทียบกับ ST และไม่นับรวมในเพดานคู่ปะทะ)
        List<Player> ownCentreBacks = byPosition(team, Position.CENTER_BACK);
        if (!ownCentreBacks.isEmpty()) {
            double defense = average(team, ownCentreBacks, Player::getDefense);
            total += clamp((defense - NEUTRAL_CB_DEFENSE) * CB_DEFENSE_SHARE_PER_POINT, -CB_DEFENSE_MAX, CB_DEFENSE_MAX);
        }
        return total;
    }

    /**
     * ผู้เล่นริมของ team (ซ้าย/ขวา) สู้ FB ฝั่งตรงข้ามของ opponent ด้วยค่าพลังผสม (attackStat เทียบ FB_DEFEND)
     * (ซ้ายของเราเจอขวาของเขา) แต่ละคู่คิดเพดานเอง แล้วเฉลี่ยตามจำนวนคู่ที่มี คูณน้ำหนัก
     * ข้ามคู่ที่ฝั่งใดฝั่งหนึ่งไม่มีผู้เล่น (เช่น ใบแดง หรือฟอร์เมชันไม่มี FB)
     */
    private static double sideDuel(TeamSetup team, TeamSetup opponent, Position attackerPosition,
                                   ToDoubleFunction<Player> attackStat, double neutral, double weight) {
        double sum = 0;
        int pairs = 0;
        for (Side side : new Side[]{Side.LEFT, Side.RIGHT}) {
            Player attacker = playerAt(team, attackerPosition, side);
            Player fullback = playerAt(opponent, Position.FULLBACK, side.opposite());
            if (attacker != null && fullback != null) {
                sum += duelShare(attackStat.applyAsDouble(attacker) * team.performanceFactor(attacker)
                        - FB_DEFEND.applyAsDouble(fullback) * opponent.performanceFactor(fullback) - neutral);
                pairs++;
            }
        }
        return pairs == 0 ? 0 : weight * sum / pairs;
    }

    /** ค่าพลังที่ใช้ในคู่ริม: FW = (Pace + Shoot)/2, MW = (Pace + Passing)/2, FB ที่รับ = (Pace + Defense)/2 */
    // ค่าบุกของปีก (FW และ MW ใช้สูตรเดียวกัน): Pace 60% + Passing 40% ส่วน Shoot ไปมีผลตอนเลือกคนยิงและความแม่นของผู้ยิงอยู่แล้ว
    static final double WING_PACE_WEIGHT = 0.6;
    static final double WING_PASSING_WEIGHT = 0.4;
    static final ToDoubleFunction<Player> FW_ATTACK = p -> WING_PACE_WEIGHT * p.getPace() + WING_PASSING_WEIGHT * p.getPassing();
    static final ToDoubleFunction<Player> MW_ATTACK = FW_ATTACK;
    static final ToDoubleFunction<Player> FB_DEFEND = p -> (p.getPace() + p.getDefense()) / 2.0;
    /** MF ที่รับ MW: Defense หนักกว่า Pace เล็กน้อย */
    static final ToDoubleFunction<Player> MF_DEFEND =
            p -> MF_DEFEND_PACE_WEIGHT * p.getPace() + MF_DEFEND_DEFENSE_WEIGHT * p.getDefense();

    private static double strikerVsCentreBack(double pointDiff) {
        return clamp(pointDiff * ST_CB_SHARE_PER_POINT, -ST_CB_MAX, ST_CB_MAX);
    }

    private static double duelShare(double pointDiff) {
        return clamp(pointDiff * DUEL_SHARE_PER_POINT, -DUEL_MAX, DUEL_MAX);
    }

    private static List<Player> byPosition(TeamSetup team, Position position) {
        List<Player> result = new ArrayList<>();
        for (Map.Entry<Slot, Player> e : team.getLineup().entrySet()) {
            if (e.getKey().getPosition() == position) result.add(e.getValue());
        }
        return result;
    }

    /** ผู้เล่นที่ยืนช่อง (ตำแหน่ง, ฝั่ง) นั้น หรือ null ถ้าไม่มี */
    private static Player playerAt(TeamSetup team, Position position, Side side) {
        for (Map.Entry<Slot, Player> e : team.getLineup().entrySet()) {
            if (e.getKey().getPosition() == position && e.getKey().getSide() == side) return e.getValue();
        }
        return null;
    }

    /** เหมือน average แต่ใช้ค่าพลังผสม (ToDoubleFunction) */
    private static double averageOf(TeamSetup team, List<Player> players, ToDoubleFunction<Player> stat) {
        double total = 0;
        for (Player p : players) total += stat.applyAsDouble(p) * team.performanceFactor(p);
        return total / players.size();
    }

    /** ค่าเฉลี่ยของค่าพลังที่ปรับตามช่องที่ยืนแล้ว (ยืนผิดตำแหน่งได้ค่าลดลง) */
    private static double average(TeamSetup team, List<Player> players, ToIntFunction<Player> stat) {
        double total = 0;
        for (Player p : players) total += stat.applyAsInt(p) * team.performanceFactor(p);
        return total / players.size();
    }

    // ตัวช่วยคำนวณ

    /**
     * ฝีมือผู้เล่นที่แผนนั้นพึ่งพา ทำให้ได้บุกบ่อยขึ้น (ส่วนแบ่งเหตุการณ์ ไม่ใช่โอกาสยิงเข้า)
     * Possession: Passing เฉลี่ยของแนวหลัง (GK + CB + FB) เกินค่ากลางได้โบนัส ไม่มีโทษ + ST จ่ายดีคู่ FW ยิงคม
     * Wide Play: Passing เฉลี่ยของแบ็กเทียบค่ากลาง (ได้โบนัส/ถูกหัก ไม่มีแบ็กในสนามไม่คิด) + Passing เฉลี่ยของปีกกลางเกินค่ากลาง (ได้เฉพาะโบนัส) + Pace เฉลี่ยของปีกหน้าเกินค่ากลาง (ได้เฉพาะโบนัส)
     * Counter Attack: Pace เฉลี่ยของ MF เกินค่ากลาง + Pace เฉลี่ยของ ST เกินค่ากลาง (ได้เฉพาะโบนัส)
     */
    private static double tacticSkillShare(TeamSetup team) {
        if (team.getTactic() instanceof Possession) {
            double share = 0;
            double passing = averageBacklinePassing(team);
            if (passing > NEUTRAL_BACKLINE_PASSING) {
                share += Math.min((passing - NEUTRAL_BACKLINE_PASSING) * POSSESSION_PASSING_PER_POINT, POSSESSION_PASSING_MAX);
            } else if (passing > 0) { // ไม่มี CB/FB ในสนามไม่คิด
                share -= Math.min((NEUTRAL_BACKLINE_PASSING - passing) * POSSESSION_PASSING_PENALTY_PER_POINT, POSSESSION_PASSING_PENALTY_MAX);
            }
            // GK คิดแยก และซ้อนกับโทษ/โบนัสของ CB + FB ได้ (โดนสองทางพร้อมกันได้)
            double keeperPassing = MatchEngine.averagePassing(team, Position.GOALKEEPER);
            if (keeperPassing > NEUTRAL_KEEPER_PASSING) {
                share += Math.min((keeperPassing - NEUTRAL_KEEPER_PASSING) * POSSESSION_KEEPER_PASSING_PER_POINT,
                        POSSESSION_KEEPER_PASSING_MAX);
            } else if (keeperPassing > 0) {
                share -= Math.min((NEUTRAL_KEEPER_PASSING - keeperPassing) * POSSESSION_KEEPER_PASSING_PENALTY_PER_POINT,
                        POSSESSION_KEEPER_PASSING_PENALTY_MAX);
            }
            if (MatchEngine.averagePassing(team, Position.STRIKER) >= MatchEngine.POSSESSION_LINKUP_MIN_ST_PASSING) {
                double fwShoot = MatchEngine.averageShoot(team, Position.FRONTWING);
                if (fwShoot > MatchEngine.NEUTRAL_FW_SHOOT) {
                    share += Math.min((fwShoot - MatchEngine.NEUTRAL_FW_SHOOT) * POSSESSION_LINKUP_SHARE_PER_POINT,
                            POSSESSION_LINKUP_SHARE_MAX);
                }
            }
            return share;
        }
        if (team.getTactic() instanceof WidePlay) {
            double share = 0;
            double fbPassing = MatchEngine.averagePassing(team, Position.FULLBACK);
            if (fbPassing > 0) {
                share += clamp((fbPassing - NEUTRAL_FB_PASSING) * WIDE_FB_PASSING_PER_POINT,
                        -WIDE_FB_PASSING_MAX, WIDE_FB_PASSING_MAX);
            }
            double mwPassing = MatchEngine.averagePassing(team, Position.MIDWING);
            if (mwPassing > NEUTRAL_MW_PASSING) {
                share += Math.min((mwPassing - NEUTRAL_MW_PASSING) * WIDE_MW_PASSING_PER_POINT, WIDE_MW_PASSING_MAX);
            }
            double fwPace = MatchEngine.averagePace(team, Position.FRONTWING);
            if (fwPace > NEUTRAL_FW_PACE) {
                share += Math.min((fwPace - NEUTRAL_FW_PACE) * WIDE_FW_PACE_PER_POINT, WIDE_FW_PACE_MAX);
            }
            return share;
        }
        if (team.getTactic() instanceof CounterAttack) {
            double share = 0;
            double mfPace = MatchEngine.averagePace(team, Position.MIDFIELD);
            if (mfPace > NEUTRAL_MF_PACE) {
                share += Math.min((mfPace - NEUTRAL_MF_PACE) * COUNTER_MF_PACE_PER_POINT, COUNTER_MF_PACE_MAX);
            }
            double stPace = MatchEngine.averagePace(team, Position.STRIKER);
            if (stPace > MatchEngine.NEUTRAL_ST_PACE) {
                share += Math.min((stPace - MatchEngine.NEUTRAL_ST_PACE) * COUNTER_ST_PACE_PER_POINT, COUNTER_ST_PACE_MAX);
            }
            return share;
        }
        return 0;
    }

    /** Passing เฉลี่ยของแนวหลัง (ผู้เล่นที่ยืนช่อง CB, FB ปรับตามช่องที่ยืน); ไม่มีใครยืนช่องเหล่านี้คืน 0 (GK คิดแยก) */
    static double averageBacklinePassing(TeamSetup team) {
        return MatchEngine.averagePassing(team, Position.CENTER_BACK, Position.FULLBACK);
    }

    /**
     * GK ที่วิ่งเร็วและอ่านเกมรับดี (Pace + Defense) ออกมาตัดบอลก่อนถึงตัวยิง ลดโอกาสบุกของคู่แข่ง
     * สูงกว่าค่ากลางได้โบนัส ต่ำกว่าถูกหัก (ไม่มี GK ลงสนามไม่คิด)
     */
    private static double keeperSweepShare(TeamSetup team, TeamSetup opponent) {
        if (!(opponent.getTactic() instanceof CounterAttack)) return 0;
        for (Player p : team.getStarters()) {
            if (p.getPosition() == Position.GOALKEEPER) {
                double sweep = (p.getPace() + p.getDefense()) / 2.0;
                if (sweep >= NEUTRAL_KEEPER_SWEEP) {
                    return Math.min((sweep - NEUTRAL_KEEPER_SWEEP) * KEEPER_SWEEP_PER_POINT, KEEPER_SWEEP_MAX);
                }
                return -Math.min((NEUTRAL_KEEPER_SWEEP - sweep) * KEEPER_SWEEP_PENALTY_PER_POINT, KEEPER_SWEEP_PENALTY_MAX);
            }
        }
        return 0;
    }

    private static double stanceShare(Stance stance) {
        if (stance == Stance.ALL_OUT_ATTACK) return STANCE_SHARE;
        if (stance == Stance.PARK_THE_BUS) return -STANCE_SHARE;
        return 0;
    }

    private static double clamp(double value, double min, double max) {
        return Math.max(min, Math.min(max, value));
    }
}