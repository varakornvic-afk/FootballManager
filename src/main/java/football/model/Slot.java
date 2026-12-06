package football.model;

import java.util.Objects;

/**
 * ช่องหนึ่งช่องในแผนการเล่น ระบุตำแหน่ง (เช่น FULLBACK) และฝั่ง (ซ้าย/กลาง/ขวา)
 * number ใช้แยกช่องที่ซ้ำกัน เช่น CENTER_BACK คนที่ 1 และ 2 (ช่องริมมีช่องเดียวต่อฝั่ง จึงเป็น 0)
 * เปลี่ยนค่าไม่ได้ เทียบกันด้วยค่า
 */
public final class Slot {
    private final Position position;
    private final Side side;
    private final int number;

    public Slot(Position position, Side side, int number) {
        this.position = Objects.requireNonNull(position, "position");
        this.side = Objects.requireNonNull(side, "side");
        this.number = number;
    }

    public Position getPosition() { return position; }
    public Side getSide() { return side; }
    public int getNumber() { return number; }

    /** ชื่อย่อสำหรับแสดงผล เช่น GK, CB, FB-L, FW-R */
    public String label() {
        String base;
        switch (position) {
            case GOALKEEPER: base = "GK"; break;
            case CENTER_BACK: base = "CB"; break;
            case FULLBACK: base = "FB"; break;
            case MIDFIELD: base = "MF"; break;
            case MIDWING: base = "MW"; break;
            case STRIKER: base = "ST"; break;
            default: base = "FW"; break;
        }
        if (side == Side.LEFT) return base + "-L";
        if (side == Side.RIGHT) return base + "-R";
        return base;
    }

    @Override
    public boolean equals(Object o) {
        if (!(o instanceof Slot)) return false;
        Slot other = (Slot) o;
        return position == other.position && side == other.side && number == other.number;
    }

    @Override
    public int hashCode() {
        return Objects.hash(position, side, number);
    }

    @Override
    public String toString() {
        return label() + (side == Side.CENTER ? "#" + number : "");
    }
}
