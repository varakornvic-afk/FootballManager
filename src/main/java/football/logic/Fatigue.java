package football.logic;

import football.model.Player;
import football.model.Position;
import football.model.TeamSetup;

/**
 * ผลของความล้า (Stamina) ต่อการเล่น: ยิ่ง Stamina ต่ำเมื่อเทียบกับค่าเต็มของตัวเอง ยิ่งเล่นแย่ลง
 * ตัวคูณอยู่ระหว่าง MIN_FACTOR (หมดแรง; GK ใช้ GOALKEEPER_MIN_FACTOR) ถึง 1.0 (เต็ม) ผู้รักษาประตูเหนื่อยจากการเซฟ (GoalKeeper.onSaveInGame) และใช้ตัวคูณนี้กับ Saving ของตัวเอง
 */
public final class Fatigue {
    public static final double MIN_FACTOR = 0.7;
    /** ผู้รักษาประตูเหนื่อยทุกเซฟ จึงกำหนดค่าต่ำสุดไว้สูงกว่าผู้เล่นสนาม (ลดได้สูงสุด 15%) */
    public static final double GOALKEEPER_MIN_FACTOR = 0.85;

    private Fatigue() { }

    /** ตัวคูณความล้าของผู้เล่นหนึ่งคน (1.0 = สดเต็มที่) */
    public static double factor(Player player) {
        if (player.getMaxStamina() <= 0) return 1.0;
        double ratio = (double) player.getStamina() / player.getMaxStamina();
        ratio = Math.max(0.0, Math.min(1.0, ratio));
        double min = player.getPosition() == Position.GOALKEEPER ? GOALKEEPER_MIN_FACTOR : MIN_FACTOR;
        return min + (1.0 - min) * ratio;
    }

    /** ตัวคูณเฉลี่ยของผู้เล่นสนามที่อยู่ในสนาม (ไม่นับ GK เพราะ GK มีผลผ่าน Saving); ไม่มีผู้เล่นสนามเลยคืน 1.0 */
    public static double averageFactor(TeamSetup team) {
        double total = 0;
        int count = 0;
        for (Player p : team.getStarters()) {
            if (p.getPosition() == Position.GOALKEEPER) continue;
            total += factor(p);
            count++;
        }
        return count == 0 ? 1.0 : total / count;
    }
}