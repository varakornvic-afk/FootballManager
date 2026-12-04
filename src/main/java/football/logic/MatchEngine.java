package football.logic;

import football.event.MatchEvent;
import football.model.*;
import java.util.*;

/**
 * ตัวจำลองแมตช์ สุ่มเหตุการณ์ (ยิง เซฟ ฟาวล์ ใบเหลือง/แดง จุดโทษ) เป็นช่วงเวลา
 * โอกาสของแต่ละอย่างขึ้นกับแผน ฟอร์เมชัน ท่าทีเกม ฝีมือและความเหนื่อยของผู้เล่น
 * ใช้ seed เดียวกันจะได้ผลเหมือนเดิมทุกครั้ง
 */
public class MatchEngine {
    // "share" = ความน่าจะเป็นที่เหตุการณ์หนึ่งครั้งจะเกิดกับทีมเหย้า (ฐาน 50/50)
    // ตัวปรับแต่ละอย่าง (แผน, ฟอร์เมชัน, ตัวผู้เล่น, คู่ปะทะตามตำแหน่ง, Stance, ใบแดง) อยู่ใน TacticalEdge
    static final double BASE_EVENT_SHARE = 0.50;
    static final double MIN_SHARE = 0.30;
    static final double MAX_SHARE = 0.70;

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
    // โบนัสแผน Counter Attack: กองหน้าตัวเป้า (STRIKER) ที่ Shoot สูงกว่าค่าเฉลี่ยจบสกอร์คมขึ้น (ได้เฉพาะโบนัส ไม่มีโทษ)
    static final double COUNTER_STRIKER_PER_POINT = 0.01;
    static final double COUNTER_STRIKER_MAX = 0.03;
    // โบนัสแผน Possession: กองกลาง (MF) ในสนามที่ Passing เฉลี่ยสูงกว่าค่าเฉลี่ยของพูล สร้างจังหวะยิงให้ทั้งทีม
    static final double POSSESSION_PASSING_PER_POINT = 0.01;
    static final double POSSESSION_PASSING_MAX = 0.02;
    static final double NEUTRAL_MF_PASSING = 6.7;
    // โบนัสแผน Wide Play: ST ที่โหม่งเก่งกว่าค่าเฉลี่ยของพูล ได้ลูกโหม่งจากเปิดริมเส้น
    static final double WIDE_HEADING_PER_POINT = 0.01;
    static final double WIDE_HEADING_MAX = 0.02;
    static final double NEUTRAL_ST_HEADING = 3.5;
    // แผน Counter Attack: แบ็ก (FULLBACK) ในสนามที่ Defense เฉลี่ยสูงกว่าค่ากลางตั้งรับแน่นก่อนสวนกลับ ได้โบนัส / ต่ำกว่าถูกหักนิดหน่อย
    static final double COUNTER_FB_DEFENSE_PER_POINT = 0.04;
    static final double COUNTER_FB_DEFENSE_MAX = 0.05;
    static final double NEUTRAL_FB_DEFENSE = 4.0;
    // แผน Possession: กองหน้า (STRIKER, FRONTWING) ในสนามที่ Defense เฉลี่ยสูงกว่าค่ากลางเพรสซิ่งแย่งบอลคืนได้ดี ได้โบนัส / ต่ำกว่าถูกหักนิดหน่อย
    static final double POSSESSION_FWD_DEFENSE_PER_POINT = 0.02;
    static final double POSSESSION_FWD_DEFENSE_MAX = 0.02;
    static final double NEUTRAL_FWD_DEFENSE = 1.4;
    // แผน Wide Play: แบ็ก (FULLBACK) ในสนามที่ Passing เฉลี่ยสูงกว่าค่ากลางเปิดบอลริมเส้นได้ดี ได้โบนัส / ต่ำกว่าถูกหักนิดหน่อย
    static final double WIDE_FB_PASSING_PER_POINT = 0.04;
    static final double WIDE_FB_PASSING_MAX = 0.05;
    static final double NEUTRAL_FB_PASSING = 4.25;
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
                                "PENALTY GOAL! 🎯 scored by " + penaltyTaker.getName()));
                    } else {
                        events.add(new MatchEvent(minute, teamName, penaltyTaker, MatchEvent.EventType.PENALTY,
                                "PENALTY MISSED! ❌ saved by GK (Taker: " + penaltyTaker.getName() + ")"));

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
        double shoot = shooter.getShoot() * Fatigue.factor(shooter); // คนเหนื่อยยิงแม่นน้อยลง
        double skill = (shoot - NEUTRAL_SHOOT) - (defenseBlock(defender) - NEUTRAL_BLOCK);
        chance += clamp(skill * SHOT_SKILL_PER_POINT, -SHOT_SKILL_MAX, SHOT_SKILL_MAX);

        // Counter Attack: ST ที่ยิงแม่นกว่าค่าเฉลี่ยจบสกอร์คมขึ้นเล็กน้อย
        if (attacker.getTactic() instanceof CounterAttack && shooter.getPosition() == Position.STRIKER) {
            double sharp = shoot - NEUTRAL_SHOOT;
            if (sharp > 0) chance += Math.min(sharp * COUNTER_STRIKER_PER_POINT, COUNTER_STRIKER_MAX);
        }

        // Counter Attack: Defense ของแบ็กในสนาม สูงกว่าค่ากลางได้โบนัส ต่ำกว่าถูกหัก (ไม่มีแบ็กในสนามไม่คิด)
        if (attacker.getTactic() instanceof CounterAttack) {
            double fbDefense = averageDefense(attacker, Position.FULLBACK);
            if (fbDefense > 0) {
                chance += clamp((fbDefense - NEUTRAL_FB_DEFENSE) * COUNTER_FB_DEFENSE_PER_POINT,
                        -COUNTER_FB_DEFENSE_MAX, COUNTER_FB_DEFENSE_MAX);
            }
        }

        // Wide Play: Passing ของแบ็กในสนาม สูงกว่าค่ากลางได้โบนัส ต่ำกว่าถูกหัก (ไม่มีแบ็กในสนามไม่คิด)
        if (attacker.getTactic() instanceof WidePlay) {
            double fbPassing = averagePassing(attacker, Position.FULLBACK);
            if (fbPassing > 0) {
                chance += clamp((fbPassing - NEUTRAL_FB_PASSING) * WIDE_FB_PASSING_PER_POINT,
                        -WIDE_FB_PASSING_MAX, WIDE_FB_PASSING_MAX);
            }
        }

        // Possession: Defense ของกองหน้า (ST, FW) ในสนาม สูงกว่าค่ากลางได้โบนัส ต่ำกว่าถูกหัก (ไม่มีกองหน้าในสนามไม่คิด)
        if (attacker.getTactic() instanceof Possession) {
            double fwdDefense = averageDefense(attacker, Position.STRIKER, Position.FRONTWING);
            if (fwdDefense > 0) {
                chance += clamp((fwdDefense - NEUTRAL_FWD_DEFENSE) * POSSESSION_FWD_DEFENSE_PER_POINT,
                        -POSSESSION_FWD_DEFENSE_MAX, POSSESSION_FWD_DEFENSE_MAX);
            }
        }

        // Possession: MF ที่จ่ายเก่งช่วยสร้างจังหวะยิงให้ทั้งทีม (ได้เฉพาะโบนัส ไม่มีโทษ)
        if (attacker.getTactic() instanceof Possession) {
            double passing = averageMidfieldPassing(attacker);
            if (passing > NEUTRAL_MF_PASSING) {
                chance += Math.min((passing - NEUTRAL_MF_PASSING) * POSSESSION_PASSING_PER_POINT, POSSESSION_PASSING_MAX);
            }
        }

        // Wide Play: ST ที่โหม่งเก่งจบจากลูกเปิดริมเส้นได้ดีขึ้นเล็กน้อย
        if (attacker.getTactic() instanceof WidePlay && shooter.getPosition() == Position.STRIKER) {
            double heading = shooter.getHeading() - NEUTRAL_ST_HEADING;
            if (heading > 0) chance += Math.min(heading * WIDE_HEADING_PER_POINT, WIDE_HEADING_MAX);
        }

        if (attacker.getTactic().beats(defender.getTactic())) chance += TACTIC_WIN_GOAL;
        if (defender.getTactic().beats(attacker.getTactic())) chance -= TACTIC_WIN_GOAL;

        // ทีมรับที่บุกหมดตัวเปิดช่องให้เสียง่ายขึ้น / ทีมที่จอดรถบัสเสียยากขึ้น
        if (defender.getStance() == Stance.ALL_OUT_ATTACK) chance += STANCE_GOAL;
        if (defender.getStance() == Stance.PARK_THE_BUS) chance -= STANCE_GOAL;

        return clamp(chance, MIN_GOAL_CHANCE, MAX_GOAL_CHANCE);
    }

    /** Passing เฉลี่ยของผู้เล่นตัวจริงในตำแหน่งที่ระบุ; ไม่มีใครในตำแหน่งนั้นเลยคืน 0 */
    static double averagePassing(TeamSetup team, Position... positions) {
        List<Position> wanted = Arrays.asList(positions);
        return team.getStarters().stream()
                .filter(p -> wanted.contains(p.getPosition()))
                .mapToInt(Player::getPassing)
                .average().orElse(0);
    }

    /** Defense เฉลี่ยของผู้เล่นตัวจริงในตำแหน่งที่ระบุ; ไม่มีใครในตำแหน่งนั้นเลยคืน 0 */
    static double averageDefense(TeamSetup team, Position... positions) {
        List<Position> wanted = Arrays.asList(positions);
        return team.getStarters().stream()
                .filter(p -> wanted.contains(p.getPosition()))
                .mapToInt(Player::getDefense)
                .average().orElse(0);
    }

    /** Passing เฉลี่ยของกองกลาง (MIDFIELD) ที่อยู่ในสนาม; ไม่มีกองกลางเลยคืน 0 */
    static double averageMidfieldPassing(TeamSetup team) {
        return team.getStarters().stream()
                .filter(p -> p.getPosition() == Position.MIDFIELD)
                .mapToInt(Player::getPassing)
                .average().orElse(0);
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
                defenseTotal += p.getDefense();
                outfield++;
            }
        }
        double averageDefense = outfield == 0 ? 0 : defenseTotal / outfield;
        return (1 - KEEPER_BLOCK_WEIGHT) * averageDefense + KEEPER_BLOCK_WEIGHT * (saving / 2.0);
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