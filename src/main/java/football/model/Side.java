package football.model;

/** ฝั่งของช่องตำแหน่งในสนาม มองจากทีมตัวเอง (ซ้าย/ขวาของทีมที่บุกขึ้นไปข้างหน้า) */
public enum Side {
    LEFT, CENTER, RIGHT;

    /** ฝั่งที่เจอกันตรง ๆ เมื่อสองทีมหันหน้าเข้าหากัน (ซ้ายของเราชนขวาของเขา) */
    public Side opposite() {
        if (this == LEFT) return RIGHT;
        if (this == RIGHT) return LEFT;
        return CENTER;
    }
}
