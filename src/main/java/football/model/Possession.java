package football.model;

/**
 * แผนครองบอล ต่อบอลขึ้นหน้าทั้งทีม ชนะแผน Wide Play
 */
public class Possession implements Tactic {
    @Override
    public String getName() { return "Possession"; }

    @Override
    public String getDescription() { return "ต่อบอล ขึ้นหมด ลงหมด"; }

    @Override
    public boolean beats(Tactic other) { return other instanceof WidePlay; }

    /** เน้นการจ่าย (Passing) และกองกลาง (MIDFIELD) ที่จ่ายเก่งเป็นหัวใจของเกมครองบอล (ได้โบนัสครึ่งหนึ่งของ Passing) */
    @Override
    public int fitScore(Player p) {
        int score = p.getPassing();
        if (p.getPosition() == Position.MIDFIELD) score += p.getPassing() / 2;
        return score;
    }

    /** ค่าส่งของผู้รักษาประตูที่ถือว่าปานกลาง (เท่ากับค่านี้ = ไม่ช่วยไม่ฉุด) */
    static final int NEUTRAL_KEEPER_PASSING = 3;

    /** ผู้รักษาประตูที่จ่ายเก่งช่วยต่อบอลจากแดนหลังได้ (ส่วนต่างของ Passing จากค่ากลาง) */
    @Override
    public int keeperFit(Player keeper) {
        return keeper.getPassing() - NEUTRAL_KEEPER_PASSING;
    }
}
