package football.model;

/**
 * ตำแหน่งของผู้เล่น แต่ละตำแหน่งอยู่แถวหลัง กลาง หรือหน้า และอยู่ริมหรือกลาง
 * ใช้คำนวณระยะห่างเมื่อผู้เล่นลงผิดตำแหน่ง
 */
public enum Position {
    GOALKEEPER(0, false),
    CENTER_BACK(1, false),
    FULLBACK(1, true),
    MIDFIELD(2, false),
    MIDWING(2, true),
    STRIKER(3, false),
    FRONTWING(3, true);

    private final int line;     // 0 = GOALKEEPER, 1 = back, 2 = middle, 3 = front
    private final boolean wide; // true = ริม, false = กลาง

    Position(int line, boolean wide) {
        this.line = line;
        this.wide = wide;
    }

    /** true = ตำแหน่งริม (FULLBACK, MIDWING, FRONTWING) */
    public boolean isWide() {
        return wide;
    }

    /** ระยะห่าง = ต่างกันกี่แถว + (ต่างริม/กลางไหม 1 หรือ 0) GOALKEEPER เทียบได้กับ GOALKEEPER เท่านั้น */
    public int distanceTo(Position other) {
        if (this == GOALKEEPER || other == GOALKEEPER) {
            if (this == other) {
                return 0;
            }
            throw new IllegalArgumentException("GOALKEEPER cannot be compared with outfield positions");
        }
        return Math.abs(line - other.line) + (wide == other.wide ? 0 : 1);
    }
}