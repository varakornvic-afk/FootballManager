package football.logic;

import football.event.MatchEvent;
import java.util.List;

/**
 * สถิติของแมตช์ ได้แก่ จำนวนยิง จำนวนเซฟของผู้รักษาประตู ใบเหลือง ใบแดง และเปอร์เซ็นต์การครองบอล
 * คำนวณจากรายการเหตุการณ์ด้วยเมธอด calculate
 */
public class MatchStatistics {
    /**
     * โอกาสบุกสมมติที่ให้แต่ละทีมก่อนนับจริง (ใช้ถ่วงสูตร Possession ให้เข้าใกล้ 50% เมื่อเหตุการณ์น้อย)
     * เช่น โอกาสบุก 1:0 ได้ (1+3)/(1+6) = 57% แทนที่จะเป็น 100%
     */
    private static final int POSSESSION_PRIOR_ATTACKS = 3;

    private int homeShots = 0;
    private int awayShots = 0;
    private int homeSaves = 0;   // จำนวนที่ผู้รักษาประตูทีมเหย้าเซฟได้ (ลูกยิงของทีมเยือน)
    private int awaySaves = 0;
    private int homeYellowCards = 0;
    private int awayYellowCards = 0;
    private int homeRedCards = 0;
    private int awayRedCards = 0;
    private int homePossessionPercent = 50;
    private int awayPossessionPercent = 50;

    /** คำนวณสถิติทั้งหมดจากรายการเหตุการณ์ของแมตช์ */
    public static MatchStatistics calculate(List<MatchEvent> events) {
        MatchStatistics stats = new MatchStatistics();
        if (events == null || events.isEmpty()) {
            return stats;
        }

        int homeAttacks = 0;
        int awayAttacks = 0;

        for (MatchEvent ev : events) {
            String team = ev.getTeamName() != null ? ev.getTeamName() : "";
            boolean isHome = team.equalsIgnoreCase("Home");
            String desc = ev.getDescription() != null ? ev.getDescription() : "";
            MatchEvent.EventType type = ev.getEventType();

            // 1. นับโอกาสบุกและจำนวนการยิงทั้งหมด
            if (type == MatchEvent.EventType.GOAL ||
                    type == MatchEvent.EventType.SAVE ||
                    type == MatchEvent.EventType.PENALTY ||
                    desc.contains("creates a clear scoring chance") ||
                    desc.contains("builds up an attack")) {

                if (isHome) {
                    homeAttacks++;
                    stats.homeShots++;
                } else {
                    awayAttacks++;
                    stats.awayShots++;
                }
            }

            // 2. นับการเซฟของผู้รักษาประตู: ลูกยิงที่ถูกเซฟ (และจุดโทษที่ถูกเซฟ) เป็นของ GK ฝั่งตรงข้ามกับทีมที่ยิง
            boolean saved = type == MatchEvent.EventType.SAVE
                    || (type == MatchEvent.EventType.PENALTY && desc.toLowerCase().contains("saved"));
            if (saved) {
                if (isHome) {
                    stats.awaySaves++;
                } else {
                    stats.homeSaves++;
                }
            }

            // 3. นับใบเหลือง และ ใบแดง
            if (type == MatchEvent.EventType.YELLOW_CARD) {
                if (isHome) stats.homeYellowCards++; else stats.awayYellowCards++;
            } else if (type == MatchEvent.EventType.RED_CARD) {
                if (isHome) stats.homeRedCards++; else stats.awayRedCards++;
            }
        }

        // 4. คำนวณ % การครองบอลจากสัดส่วนโอกาสบุก โดยถ่วงด้วยค่ากลางทีมละ POSSESSION_PRIOR_ATTACKS
        //    (ไม่มีโอกาสบุกเลย = 50/50; เหตุการณ์น้อยจะไม่ได้ผลสุดโต่งอย่าง 100/0)
        int totalAttacks = homeAttacks + awayAttacks;
        stats.homePossessionPercent = (int) Math.round(
                100.0 * (homeAttacks + POSSESSION_PRIOR_ATTACKS) / (totalAttacks + 2 * POSSESSION_PRIOR_ATTACKS));
        stats.awayPossessionPercent = 100 - stats.homePossessionPercent;

        return stats;
    }

    // Getters
    public int getHomeShots() { return homeShots; }
    public int getAwayShots() { return awayShots; }
    public int getHomeSaves() { return homeSaves; }
    public int getAwaySaves() { return awaySaves; }
    public int getHomeYellowCards() { return homeYellowCards; }
    public int getAwayYellowCards() { return awayYellowCards; }
    public int getHomeRedCards() { return homeRedCards; }
    public int getAwayRedCards() { return awayRedCards; }
    public int getHomePossessionPercent() { return homePossessionPercent; }
    public int getAwayPossessionPercent() { return awayPossessionPercent; }
}