package football.ui;

import java.util.List;

/**
 * ข้อความคู่มือเลือกตัวผู้เล่นตามแผนการเล่น (ใช้ในหน้าต่างที่เปิดจากปุ่ม ⓘ บนสนาม Lineup)
 * เขียนแบบย่อ ไม่ใส่ตัวเลข บอกแค่ว่าตำแหน่งไหนควรเลือกคนที่เก่งอะไร ตรงกับโบนัสที่ MatchEngine / TacticalEdge ใช้จริง
 * เป็นคลาสธรรมดาไม่พึ่ง JavaFX จึงทดสอบได้ตรง ๆ
 */
final class SelectionGuide {

    private static final String COUNTER = "Counter Attack";
    private static final String POSSESSION = "Possession";
    private static final String WIDE = "Wide Play";

    private static final List<String> COMMON = List.of(
            "ลงผู้เล่นตรงตำแหน่งหลัก (ป้ายเขียว) จะดีที่สุด",
            "แนวหลัง (FB และ CB) และกองกลางที่ยิงได้บ้าง (SHO พอใช้) ช่วยจบสกอร์ได้ทุกแผน",
            "GK: เซฟเก่ง (SAV สูง) ลดโอกาสเสียประตูได้ทุกแผน และถ้าวิ่งเร็วอ่านเกมเก่ง (PAC และ DEF) จะออกมากวาดบอลช่วยตอนเจอทีม Counter Attack (ถ้าอ่อนจะเสียเปรียบ)",
            "CB: เลือกตัวที่เก่งรับ (DEF สูง) กันคู่แข่งได้ดี และวิ่งเร็วหรือโหม่งดี (PAC, HD) จะสู้ ST ของคู่แข่งได้เปรียบ",
            "ค่าพลังบางตัวไม่มีผลกับบางตำแหน่ง (เช่น DEF ของ ST) เป็นลักษณะเฉพาะตัวของนักเตะ ให้ดูค่าที่ตำแหน่งนั้นใช้จริง");

    private SelectionGuide() {
    }

    /** คำอธิบายบุคลิกแผนสั้น ๆ (ภาษาไทย) เช่น "ยิงน้อยแต่โหด"; แผนที่ไม่รู้จักคืนสตริงว่าง */
    static String subtitle(String tactic) {
        if (COUNTER.equals(tactic)) return "ยิงน้อยแต่โหด";
        if (POSSESSION.equals(tactic)) return "คุมเกม บุกบ่อย";
        if (WIDE.equals(tactic)) return "เปิดริมเส้น";
        return "";
    }

    /** หัวข้อของคู่มือ เช่น "Counter Attack — ยิงน้อยแต่โหด"; แผนที่ไม่รู้จักคืนชื่อเดิม */
    static String title(String tactic) {
        String sub = subtitle(tactic);
        if (sub.isEmpty()) return tactic == null ? "-" : tactic;
        return tactic + " — " + sub;
    }

    /** คำแนะนำเฉพาะแผน; แผนที่ไม่รู้จักคืนรายการว่าง */
    static List<String> forTactic(String tactic) {
        if (COUNTER.equals(tactic)) {
            return List.of(
                    "ST และ MF: เลือกตัวที่วิ่งเร็ว (PAC สูง) ได้บุกบ่อยขึ้น และ ST ที่เร็วจบจังหวะสวนกลับได้ดีขึ้น (ต้องเป็นลูกยิงของ ST)",
                    "FB: เลือกตัวที่เก่งรับ (DEF สูง) หลังเหนียวจะลดโอกาสที่คู่แข่งยิงเข้า",
                    "ทีมนี้ยิงน้อยกว่าแผนอื่น คัดตัวเร็วให้ถูกจุดจึงจะได้เปรียบ");
        }
        if (POSSESSION.equals(tactic)) {
            return List.of(
                    "CB และ FB: เลือกตัวที่จ่ายบอลเก่ง (PAS สูง) เริ่มบอลจากหลังได้ดีและได้บุกบ่อยขึ้น (ถ้าจ่ายอ่อนจะเสียเปรียบ)",
                    "GK: จ่ายบอลเก่ง (PAS สูง) ช่วยเพิ่มได้อีก และถ้า GK กับแนวหลังจ่ายอ่อนทั้งคู่ จะเสียเปรียบซ้อนกัน",
                    "ST ที่จ่ายบอลได้พอใช้ (PAS พอใช้ขึ้นไป) คู่กับ FW ที่ยิงคม (SHO สูง) ได้บุกเพิ่ม (ใช้ได้ใน 4-3-3 และ 3-4-3 ที่มี FW)");
        }
        if (WIDE.equals(tactic)) {
            return List.of(
                    "MW และ FB: เลือกตัวที่จ่ายเก่ง (PAS สูง) จะเปิดบอลริมเส้นได้ดีและได้บุกบ่อยขึ้น (แบ็กที่จ่ายอ่อนจะเสียเปรียบ)",
                    "FW: เลือกตัวที่วิ่งเร็ว (PAC สูง ยิ่งเร็วมากยิ่งได้ผล) เบียดริมเส้นได้ดี",
                    "ST: เลือกตัวที่โหม่งเก่ง (HD สูง) ลูกโหม่งจากริมเส้นเข้าง่ายขึ้นมาก (แต่ถ้า CB ของคู่แข่งโหม่งเก่งจะลดผลนี้)");
        }
        return List.of();
    }

    /** คำแนะนำที่ใช้ได้กับทุกแผน */
    static List<String> common() {
        return COMMON;
    }
}
