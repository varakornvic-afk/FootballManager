package football.logic;

import football.model.*;
import football.util.PlayerRepository;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * สร้าง TeamSetup ของทีมเหย้าจากตัวเลือกบนหน้าจัดทีม (ชื่อแผนและฟอร์เมชัน)
 * และสร้างทีมเยือนแบบสุ่ม
 */
public final class TeamSetupFactory {

    private TeamSetupFactory() {}

    /** แปลงชื่อแผนจาก ComboBox เป็นออบเจ็กต์ (ชื่อที่ไม่รู้จัก = Counter Attack) */
    public static Tactic tacticByName(String name) {
        if ("Possession".equals(name)) return new Possession();
        if ("Wide Play".equals(name)) return new WidePlay();
        return new CounterAttack();
    }

    /** แปลงชื่อฟอร์เมชันจาก ComboBox เป็นออบเจ็กต์ (ชื่อที่ไม่รู้จัก = 4-4-2) */
    public static Formation formationByName(String name) {
        if ("4-3-3".equals(name)) return new Formation433();
        if ("3-4-3".equals(name)) return new Formation343();
        if ("5-3-2".equals(name)) return new Formation532();
        return new Formation442();
    }

    /** สร้างทีมเหย้าจากชื่อ tactic / formation ที่เลือกใน ComboBox (ระบบจัดช่องให้อัตโนมัติ) */
    public static TeamSetup createHome(String selectedTactic, String selectedForm,
                                       List<Player> starters, List<Player> bench) {
        return TeamSetup.create(tacticByName(selectedTactic), formationByName(selectedForm),
                Stance.NORMAL, starters, bench);
    }

    /** สร้างทีมเหย้าจากช่องที่ผู้เล่นจัดเองบนหน้าสนาม (ช่อง -> ผู้เล่น) */
    public static TeamSetup createHome(String selectedTactic, String selectedForm,
                                       Map<Slot, Player> lineup, List<Player> bench) {
        return TeamSetup.createWithLineup(tacticByName(selectedTactic), formationByName(selectedForm),
                Stance.NORMAL, lineup, bench);
    }

    /**
     * สร้างทีมเยือนแบบสุ่ม: ผู้เล่นสุ่มจากทั้งไฟล์ ตัวจริงเลือกด้วยตรรกะเดียวกับปุ่ม Auto Select ของผู้เล่น
     * (TeamSetup.bestFitLineup: ตำแหน่งหลัก/สำรองเขียว ส้ม แดง ตามลำดับ ไม่ดูค่าพลัง) แผนและท่าทีสุ่ม
     * ฟอร์เมชันเริ่มที่ 4-4-2 เสมอ (AI ไปเปลี่ยนตอนพักครึ่งตามแผนของทีมเหย้า)
     */
    public static TeamSetup createRandomAway() {
        List<Player> all = PlayerRepository.loadPlayersFromCSV("players.csv");
        Collections.shuffle(all);

        Formation formation = new Formation442();
        Map<Slot, Player> lineup = TeamSetup.bestFitLineup(formation, all, new Random());
        if (lineup.size() != TeamSetup.LINEUP_SIZE) {
            throw new IllegalStateException("players.csv has too few players for a lineup");
        }

        // สำรอง 5 คน: สุ่มจากที่เหลือทั้งหมด (อาจมี GK สำรองหรือไม่ก็ได้)
        List<Player> rest = new ArrayList<>(all);
        rest.removeAll(lineup.values());
        Collections.shuffle(rest);
        List<Player> bench = new ArrayList<>(rest.subList(0, 5));

        Random rand = new Random();
        Tactic[] availableTactics = new Tactic[]{ new Possession(), new CounterAttack(), new WidePlay() };
        Stance[] availableStances = Stance.values();

        Tactic randomAwayTactic = availableTactics[rand.nextInt(availableTactics.length)];
        Stance randomAwayStance = availableStances[rand.nextInt(availableStances.length)];

        return TeamSetup.createWithLineup(randomAwayTactic, formation, randomAwayStance, lineup, bench);
    }
}
