package football.util;

import football.model.Player;
import football.model.Position;
import football.model.PositionFit;

/**
 * ค่าพลัง 5 ช่องที่แสดงบนการ์ดผู้เล่น: ผู้เล่นสนามแสดง Pac Pas Hd Sho Def
 * ผู้รักษาประตูแสดง Pac Pas Hd Def Sav (Sav แทน Sho)
 */
public final class CardStats {
    public static final int COUNT = 5;

    private CardStats() {}

    public static String[] labels(Player p) {
        return p.getPosition() == Position.GOALKEEPER
                ? new String[]{"PAC", "PAS", "HD", "DEF", "SAV"}
                : new String[]{"PAC", "PAS", "HD", "SHO", "DEF"};
    }

    public static int[] values(Player p) {
        return p.getPosition() == Position.GOALKEEPER
                ? new int[]{p.getPace(), p.getPassing(), p.getHeading(), p.getDefense(), p.getSaving()}
                : new int[]{p.getPace(), p.getPassing(), p.getHeading(), p.getShoot(), p.getDefense()};
    }

    /** ชื่อย่อตำแหน่งสำหรับ tooltip */
    public static String abbreviation(Position pos) {
        switch (pos) {
            case GOALKEEPER: return "GK";
            case CENTER_BACK: return "CB";
            case FULLBACK: return "FB";
            case MIDFIELD: return "MF";
            case MIDWING: return "MW";
            case STRIKER: return "ST";
            default: return "FW";
        }
    }

    /**
     * ข้อความ tooltip ของการ์ด (ไม่มีชื่อนักเตะ): "Preferred" = ตำแหน่งหลักกับตำแหน่งสำรองสีเขียว,
     * "Secondary" = ตำแหน่งสำรองสีส้ม (ขึ้นเฉพาะคนที่มี)
     */
    public static String positionTip(Player p) {
        StringBuilder preferred = new StringBuilder(abbreviation(p.getPosition()));
        StringBuilder secondary = new StringBuilder();
        for (Position pos : Position.values()) {
            PositionFit fit = p.getAlternatives().get(pos);
            if (fit == PositionFit.GOOD) preferred.append(", ").append(abbreviation(pos));
            else if (fit == PositionFit.FAIR) {
                if (secondary.length() > 0) secondary.append(", ");
                secondary.append(abbreviation(pos));
            }
        }
        String tip = "Preferred: " + preferred;
        if (secondary.length() > 0) tip += "\nSecondary: " + secondary;
        return tip;
    }
}
