package football.model;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

public class GoalKeeperTest {
    private GoalKeeper gk;

    @BeforeEach
    public void setUp() {
        // ผลรวมค่าพลัง: pace=3, passing=3, heading=3, stamina=4, shoot=3, defense=4, saving=4 (รวม 24)
        gk = new GoalKeeper("Check", 3, 3, 3, 4, 3, 4, 4);
    }

    @Test
    @DisplayName("Stamina ของ GK ต้องยังไม่ลดหากเซฟยังไม่ครบตามกำหนด")
    public void testSaveLessThanThreeTimesDoesNotReduceStamina() {
        int initialStamina = gk.getStamina();

        for (int i = 1; i < gk.savesPerStamina(); i++) {
            gk.onSaveInGame();
            assertEquals(initialStamina, gk.getStamina(), "Stamina ยังไม่ควรลดเมื่อเซฟครั้งที่ " + i);
        }
    }

    @Test
    @DisplayName("Stamina ของ GK ต้องลดลง 1 หน่วย เมื่อเซฟครบตามกำหนด และรีเซ็ต saveCount")
    public void testSaveThreeTimesReducesStaminaAndResetsCount() {
        int initialStamina = gk.getStamina();

        for (int i = 0; i < gk.savesPerStamina(); i++) {
            gk.onSaveInGame(); // ครั้งสุดท้าย -> หัก Stamina และรีเซ็ตตัวนับ
        }
        assertEquals(initialStamina - 1, gk.getStamina(), "Stamina ควรลดลง 1 หน่วยหลังเซฟครบตามกำหนด");

        for (int i = 0; i < gk.savesPerStamina(); i++) {
            gk.onSaveInGame();
        }
        assertEquals(initialStamina - 2, gk.getStamina(), "ตัวนับต้องรีเซ็ตแล้วนับใหม่");
    }

    @Test
    @DisplayName("Stamina ของ GK ต้องไม่ลดลงจนติดลบ")
    public void testStaminaDoesNotGoBelowZero() {
        // เซฟ 30 ครั้ง (เท่ากับตัด Stamina 10 ครั้ง) เพื่อทดสอบขอบเขตล่างสุด
        for (int i = 0; i < 30; i++) {
            gk.onSaveInGame();
        }

        assertTrue(gk.getStamina() >= 0, "Stamina ต้องไม่น้อยกว่า 0");
    }

    @Test
    @DisplayName("GK ที่ Stamina สูงเหนื่อยช้ากว่า (3 → ทุก 1 เซฟ, 4 → ทุก 2, 5 → ทุก 3)")
    public void testHigherStaminaTiresSlower() {
        GoalKeeper low = new GoalKeeper("L", 2, 3, 2, 3, 1, 5, 8);   // stamina 3
        GoalKeeper mid = new GoalKeeper("M", 2, 3, 2, 4, 1, 4, 8);   // stamina 4
        GoalKeeper high = new GoalKeeper("H", 2, 3, 2, 5, 1, 3, 8);  // stamina 5

        assertEquals(1, low.savesPerStamina());
        assertEquals(2, mid.savesPerStamina());
        assertEquals(3, high.savesPerStamina());

        high.onSaveInGame();
        high.onSaveInGame();
        assertEquals(5, high.getStamina(), "stamina 5 เซฟ 2 ครั้งยังไม่ลด");
        low.onSaveInGame();
        assertEquals(2, low.getStamina(), "stamina 3 ลดตั้งแต่เซฟแรก");
    }

    @Test
    @DisplayName("toString ของ GK ต้องแสดงค่า Sav (ไม่มี Sho) ส่วนผู้เล่นสนามแสดง Sho (ไม่มี Sav)")
    public void testToStringShowsSavingOnlyForGoalkeeper() {
        String gkText = gk.toString();
        assertTrue(gkText.contains("Sav:4"), gkText);
        assertFalse(gkText.contains("Sho:"), gkText);

        Player field = new Player("Messy", Position.FRONTWING, 3, 3, 3, 4, 6, 5);
        String fieldText = field.toString();
        assertTrue(fieldText.contains("Sho:"), fieldText);
        assertFalse(fieldText.contains("Sav:"), fieldText);
    }
}
