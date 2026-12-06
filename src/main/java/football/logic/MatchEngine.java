package football.logic;

import football.event.MatchEvent;
import football.model.*;
import java.util.*;
import java.util.function.ToIntFunction;

/**
 * ตัวจำลองแมตช์ สุ่มเหตุการณ์ (ยิง เซฟ ฟาวล์ ใบเหลือง/แดง จุดโทษ) เป็นช่วงเวลา
 * โอกาสของแต่ละอย่างขึ้นกับแผน ฟอร์เมชัน ท่าทีเกม ฝีมือและความเหนื่อยของผู้เล่น
 * ใช้ seed เดียวกันจะได้ผลเหมือนเดิมทุกครั้ง
 */
public class MatchEngine {
    // "share" = ความน่าจะเป็นที่เหตุการณ์หนึ่งครั้งจะเกิดกับทีมเหย้า (ฐาน 50/50)
    // ตัวปรับแต่ละอย่าง (แผน, ฟอร์เมชัน, ตัวผู้เล่น, คู่ปะทะตามตำแหน่ง, Stance, ใบแดง) อยู่ใน TacticalEdge
    static final double BASE_EVENT_SHARE = 0.50;
    static final double MIN_SHARE = 0.25;
    static final double MAX_SHARE = 0.75;

    // "goal chance" = โอกาสที่การยิงปกติจะเป็นประตู (ฐาน 35% เหมือนเดิม)
    static final double BASE_GOAL_CHANCE = 0.35;
    static final double ATTACK_VS_DEFENSE_GOAL = 0.01; // ต่อ 1 แต้มที่ attack ของฟอร์เมชันผู้ยิงสูงกว่า defense ของฟอร์เมชันทีมรับ
    static final double TACTIC_WIN_GOAL = 0.03;       // ผู้ยิงชนะทางแผนผู้รับ: เข้าง่ายขึ้น (แพ้ทาง: ยากขึ้น)
    static final double STANCE_GOAL = 0.12;           // ทีมรับเล่น ALL_OUT_ATTACK: เสียง่ายขึ้น, PARK_THE_BUS: เสียยากขึ้น
    // ฝีมือผู้ยิง (Shoot) สู้แนวรับของทีมรับ (Defense เฉลี่ยของตัวสนาม + Saving ของ GK)
    static final double SHOT_SKILL_PER_POINT = 0.04;
    static final double SHOT_SKILL_MAX = 0.15;
    static final double NEUTRAL_SHOOT = 3.8;          // Shoot เฉลี่ยของผู้เล่นสนามในพูล
    static final double KEEPER_BLOCK_WEIGHT = 0.6;     // น้ำหนักของ GK (Saving หารสอง) ในแนวรับรวม ที่เหลือเป็น Defense เฉลี่ยของตัวสนาม
    static final double NEUTRAL_BLOCK = 4.3;          // แนวรับเฉลี่ยของพูล: 0.4 x Defense เฉลี่ย 3.9 + 0.6 x (Saving GK เฉลี่ย 9.25 / 2) = 4.3
    // แผน Counter Attack ยิงน้อยแต่โหด: ทุกลูกยิงของทีมที่เล่นแผนนี้เข้าง่ายขึ้นเล็กน้อย (ไม่ขึ้นกับผู้เล่น ได้เฉพาะโบนัส)
    static final double COUNTER_CLINICAL_BONUS = 0.02;
    // โบนัสแผน Counter Attack: กองหน้าตัวเป้า (STRIKER) ที่ Pace สูงกว่าค่าเฉลี่ยวิ่งสวนกลับไวขึ้น ได้ลูกยิงดีขึ้น (ได้เฉพาะโบนัส ไม่มีโทษ)
    static final double COUNTER_STRIKER_PER_POINT = 0.01;
    static final double COUNTER_STRIKER_MAX = 0.03;
    static final double NEUTRAL_ST_PACE = 5.8;        // Pace เฉลี่ยของ STRIKER ในพูลนักเตะ
    // Counter Attack: ST ที่ยิงคม (Shoot สูง) จบจังหวะสวนกลับได้ดีขึ้นอีกชั้น (ซ้อนกับโบนัส Pace แต่เบากว่า ได้เฉพาะโบนัส ไม่มีโทษ)
    static final double COUNTER_STRIKER_SHOOT_PER_POINT = 0.015;
    static final double COUNTER_STRIKER_SHOOT_MAX = 0.02;
    static final double NEUTRAL_ST_SHOOT = 6.0;       // ต่ำกว่า Shoot เฉลี่ยของ STRIKER ในพูล (6.6) เล็กน้อย ให้ ST ทั่วไปได้โบนัสนิดหน่อย
    // โบนัสแผน Wide Play: ST ที่โหม่งเก่งกว่าค่าเฉลี่ยของพูล ได้ลูกโหม่งจากเปิดริมเส้น
    static final double WIDE_HEADING_PER_POINT = 0.02;
    static final double WIDE_HEADING_MAX = 0.05;
    static final double NEUTRAL_ST_HEADING = 3.5;
    // แผน Counter Attack ตอนเป็นฝ่ายรับ: แบ็ก (FULLBACK) ในสนามที่ Defense เฉลี่ยสูงกว่าค่ากลางตั้งรับแน่น ลดโอกาสทำประตูของคู่แข่ง / ต่ำกว่าทำให้หลังรั่ว
    static final double COUNTER_FB_DEFENSE_PER_POINT = 0.04;
    static final double COUNTER_FB_DEFENSE_MAX = 0.05;
    // ฝั่งโทษเบากว่าฝั่งโบนัส: ต่ำกว่าค่ากลางหักแต้มละ 0.02 สูงสุด 0.03
    static final double COUNTER_FB_DEFENSE_PENALTY_PER_POINT = 0.02;
    static final double COUNTER_FB_DEFENSE_PENALTY_MAX = 0.03;
    // เท่าค่าเฉลี่ย FB Defense ของพูลนักเตะ (แบ็กระดับเฉลี่ยได้ 0)
    static final double NEUTRAL_FB_DEFENSE = 4.8;
    // แผน Possession: กองหน้า (STRIKER, FRONTWING) ในสนามที่ Defense เฉลี่ยสูงกว่าค่ากลางเพรสซิ่งแย่งบอลคืนได้ดี ได้โบนัส / ต่ำกว่าถูกหักนิดหน่อย
    static final double POSSESSION_FWD_DEFENSE_PER_POINT = 0.02;
    static final double POSSESSION_FWD_DEFENSE_MAX = 0.02;
    static final double NEUTRAL_FWD_DEFENSE = 1.4;
    // Possession: ST ที่จ่ายดี (Passing >= 3) คอยเปิดให้ปีกหน้า (FW) ที่ยิงคมจบสกอร์ ได้เฉพาะโบนัส ไม่มีโทษ
    static final double POSSESSION_LINKUP_MIN_ST_PASSING = 3.0;
    static final double POSSESSION_LINKUP_PER_POINT = 0.015;
    static final double POSSESSION_LINKUP_MAX = 0.03;
    static final double NEUTRAL_FW_SHOOT = 5.0;       // Shoot เฉลี่ยของ FRONTWING ในพูลนักเตะ
    // แผงหลัง (FB + CB) ในสนามที่ Shoot เฉลี่ยสูงกว่าค่าเริ่มนับ ขึ้นไปยิงไกล/ซ้อนขึ้นได้ ให้ทั้งทีมจบสกอร์ง่ายขึ้น (ทุกแผน ได้เฉพาะโบนัส ไม่มีโทษ)
    // เช่น มีตัว Shoot 3 สองคนในแผงหลัง (เฉลี่ย 2.0) ได้ +0.03, สามคน (เฉลี่ย 2.5) ได้ +0.05
    static final double BACKLINE_SHOOT_PER_POINT = 0.06;
    static final double BACKLINE_SHOOT_MAX = 0.05;
    static final double NEUTRAL_BACKLINE_SHOOT = 1.5;    // ค่าเริ่มนับโบนัส (ต่ำกว่านี้ = 0 ไม่ถูกหัก)
    // แผน Wide Play: CB ของทีมรับที่โหม่งเก่งกว่าค่ากลาง ลดโบนัสโหม่งของ ST (ได้เฉพาะลดโบนัส ไม่มีโทษ)
    static final double WIDE_CB_HEADING_PER_POINT = 0.01;
    static final double WIDE_CB_HEADING_MAX = 0.02;
    static final double NEUTRAL_CB_HEADING = 5.0;
    static final double MIN_GOAL_CHANCE = 0.15;
    static final double MAX_GOAL_CHANCE = 0.60;

    private final Random rand;

    // จำนวนใบเหลืองที่แต่ละคนได้ในแมตช์นี้ คีย์ = "Home:ชื่อ" หรือ "Away:ชื่อ" (แยกฝั่ง เพราะนักเตะชื่อเดียวกันอาจอยู่ทั้งสองทีม)
    private final Map<String, Integer> yellowCards = new HashMap<>();
    /** จำนวนใบแดงสะสมของแต่ละทีมตลอดแมตช์ (ครบ FORFEIT_RED_CARDS ใบ = ถูกปรับแพ้) */
    private final Map<String, Integer> redCards = new HashMap<>();
    private int forfeitRedCards = FORFEIT_RED_CARDS;

    /** จำนวนใบแดงที่ทำให้ทีมถูกปรับแพ้ */
    public static final int FORFEIT_RED_CARDS = 5;
    /** ข้อความที่ต่อท้ายคำอธิบายใบแดงใบที่ทำให้ถูกปรับแพ้ (UI ใช้ตรวจ) */
    public static final String FORFEIT_MARK = "FORFEITED";

    public MatchEngine() {
        this(System.currentTimeMillis());
    }

    public MatchEngine(long seed) {
        this.rand = new Random(seed);
    }

    /** ใช้ในเทสต์เท่านั้น: ปรับจำนวนใบแดงที่ทำให้ถูกปรับแพ้ เพราะครบ 5 ใบเกิดขึ้นยากมาก */
    MatchEngine(long seed, int forfeitRedCards) {
        this(seed);
        this.forfeitRedCards = forfeitRedCards;
    }

    /** จำลองการแข่งขันตามช่วงเวลา (Period) และคืนค่าผลการแข่งขันครึ่งนั้นๆ เป็น MatchHalfResult */
    public MatchHalfResult simulatePeriod(int startMinute, int endMinute, TeamSetup homeTeam, TeamSetup awayTeam) {
        return new MatchHalfResult(generateHalfEvents(startMinute, endMinute, homeTeam, awayTeam));
    }

    /** คำนวณและสุ่มเหตุการณ์ที่จะเกิดขึ้นในแต่ละครึ่ง */
    public List<MatchEvent> generateHalfEvents(int startMinute, int endMinute, TeamSetup homeTeam, TeamSetup awayTeam) {
        List<MatchEvent> events = new ArrayList<>();

        // ความน่าจะเป็นที่เหตุการณ์จะเกิดกับทีมเหย้า (คิดจากแผน/ฟอร์เมชัน/ตัวผู้เล่น/Stance/จำนวนคนตอนต้นครึ่ง)
        double homeShare = homeEventShare(homeTeam, awayTeam);

        halfLoop:
        for (int minute = startMinute; minute <= endMinute; minute += rand.nextInt(3) + 2) {
            double roll = rand.nextDouble();
            boolean isHomeEvent = rand.nextDouble() < homeShare;

            TeamSetup currentTeam = isHomeEvent ? homeTeam : awayTeam;
            TeamSetup defendingTeam = isHomeEvent ? awayTeam : homeTeam;
            String teamName = isHomeEvent ? "Home" : "Away";
            List<Player> activeStarters = currentTeam.getStarters();

            if (activeStarters.isEmpty()) continue;

            if (roll < 0.15) {
                double foulRoll = rand.nextDouble();

                if (foulRoll < 0.05) {
                    // 1. เลือกคนยิงจุดโทษตามค่ายิง (ยิ่ง Shoot เยอะ ยิ่งมีโอกาสถูกเลือก)
                    Player penaltyTaker = selectByShoot(activeStarters);
                    applyEventFatigue(penaltyTaker); // สุ่มลดความเหนื่อยคนยิงจุดโทษ

                    // 2. คำนวณโอกาสเข้าตามค่า Shoot ของคนยิง (ฐาน 50% + ค่า Shoot * 5%)
                    // ล็อกเพดานโอกาสเข้าสูงสุดไว้ที่ 95%
                    double scoreChance = Math.min(0.95, 0.50 + (penaltyTaker.getShoot() * 0.05));
                    boolean isPenaltyGoal = rand.nextDouble() < scoreChance;

                    if (isPenaltyGoal) {
                        events.add(new MatchEvent(minute, teamName, penaltyTaker, MatchEvent.EventType.GOAL,
                                "Penalty scored by " + penaltyTaker.getName() + " ⚽"));
                    } else {
                        events.add(new MatchEvent(minute, teamName, penaltyTaker, MatchEvent.EventType.PENALTY,
                                "Penalty saved by GK 🧤 (" + penaltyTaker.getName() + ")"));

                        // บวกยอดเซฟให้ผู้รักษาประตูฝั่งตรงข้าม
                        for (Player p : defendingTeam.getStarters()) {
                            if (p instanceof GoalKeeper) {
                                ((GoalKeeper) p).onSaveInGame();
                                break;
                            }
                        }
                    }
                } else {
                    // เหตุการณ์ฟาวล์หรือโดนใบ
                    Player player = activeStarters.get(rand.nextInt(activeStarters.size()));
                    applyEventFatigue(player); // สุ่มลดความเหนื่อยคนทำฟาวล์

                    if (foulRoll < 0.08) {
                        Player sentOff = notGoalkeeper(activeStarters, player);
                        String redDesc = "Red card for " + sentOff.getName() + " 🟥 (Sent off!)";
                        boolean forfeit = registerRedCard(teamName);
                        events.add(new MatchEvent(minute, teamName, sentOff, MatchEvent.EventType.RED_CARD,
                                forfeit ? redDesc + " " + FORFEIT_MARK : redDesc));
                        if (forfeit) break halfLoop; // ทีมถูกปรับแพ้ ไม่ต้องสร้างเหตุการณ์ต่อ
                    } else if (foulRoll < 0.23) {
                        if (isSecondYellow(teamName, player)) {
                            // ใบเหลืองใบที่ 2 ของคนเดิมในทีมเดิม = ใบแดง
                            String redDesc = "Red card for " + player.getName() + " 🟥 (Second yellow, sent off!)";
                            boolean forfeit = registerRedCard(teamName);
                            events.add(new MatchEvent(minute, teamName, player, MatchEvent.EventType.RED_CARD,
                                    forfeit ? redDesc + " " + FORFEIT_MARK : redDesc));
                            if (forfeit) break halfLoop; // ทีมถูกปรับแพ้ ไม่ต้องสร้างเหตุการณ์ต่อ
                        } else {
                            events.add(new MatchEvent(minute, teamName, player, MatchEvent.EventType.YELLOW_CARD,
                                    "Yellow card for " + player.getName() + " 🟨"));
                        }
                    } else {
                        events.add(new MatchEvent(minute, teamName, player, MatchEvent.EventType.FOUL,
                                "Foul by " + player.getName() + " 🛑"));
                    }
                }
            } else if (roll < 0.30) {
                // เหตุการณ์ยิงประตูแบบปกติ: คนที่ Shoot สูงมีโอกาสได้ยิงมากกว่า (รวม GK ด้วย แต่ Shoot ต่ำจึงยิงน้อยมาก)
                Player shooter = selectByShoot(activeStarters);
                applyEventFatigue(shooter); // สุ่มลดความเหนื่อยคนยิง

                boolean isGoal = rand.nextDouble() < shotConversionChance(currentTeam, defendingTeam, shooter);

                if (isGoal) {
                    events.add(new MatchEvent(minute, teamName, shooter, MatchEvent.EventType.GOAL,
                            "GOAL! scored by " + shooter.getName() + " ⚽"));
                } else {
                    events.add(new MatchEvent(minute, teamName, shooter, MatchEvent.EventType.SAVE,
                            "Shot saved by GK 🧤"));

                    // เรียกระบบสะสมจำนวนเซฟของ GoalKeeper ทีมรับ
                    for (Player p : defendingTeam.getStarters()) {
                        if (p instanceof GoalKeeper) {
                            ((GoalKeeper) p).onSaveInGame();
                            break;
                        }
                    }
                }
            }
        }
        return events;
    }

    // ผลของแผน / ฟอร์เมชัน / ตัวผู้เล่น

    /**
     * ความน่าจะเป็นที่เหตุการณ์หนึ่งครั้งจะเกิดกับทีมเหย้า
     * ฐาน 50% แล้วบวกส่วนต่างของ TacticalEdge ระหว่างสองทีม (ผลสองฝั่งรวมกันได้ 100% เสมอ)
     */
    static double homeEventShare(TeamSetup home, TeamSetup away) {
        double delta = TacticalEdge.of(home, away).total() - TacticalEdge.of(away, home).total();
        return clamp(BASE_EVENT_SHARE + delta, MIN_SHARE, MAX_SHARE);
    }

    /** โอกาสที่การยิงปกติของ shooter (ทีม attacker) ต่อทีม defender จะเป็นประตู */
    static double shotConversionChance(TeamSetup attacker, TeamSetup defender, Player shooter) {
        double chance = BASE_GOAL_CHANCE;

        // ฟอร์เมชันบุกของผู้ยิง เทียบกับฟอร์เมชันรับของทีมรับ
        chance += (attacker.getFormation().getAttack() - defender.getFormation().getDefense())
                * ATTACK_VS_DEFENSE_GOAL;

        // ฝีมือผู้ยิง (Shoot) เทียบกับแนวรับของทีมรับ (Defense ของตัวสนาม + Saving ของ GK)
        double shoot = shooter.getShoot() * Fatigue.factor(shooter) * attacker.performanceFactor(shooter); // คนเหนื่อยยิงแม่นน้อยลง
        double skill = (shoot - NEUTRAL_SHOOT) - (defenseBlock(defender) - NEUTRAL_BLOCK);
        chance += clamp(skill * SHOT_SKILL_PER_POINT, -SHOT_SKILL_MAX, SHOT_SKILL_MAX);

        // Counter Attack: ST ที่วิ่งเร็วกว่าค่าเฉลี่ยสวนกลับไวขึ้น ยิงได้ดีขึ้นเล็กน้อย (คนเหนื่อยวิ่งช้าลงตามความล้า)
        if (attacker.getTactic() instanceof CounterAttack) chance += COUNTER_CLINICAL_BONUS;

        if (attacker.getTactic() instanceof CounterAttack && attacker.currentPosition(shooter) == Position.STRIKER) {
            double pace = shooter.getPace() * Fatigue.factor(shooter) * attacker.performanceFactor(shooter);
            double fast = pace - NEUTRAL_ST_PACE;
            if (fast > 0) chance += Math.min(fast * COUNTER_STRIKER_PER_POINT, COUNTER_STRIKER_MAX);
            double sharp = shooter.getShoot() * Fatigue.factor(shooter) * attacker.performanceFactor(shooter) - NEUTRAL_ST_SHOOT;
            if (sharp > 0) chance += Math.min(sharp * COUNTER_STRIKER_SHOOT_PER_POINT, COUNTER_STRIKER_SHOOT_MAX);
        }

        // ทีมรับเล่น Counter Attack: Defense ของแบ็กในสนามสูงกว่าค่ากลาง => หลังเหนียว ลดโอกาสทำประตูของฝั่งยิง
        // ต่ำกว่าค่ากลาง => หลังรั่ว เพิ่มโอกาสให้ฝั่งยิง (ไม่มีแบ็กในสนามไม่คิด)
        if (defender.getTactic() instanceof CounterAttack) {
            double fbDefense = averageDefense(defender, Position.FULLBACK);
            if (fbDefense > 0) {
                chance -= counterFullbackDefenseBonus(fbDefense);
            }
        }

        // Possession: Defense ของกองหน้า (ST, FW) ในสนาม สูงกว่าค่ากลางได้โบนัส ต่ำกว่าถูกหัก (ไม่มีกองหน้าในสนามไม่คิด)
        if (attacker.getTactic() instanceof Possession) {
            double fwdDefense = averageDefense(attacker, Position.STRIKER, Position.FRONTWING);
            if (fwdDefense > 0) {
                chance += clamp((fwdDefense - NEUTRAL_FWD_DEFENSE) * POSSESSION_FWD_DEFENSE_PER_POINT,
                        -POSSESSION_FWD_DEFENSE_MAX, POSSESSION_FWD_DEFENSE_MAX);
            }

            // ST จ่ายดี (ผ่านเงื่อนไขแรก) ค่อยดู Shoot เฉลี่ยของ FW ที่ลงสนาม ถ้าสูงกว่าค่ากลางได้โบนัสกลาง ๆ (ไม่มี ST หรือ FW ไม่คิด)
            if (averagePassing(attacker, Position.STRIKER) >= POSSESSION_LINKUP_MIN_ST_PASSING) {
                double fwShoot = averageShoot(attacker, Position.FRONTWING);
                if (fwShoot > NEUTRAL_FW_SHOOT) {
                    chance += Math.min((fwShoot - NEUTRAL_FW_SHOOT) * POSSESSION_LINKUP_PER_POINT, POSSESSION_LINKUP_MAX);
                }
            }
        }

        // Wide Play: ST ที่โหม่งเก่งจบจากลูกเปิดริมเส้นได้ดีขึ้นเล็กน้อย แต่ CB ของทีมรับที่โหม่งเก่งลดโบนัสนี้ลง
        if (attacker.getTactic() instanceof WidePlay && attacker.currentPosition(shooter) == Position.STRIKER) {
            double heading = shooter.getHeading() * attacker.performanceFactor(shooter) - NEUTRAL_ST_HEADING;
            if (heading > 0) chance += Math.min(heading * WIDE_HEADING_PER_POINT, WIDE_HEADING_MAX);
            double cbHeading = averageHeading(defender, Position.CENTER_BACK);
            if (cbHeading > NEUTRAL_CB_HEADING) {
                chance -= Math.min((cbHeading - NEUTRAL_CB_HEADING) * WIDE_CB_HEADING_PER_POINT, WIDE_CB_HEADING_MAX);
            }
        }

        // แผงหลัง (FB + CB) ในสนามที่ Shoot เฉลี่ยสูง ช่วยให้ทั้งทีมจบสกอร์ง่ายขึ้น (ได้เฉพาะโบนัส ไม่มีแผงหลังในสนามไม่คิด)
        double backShoot = averageShoot(attacker, Position.FULLBACK, Position.CENTER_BACK);
        if (backShoot > 0) {
            chance += clamp((backShoot - NEUTRAL_BACKLINE_SHOOT) * BACKLINE_SHOOT_PER_POINT,
                    0, BACKLINE_SHOOT_MAX);
        }

        if (attacker.getTactic().beats(defender.getTactic())) chance += TACTIC_WIN_GOAL;
        if (defender.getTactic().beats(attacker.getTactic())) chance -= TACTIC_WIN_GOAL;

        // ทีมรับที่บุกหมดตัวเปิดช่องให้เสียง่ายขึ้น / ทีมที่จอดรถบัสเสียยากขึ้น
        if (defender.getStance() == Stance.ALL_OUT_ATTACK) chance += STANCE_GOAL;
        if (defender.getStance() == Stance.PARK_THE_BUS) chance -= STANCE_GOAL;

        return clamp(chance, MIN_GOAL_CHANCE, MAX_GOAL_CHANCE);
    }

    /** Passing เฉลี่ยของผู้เล่นที่ยืนช่องตำแหน่งที่ระบุ (ปรับตามช่องที่ยืน); ไม่มีใครยืนช่องนั้นเลยคืน 0 */
    static double averagePassing(TeamSetup team, Position... positions) {
        return slotAverage(team, Player::getPassing, positions);
    }

    /** Heading เฉลี่ยของผู้เล่นที่ยืนช่องตำแหน่งที่ระบุ (ปรับตามช่องที่ยืน); ไม่มีใครยืนช่องนั้นเลยคืน 0 */
    static double averageHeading(TeamSetup team, Position... positions) {
        return slotAverage(team, Player::getHeading, positions);
    }

    /** Shoot เฉลี่ยของผู้เล่นที่ยืนช่องตำแหน่งที่ระบุ (ปรับตามช่องที่ยืน); ไม่มีใครยืนช่องนั้นเลยคืน 0 */
    static double averageShoot(TeamSetup team, Position... positions) {
        return slotAverage(team, Player::getShoot, positions);
    }

    /** Defense เฉลี่ยของผู้เล่นที่ยืนช่องตำแหน่งที่ระบุ (ปรับตามช่องที่ยืน); ไม่มีใครยืนช่องนั้นเลยคืน 0 */
    static double averageDefense(TeamSetup team, Position... positions) {
        return slotAverage(team, Player::getDefense, positions);
    }

    /** Pace เฉลี่ยของผู้เล่นที่ยืนช่องตำแหน่งที่ระบุ; ไม่มีใครยืนช่องนั้นเลยคืน 0 */
    static double averagePace(TeamSetup team, Position... positions) {
        return slotAverage(team, Player::getPace, positions);
    }

    private static double slotAverage(TeamSetup team, ToIntFunction<Player> stat, Position... positions) {
        List<Position> wanted = Arrays.asList(positions);
        double total = 0;
        int count = 0;
        for (Map.Entry<Slot, Player> e : team.getLineup().entrySet()) {
            if (wanted.contains(e.getKey().getPosition())) {
                total += stat.applyAsInt(e.getValue()) * team.performanceFactor(e.getValue());
                count++;
            }
        }
        return count == 0 ? 0 : total / count;
    }

    /** แนวรับของทีม = ถ่วงน้ำหนักระหว่าง (Defense เฉลี่ยของตัวสนาม) กับ (Saving ของ GK ที่ปรับสเกลลงครึ่งหนึ่ง) โดย GK ได้ KEEPER_BLOCK_WEIGHT */
    static double defenseBlock(TeamSetup team) {
        double defenseTotal = 0;
        int outfield = 0;
        double saving = 0;
        for (Player p : team.getStarters()) {
            if (p.getPosition() == Position.GOALKEEPER) {
                saving = p.getSaving() * Fatigue.factor(p); // GK เหนื่อยจากการเซฟ เซฟได้แย่ลง
            } else {
                defenseTotal += p.getDefense() * team.performanceFactor(p);
                outfield++;
            }
        }
        double averageDefense = outfield == 0 ? 0 : defenseTotal / outfield;
        return (1 - KEEPER_BLOCK_WEIGHT) * averageDefense + KEEPER_BLOCK_WEIGHT * (saving / 2.0);
    }

    /** โบนัส/โทษของ Counter Attack จาก Defense เฉลี่ยของแบ็ก: เหนือค่ากลางได้ +0.04/แต้ม (สูงสุด 0.05) ต่ำกว่าหัก 0.02/แต้ม (สูงสุด 0.03) */
    static double counterFullbackDefenseBonus(double fbDefense) {
        double diff = fbDefense - NEUTRAL_FB_DEFENSE;
        return diff >= 0
                ? Math.min(diff * COUNTER_FB_DEFENSE_PER_POINT, COUNTER_FB_DEFENSE_MAX)
                : Math.max(diff * COUNTER_FB_DEFENSE_PENALTY_PER_POINT, -COUNTER_FB_DEFENSE_PENALTY_MAX);
    }

    private static double clamp(double value, double min, double max) {
        return Math.max(min, Math.min(max, value));
    }

    /** สุ่มเลือกผู้เล่นโดยให้น้ำหนักกับคนที่มีค่า Shoot สูงกว่า (ใช้กับทั้งจุดโทษและการยิงปกติ) */
    private Player selectByShoot(List<Player> players) {
        double totalWeight = 0;
        for (Player p : players) totalWeight += shootWeight(p);

        if (totalWeight <= 0) return players.get(rand.nextInt(players.size()));

        double roll = rand.nextDouble() * totalWeight;
        double currentSum = 0;

        for (Player p : players) {
            currentSum += shootWeight(p);
            if (roll < currentSum) {
                return p;
            }
        }
        return players.get(0);
    }

    /** น้ำหนักการถูกเลือกยิง = Shoot x ตัวคูณความล้า (คนหมดแรงยิงน้อยลง) */
    private static double shootWeight(Player p) {
        return p.getShoot() * Fatigue.factor(p);
    }

    /**
     * ผู้รักษาประตูไม่โดนใบแดง (ทีมต้องมี GK 1 คนเสมอ):
     * ถ้าสุ่มได้ GK ให้ใช้ผู้เล่นสนามคนถัดไปในลิสต์แทน (ไม่ใช้ rand เพื่อไม่ให้ผลสุ่มตาม seed เปลี่ยน)
     */
    private Player notGoalkeeper(List<Player> players, Player chosen) {
        if (chosen.getPosition() != Position.GOALKEEPER && !(chosen instanceof GoalKeeper)) return chosen;
        int start = players.indexOf(chosen);
        for (int i = 1; i < players.size(); i++) {
            Player p = players.get((start + i) % players.size());
            if (p.getPosition() != Position.GOALKEEPER && !(p instanceof GoalKeeper)) return p;
        }
        return chosen;
    }

    /**
     * นับใบเหลืองของผู้เล่นคนนี้ในทีมนี้ และคืน true ถ้านี่คือใบเหลืองใบที่ 2 (ต้องเป็นใบแดง)
     * ผู้รักษาประตูไม่โดนไล่ออก (เหมือนกติกาใบแดงปกติ) จึงไม่นับ
     * ไม่ใช้ rand เพื่อไม่ให้ผลสุ่มตาม seed เปลี่ยน
     */
    /** นับใบแดงของทีม คืน true ถ้าครบ FORFEIT_RED_CARDS ใบ (ทีมนี้ถูกปรับแพ้) */
    private boolean registerRedCard(String teamName) {
        return redCards.merge(teamName, 1, Integer::sum) >= forfeitRedCards;
    }

    private boolean isSecondYellow(String teamName, Player player) {
        if (player.getPosition() == Position.GOALKEEPER || player instanceof GoalKeeper) return false;
        String key = teamName + ":" + player.getName();
        int count = yellowCards.merge(key, 1, Integer::sum);
        if (count >= 2) {
            yellowCards.remove(key);
            return true;
        }
        return false;
    }

    /** สุ่มลดค่า Stamina (โอกาส 10%) เฉพาะนักเตะที่ไม่ใช่ผู้รักษาประตู */
    private void applyEventFatigue(Player player) {
        if (player.getPosition() != Position.GOALKEEPER && rand.nextDouble() < 0.10) {
            player.setStamina(Math.max(0, player.getStamina() - 1));
        }
    }
}