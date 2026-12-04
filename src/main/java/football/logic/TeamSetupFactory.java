package football.logic;

import football.model.*;
import football.util.PlayerRepository;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/**
 * สร้าง TeamSetup ของทีมเหย้าจากตัวเลือกบนหน้าจัดทีม (ชื่อแผนและฟอร์เมชัน)
 * และสร้างทีมเยือนแบบสุ่ม
 */
public final class TeamSetupFactory {

    private TeamSetupFactory() {}

    /** สร้างทีมเหย้าจากชื่อ tactic / formation ที่เลือกใน ComboBox */
    public static TeamSetup createHome(String selectedTactic, String selectedForm,
                                       List<Player> starters, List<Player> bench) {
        Tactic tactic;
        if ("Possession".equals(selectedTactic)) tactic = new Possession();
        else if ("Wide Play".equals(selectedTactic)) tactic = new WidePlay();
        else tactic = new CounterAttack();

        Formation form;
        if ("4-3-3".equals(selectedForm)) form = new Formation433();
        else if ("3-4-3".equals(selectedForm)) form = new Formation343();
        else if ("5-3-2".equals(selectedForm)) form = new Formation532();
        else form = new Formation442();

        return TeamSetup.create(tactic, form, Stance.NORMAL, starters, bench);
    }

    /**
     * สร้างทีมเยือนแบบสุ่ม: ผู้เล่นสุ่มจากทั้งไฟล์ แต่ตัวจริงเติมตามช่องตำแหน่งของ 4-4-2 (ไม่เลือกตามความเหมาะกับแผน), แผนและท่าทีสุ่ม
     * ฟอร์เมชันเริ่มที่ 4-4-2 เสมอ (AI ไปเปลี่ยนตอนพักครึ่งตามแผนของทีมเหย้า)
     */
    public static TeamSetup createRandomAway() {
        List<Player> all = PlayerRepository.loadPlayersFromCSV("players.csv");
        Collections.shuffle(all);

        // ตัวจริงต้องมี GK พอดี 1 คน จึงเลือก GK ก่อนแล้วค่อยสุ่มนักเตะสนามอีก 10 คน
        Player keeper = all.stream()
                .filter(p -> p.getPosition() == Position.GOALKEEPER)
                .findFirst()
                .orElseThrow(() -> new IllegalStateException("players.csv has no goalkeeper"));
        List<Player> others = new ArrayList<>(all);
        others.remove(keeper);

        // นักเตะสนาม 10 คน: เติมทีละช่องของ 4-4-2 ด้วยคนตำแหน่งตรงช่องที่สุ่มได้ก่อน (ไม่ดูความเหมาะกับแผน)
        // ช่องไหนไม่มีคนตำแหน่งตรงเหลือ ใช้คนที่เหลือคนถัดไปในลิสต์ที่สับแล้ว
        Formation formation = new Formation442();
        List<Player> outfield = new ArrayList<>();
        for (Player p : others) {
            if (p.getPosition() != Position.GOALKEEPER) outfield.add(p);
        }
        List<Player> starters = new ArrayList<>();
        starters.add(keeper);
        for (Position pos : Position.values()) {
            if (pos == Position.GOALKEEPER) continue;
            for (int i = 0; i < formation.getSlots().count(pos); i++) {
                Player match = null;
                for (Player p : outfield) {
                    if (p.getPosition() == pos) { match = p; break; }
                }
                if (match != null) {
                    starters.add(match);
                    outfield.remove(match);
                }
            }
        }
        while (starters.size() < TeamSetup.LINEUP_SIZE && !outfield.isEmpty()) {
            starters.add(outfield.remove(0));
        }
        // สำรอง 5 คน: สุ่มจากที่เหลือทั้งหมด (อาจมี GK สำรองหรือไม่ก็ได้)
        others.removeAll(starters);
        List<Player> bench = new ArrayList<>(others.subList(0, 5));

        Random rand = new Random();
        Tactic[] availableTactics = new Tactic[]{ new Possession(), new CounterAttack(), new WidePlay() };
        Stance[] availableStances = Stance.values();

        Tactic randomAwayTactic = availableTactics[rand.nextInt(availableTactics.length)];
        Stance randomAwayStance = availableStances[rand.nextInt(availableStances.length)];

        return TeamSetup.create(randomAwayTactic, formation, randomAwayStance, starters, bench);
    }
}
