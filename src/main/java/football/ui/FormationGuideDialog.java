package football.ui;

import football.model.*;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Tooltip;
import javafx.scene.control.Label;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.VBox;
import javafx.stage.Modality;
import javafx.stage.Stage;
import javafx.stage.Window;

import java.util.List;
import java.util.function.Supplier;

/**
 * หน้าต่างแนะนำฟอร์เมชัน: ตารางความถนัดของแต่ละฟอร์เมชันกับแต่ละแผน (🟢 ถนัด / 🟠 สมดุล / 🔴 ไม่ถนัด)
 * อ่านค่าจาก Formation.fitFor โดยตรง จึงตรงกับที่เกมใช้คำนวณเสมอ ไฮไลต์แผนและฟอร์เมชันที่เลือกอยู่
 */
final class FormationGuideDialog extends Stage {

    private static final double STRONG_FIT = 1.10;
    private static final double BALANCED_FIT = 0.995;
    private static final double VERY_POOR_FIT = 0.905;

    private static final List<Tactic> TACTICS = List.of(new CounterAttack(), new Possession(), new WidePlay());
    private static final List<Formation> FORMATIONS =
            List.of(new Formation442(), new Formation433(), new Formation343(), new Formation532());

    private static final String CURRENT_BG = "-fx-background-color: #fff3c4;";
    private static final String CELL_PAD = "-fx-padding: 4 12 4 12;";

    private FormationGuideDialog(Window owner, String currentFormation, String currentTactic) {
        initOwner(owner);
        initModality(Modality.WINDOW_MODAL);
        setTitle("Formation Guide");

        GridPane grid = new GridPane();
        grid.setHgap(2);
        grid.setVgap(2);
        grid.setAlignment(Pos.CENTER);

        grid.add(cell("", false), 0, 0);
        for (int c = 0; c < TACTICS.size(); c++) {
            String name = TACTICS.get(c).getName();
            grid.add(cell(name, name.equals(currentTactic)), c + 1, 0);
        }
        boolean anyVeryPoor = false;
        for (int r = 0; r < FORMATIONS.size(); r++) {
            Formation f = FORMATIONS.get(r);
            boolean rowCurrent = f.getName().equals(currentFormation);
            grid.add(cell(f.getName(), rowCurrent), 0, r + 1);
            for (int c = 0; c < TACTICS.size(); c++) {
                Tactic t = TACTICS.get(c);
                double fit = f.fitFor(t);
                boolean veryPoor = fit < VERY_POOR_FIT;
                anyVeryPoor |= veryPoor;
                boolean highlight = rowCurrent || t.getName().equals(currentTactic);
                grid.add(cell(symbol(fit) + (veryPoor ? " *" : ""), highlight), c + 1, r + 1);
            }
        }

        VBox legend = new VBox(3,
                new Label("🟢 ถนัด: เพิ่มโอกาสการบุก"),
                new Label("🟠 สมดุล: ไม่เพิ่มไม่ลดโอกาสการบุก"),
                new Label("🔴 ไม่ถนัด: ลดโอกาสการบุก"));
        if (anyVeryPoor) legend.getChildren().add(new Label("* ขัดกับแผนมาก ลดโอกาสการบุกมากกว่าปกติ"));

        Label current = new Label("แผนที่เลือกอยู่: " + (currentTactic == null ? "-" : currentTactic)
                + "   ฟอร์เมชัน: " + (currentFormation == null ? "-" : currentFormation));
        current.setStyle("-fx-text-fill: #555555;");

        Button close = new Button("Close");
        close.setDefaultButton(true);
        close.setOnAction(e -> close());

        VBox root = new VBox(12, grid, legend, current, close);
        root.setPadding(new Insets(16));
        root.setAlignment(Pos.CENTER);
        setScene(new Scene(root));
        setResizable(false);
    }

    private static String symbol(double fit) {
        if (fit >= STRONG_FIT) return "🟢";
        if (fit >= BALANCED_FIT) return "🟠";
        return "🔴";
    }

    private static Label cell(String text, boolean highlight) {
        Label l = new Label(text);
        l.setMaxWidth(Double.MAX_VALUE);
        l.setAlignment(Pos.CENTER);
        l.setMinWidth(90);
        l.setStyle(CELL_PAD + (highlight ? CURRENT_BG : ""));
        return l;
    }

    /** ปุ่ม ⓘ ที่เปิดหน้าต่างนี้ ค่าแผน/ฟอร์เมชันอ่านตอนกดเพื่อให้ตรงกับที่เลือกอยู่ล่าสุด */
    static Button infoButton(Supplier<Window> owner, Supplier<String> formation, Supplier<String> tactic) {
        Button b = new Button("ⓘ");
        b.setTooltip(new Tooltip("Formation guide"));
        b.setOnAction(e -> new FormationGuideDialog(owner.get(), formation.get(), tactic.get()).showAndWait());
        return b;
    }
}
