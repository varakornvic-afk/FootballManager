package football.ui;

import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.stage.Modality;
import javafx.stage.Stage;
import javafx.stage.Window;

import java.util.List;
import java.util.function.Supplier;

/**
 * หน้าต่างคู่มือเลือกตัวผู้เล่นตามแผนที่เลือกอยู่ (เปิดจากปุ่ม ⓘ มุมขวาล่างของสนาม Lineup)
 * ข้อความมาจาก {@link SelectionGuide}
 */
final class SelectionGuideDialog extends Stage {

    private static final double WIDTH = 460;

    private SelectionGuideDialog(Window owner, String tactic) {
        initOwner(owner);
        initModality(Modality.WINDOW_MODAL);
        setTitle("Selection Guide");

        // ตัวหนาใช้เฉพาะชื่อแผนภาษาอังกฤษ: ฟอนต์ตัวหนาบน macOS วางสระ/วรรณยุกต์ไทยซ้อนกันจนอ่านไม่ออก
        Label name = new Label(tactic == null ? "-" : tactic);
        name.setStyle("-fx-font-size: 18px; -fx-font-weight: bold;");
        Label subtitle = new Label(SelectionGuide.subtitle(tactic));
        subtitle.setStyle("-fx-font-size: 15px; -fx-text-fill: #555555;");
        HBox title = new HBox(8, name, subtitle);
        title.setAlignment(Pos.BASELINE_LEFT);

        VBox tacticLines = lines(SelectionGuide.forTactic(tactic));

        Label commonTitle = new Label("ทุกแผน");
        commonTitle.setStyle("-fx-font-size: 15px; -fx-text-fill: #555555; -fx-padding: 6 0 0 0;");
        VBox commonLines = lines(SelectionGuide.common());

        Button close = new Button("Close");
        close.setDefaultButton(true);
        close.setOnAction(e -> close());

        VBox root = new VBox(8, title, tacticLines, commonTitle, commonLines, close);
        root.setPadding(new Insets(16));
        root.setAlignment(Pos.TOP_LEFT);
        root.setPrefWidth(WIDTH);
        VBox.setMargin(close, new Insets(8, 0, 0, 0));
        close.setMaxWidth(Double.MAX_VALUE);
        setScene(new Scene(root));
        setResizable(false);
    }

    private static VBox lines(List<String> texts) {
        VBox box = new VBox(5);
        for (String t : texts) {
            Label l = new Label("• " + t);
            l.setWrapText(true);
            l.setMaxWidth(WIDTH - 32);
            box.getChildren().add(l);
        }
        return box;
    }

    /** ปุ่ม ⓘ ที่เปิดคู่มือ แผนอ่านตอนกดเพื่อให้ตรงกับที่เลือกอยู่ล่าสุด */
    static Button infoButton(Supplier<Window> owner, Supplier<String> tactic) {
        Button b = new Button("ⓘ");
        b.setTooltip(new Tooltip("Selection guide"));
        b.setStyle("-fx-background-color: rgba(255,255,255,0.85); -fx-background-radius: 14;"
                + " -fx-min-width: 28; -fx-min-height: 28; -fx-padding: 0; -fx-font-weight: bold;");
        b.setOnAction(e -> new SelectionGuideDialog(owner.get(), tactic.get()).showAndWait());
        return b;
    }
}
