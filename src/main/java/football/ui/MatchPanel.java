package football.ui;

import javafx.beans.binding.Bindings;
import javafx.beans.property.DoubleProperty;
import javafx.beans.property.SimpleDoubleProperty;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.layout.Background;
import javafx.scene.layout.BackgroundFill;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.CornerRadii;
import javafx.scene.layout.HBox;
import javafx.scene.layout.StackPane;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;
import javafx.scene.text.Text;
import javafx.scene.text.TextAlignment;
import javafx.scene.text.TextFlow;

/**
 * หน้าแมตช์ แสดงสกอร์ นาที และ log เหตุการณ์ พร้อมปุ่ม Play Match และ Back to Menu
 */
public class MatchPanel extends BorderPane {
    private static final String PREMATCH_BACKGROUND_PATH = "/image/prematch_bg.png";
    private static final String MATCH_BACKGROUND_PATH = "/image/match_bg.png";
    private static final int PREMATCH_OVERLAY_ALPHA = 0;   // ก่อนเริ่ม: ไม่มีแผ่นดำ (ภาพสว่างเต็มสี)
    private static final int MATCH_OVERLAY_ALPHA = 0;      // ระหว่างแข่ง: ไม่มีแผ่นดำ ใช้สีภาพเดิม (ความอ่านง่ายมาจากแผ่นขาวโปร่งแสงหลัง log)
    private static final double LOG_PANEL_ALPHA = 0.72;    // ความทึบของแผ่นขาวหลังข้อความ (0-1)
    // แผ่นขาวและตัวอักษรขยายตามความกว้างหน้าจอเกม (ล็อกขั้นต่ำ/สูงสุด)
    private static final double LOG_PANEL_WIDTH_RATIO = 0.40;
    private static final double LOG_PANEL_MIN_WIDTH = 420;
    private static final double LOG_PANEL_MAX_WIDTH = 800;
    private static final double LOG_FONT_WIDTH_DIVISOR = 70;
    private static final double LOG_FONT_MIN = 15;
    private static final double LOG_FONT_MAX = 24;

    private final BorderPane scorePanel;
    private final TextFlow matchLogArea = new TextFlow();
    private final Label scoreBoardLabel;
    private final Label matchTimeLabel;
    private final ImageBackgroundPanel logBackground;
    private final Color logTextColor;
    private final DoubleProperty logFontSize = new SimpleDoubleProperty(LOG_FONT_MIN);

    public MatchPanel(Runnable onPlay, Runnable onBack) {
        scorePanel = new BorderPane();
        scorePanel.setBackground(new Background(new BackgroundFill(Color.rgb(25, 35, 45), CornerRadii.EMPTY, Insets.EMPTY)));
        scorePanel.setPadding(new Insets(12, 20, 12, 20));

        scoreBoardLabel = new Label("HOME  0 - 0  AWAY");
        scoreBoardLabel.setFont(Font.font("Segoe UI", FontWeight.BOLD, 22));
        scoreBoardLabel.setTextFill(Color.WHITE);
        scoreBoardLabel.setMaxWidth(Double.MAX_VALUE);
        scoreBoardLabel.setAlignment(Pos.CENTER);

        matchTimeLabel = new Label("⏱️ 0'");
        matchTimeLabel.setFont(Font.font("Segoe UI", FontWeight.BOLD, 16));
        matchTimeLabel.setTextFill(Color.rgb(255, 215, 0));

        scorePanel.setCenter(scoreBoardLabel);
        scorePanel.setRight(matchTimeLabel);
        setTop(scorePanel);
        setScoreBarVisible(false); // ก่อนเริ่มแข่งยังไม่แสดงแถบสกอร์/เวลา

        // ช่อง log เหตุการณ์ พร้อมภาพพื้นหลัง (ถ้าหาไฟล์ภาพไม่เจอ ใช้พื้นขาว + ตัวหนังสือดำแบบเดิม)
        // เริ่มด้วยภาพระหว่างแข่งเพื่อเช็คว่ามีไฟล์ภาพ แล้วค่อยสลับเป็นภาพก่อนเริ่ม (ถ้าไม่มีไฟล์ ก็ใช้ภาพแข่งไปก่อน)
        logBackground = new ImageBackgroundPanel(MATCH_BACKGROUND_PATH, MATCH_OVERLAY_ALPHA);
        boolean hasBackground = logBackground.hasImage();
        logTextColor = Color.BLACK; // ตัวหนังสือดำบนแผ่นขาวโปร่งแสง
        showPreMatchBackground();

        matchLogArea.setTextAlignment(TextAlignment.CENTER);
        // ยังไม่มีข้อความ ไม่ต้องแสดงแผ่นขาวทับภาพ
        matchLogArea.visibleProperty().bind(Bindings.isNotEmpty(matchLogArea.getChildren()));
        StackPane logHolder = new StackPane(matchLogArea);
        logHolder.setAlignment(Pos.TOP_CENTER);
        logHolder.setPadding(new Insets(8));

        ScrollPane logScroll = new ScrollPane(logHolder);
        logScroll.setFitToWidth(true);

        // ขนาดตัวอักษร ความกว้างและขอบมนของแผ่นขาว ตามความกว้างของหน้าจอเกม
        logFontSize.bind(Bindings.createDoubleBinding(
                () -> clamp(logScroll.getWidth() / LOG_FONT_WIDTH_DIVISOR, LOG_FONT_MIN, LOG_FONT_MAX),
                logScroll.widthProperty()));
        matchLogArea.maxWidthProperty().bind(Bindings.createDoubleBinding(
                () -> clamp(logScroll.getWidth() * LOG_PANEL_WIDTH_RATIO, LOG_PANEL_MIN_WIDTH, LOG_PANEL_MAX_WIDTH),
                logScroll.widthProperty()));
        matchLogArea.paddingProperty().bind(Bindings.createObjectBinding(
                () -> new Insets(logFontSize.get() * 0.7, logFontSize.get(), logFontSize.get() * 0.7, logFontSize.get()),
                logFontSize));
        matchLogArea.backgroundProperty().bind(Bindings.createObjectBinding(
                () -> new Background(new BackgroundFill(Color.rgb(255, 255, 255, LOG_PANEL_ALPHA),
                        new CornerRadii(logFontSize.get() * 0.7), Insets.EMPTY)),
                logFontSize));
        if (hasBackground) {
            logScroll.setStyle("-fx-background: transparent; -fx-background-color: transparent;");
        } else {
            logScroll.setStyle("-fx-background: white; -fx-background-color: white;");
        }
        // เลื่อนลงล่างสุดอัตโนมัติเมื่อมีข้อความใหม่
        matchLogArea.heightProperty().addListener((obs, oldH, newH) -> logScroll.setVvalue(1.0));

        logBackground.getContent().setCenter(logScroll);
        setCenter(logBackground);

        Button simButton = new Button("Play Match");
        Button backButton = new Button("Back to Menu");
        HBox controlPanel = new HBox(10, simButton, backButton, new SoundToggleButton());
        controlPanel.setAlignment(Pos.CENTER);
        controlPanel.setPadding(new Insets(10));
        setBottom(controlPanel);

        simButton.setOnAction(e -> onPlay.run());
        backButton.setOnAction(e -> onBack.run());
    }

    private static double clamp(double v, double min, double max) {
        return Math.max(min, Math.min(max, v));
    }

    /** ล้างข้อความใน log ของแมตช์ */
    public void clearLog() {
        matchLogArea.getChildren().clear();
    }

    /** ภาพก่อนกด Play Match (log ว่าง จึงแสดงภาพชัดขึ้น) */
    public void showPreMatchBackground() {
        logBackground.setImage(PREMATCH_BACKGROUND_PATH, PREMATCH_OVERLAY_ALPHA, true); // เต็มใบ ไม่ตัดขอบ (ขอบเติมด้วยภาพเบลอ)
    }

    /** ภาพระหว่างแข่ง (สีภาพเดิม ไม่มีแผ่นดำ) */
    public void showMatchBackground() {
        logBackground.setImage(MATCH_BACKGROUND_PATH, MATCH_OVERLAY_ALPHA);
    }

    /** กลับสู่สภาพก่อนเริ่มแข่ง: ล้าง log, รีเซ็ตสกอร์ และใช้ภาพก่อนเริ่ม */
    public void resetToPreMatch() {
        clearLog();
        updateScoreBoard(0, 0, 0);
        setScoreBarVisible(false); // ก่อนเตะยังไม่แสดงแถบสกอร์/เวลา
        showPreMatchBackground();
    }

    /** อัปเดตสกอร์และนาทีบนแถบด้านบน */
    public void updateScoreBoard(int homeGoals, int awayGoals, int minute) {
        scoreBoardLabel.setText(String.format("HOME  %d - %d  AWAY", homeGoals, awayGoals));
        matchTimeLabel.setText(String.format("⏱️ %d'", minute));
        setScoreBarVisible(true);
    }

    /** แสดง/ซ่อนแถบสกอร์ด้านบน (ซ่อนแล้วไม่กินที่ ภาพพื้นหลังจะขยายเต็มด้านบน) */
    private void setScoreBarVisible(boolean visible) {
        scorePanel.setVisible(visible);
        scorePanel.setManaged(visible);
    }

    /** เพิ่มข้อความหนึ่งบรรทัดลงใน log ของแมตช์ */
    public void appendColoredLog(String text) {
        // แยกอีโมจิกับตัวอักษรเป็นคนละ Text (Text เดียวที่ปนกันอาจทำให้ตัวอักษรหายบน macOS)
        for (EmojiText.Segment seg : EmojiText.split(text)) {
            Text part = new Text(seg.text);
            part.setFill(logTextColor);
            String family = seg.emoji ? "Apple Color Emoji" : "Segoe UI";
            part.fontProperty().bind(Bindings.createObjectBinding(() -> Font.font(family, logFontSize.get()), logFontSize));
            matchLogArea.getChildren().add(part);
        }
        matchLogArea.getChildren().add(new Text("\n"));
    }
}