package football.model;

/**
 * ผู้รักษาประตู สืบทอดจาก Player และมีค่า saving เพิ่ม
 * นับจำนวนเซฟในเกม ทุก savesPerStamina() ครั้งจะลด stamina ลง 1 หน่วย
 * (GK ที่ stamina สูงเหนื่อยช้ากว่า)
 * (Stamina ที่ลดลงทำให้ Saving ใช้ได้น้อยลง ดู Fatigue)
 */
public class GoalKeeper extends Player {
    /** จำนวนเซฟขั้นต่ำที่ทำให้ Stamina ลด 1 หน่วย (GK ที่ Stamina ต่ำสุดเหนื่อยทุกเซฟ) */
    public static final int MIN_SAVES_PER_STAMINA = 1;
    /** Stamina ที่ต้องมีเกินค่านี้ถึงจะเหนื่อยช้าลง: ทุก 1 แต้มที่เกิน = ต้องเซฟเพิ่มอีก 1 ครั้งต่อการลด 1 หน่วย */
    public static final int STAMINA_FOR_FASTEST_TIRING = 2;

    private int saveCount = 0; // ตัวแปรนับจำนวนเซฟในเกม

    public GoalKeeper(String name, int pace, int passing, int heading,
                      int stamina, int shoot, int defense, int saving) {
        super(name, Position.GOALKEEPER, pace, passing, heading, stamina, shoot, defense,
                checkSaving(saving));
    }

    private static int checkSaving(int saving) {
        checkRange("saving", saving);
        return saving;
    }

    /** ดึงค่า saving จากคลาสแม่ (Player) โดยตรง */
    @Override
    public int getSaving() {
        return super.getSaving();
    }

    /** จำนวนเซฟที่ทำให้ Stamina ลด 1 หน่วย: ยิ่ง Stamina เต็มสูงยิ่งมาก (3 → ทุก 1 เซฟ, 4 → ทุก 2, 5 → ทุก 3) */
    public int savesPerStamina() {
        return Math.max(MIN_SAVES_PER_STAMINA, getMaxStamina() - STAMINA_FOR_FASTEST_TIRING);
    }

    /** เมื่อทำการเซฟในเกม ครบ savesPerStamina() ครั้งจะลด Stamina 1 หน่วย */
    public void onSaveInGame() {
        saveCount++;
        if (saveCount >= savesPerStamina()) {
            this.setStamina(Math.max(0, this.getStamina() - 1));
            saveCount = 0; // รีเซ็ตตัวนับ
        }
    }
}