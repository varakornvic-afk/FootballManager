package football.model;

/**
 * แผนการเล่น (แทคติก) ของทีม ทุกแผนต้องบอกชื่อ คำอธิบาย และแผนที่ตัวเองชนะ
 * รวมถึงให้คะแนนความเหมาะของผู้เล่นกับแผน (fitScore)
 * เป็นอินเทอร์เฟซเพื่อให้ MatchEngine เรียกใช้ได้โดยไม่ต้องรู้ว่าเป็นแผนไหน
 */
public interface Tactic {
    String getName();

    String getDescription();

    /** true ถ้าแทคติกนี้ได้เปรียบเมื่อเจอกับ other */
    boolean beats(Tactic other);

    int fitScore(Player player);

    /**
     * คะแนนที่ผู้รักษาประตูช่วยแผนนี้ (หน่วยเป็น "แต้ม" บวก = ช่วย ลบ = ฉุด)
     * ค่าเริ่มต้นคือ 0 คือแผนส่วนใหญ่ไม่สนใจผู้รักษาประตู มีเฉพาะบางแผนที่ override
     */
    default int keeperFit(Player keeper) {
        return 0;
    }
}