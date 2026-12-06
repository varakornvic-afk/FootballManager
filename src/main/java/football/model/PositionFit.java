package football.model;

/**
 * ความเหมาะของผู้เล่นกับช่องที่ไปยืน และตัวคูณค่าพลังที่ใช้ในแมตช์
 * GOOD (สีเขียว) = ตำแหน่งหลักหรือตำแหน่งสำรองที่เล่นได้เต็มที่,
 * FAIR (สีส้ม) = เล่นได้แต่ไม่ถนัด, POOR (สีแดง) = ไม่ตรงตำแหน่งอย่างมาก
 */
public enum PositionFit {
    GOOD(1.00),
    FAIR(0.90),
    POOR(0.75);

    private final double factor;

    PositionFit(double factor) {
        this.factor = factor;
    }

    /** ตัวคูณค่าพลังเมื่อยืนช่องที่มีความเหมาะระดับนี้ */
    public double factor() {
        return factor;
    }
}
