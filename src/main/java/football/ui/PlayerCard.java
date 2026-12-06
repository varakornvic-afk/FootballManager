package football.ui;

import football.model.Player;
import football.util.CardStats;
import football.util.PlayerImageResolver;

import javafx.geometry.Pos;
import javafx.scene.control.Label;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

import java.util.HashMap;
import java.util.Map;

/**
 * การ์ดผู้เล่นหนึ่งใบ: รูปการ์ดเต็มใบ + แถบค่าพลัง 5 ช่องที่ขอบล่าง
 * (ผู้เล่นสนามแสดง Pac Pas Hd Sho Def ส่วน GK แสดง Sav แทน Sho)
 */
public class PlayerCard extends StackPane {
    /** อัตราส่วนสูง/กว้างของรูปการ์ด (210 x 234) */
    public static final double ASPECT = 234.0 / 210.0;

    private static final String BORDER_NORMAL = "-fx-border-color: rgba(255,255,255,0.6); -fx-border-width: 1;";
    private static final String BORDER_SELECTED = "-fx-border-color: #ffd700; -fx-border-width: 3;";
    private static final Map<String, Image> IMAGE_CACHE = new HashMap<>();

    private final Player player;

    public PlayerCard(Player player, double width) {
        this.player = player;
        double height = Math.round(width * ASPECT);
        setPrefSize(width, height);
        setMinSize(width, height);
        setMaxSize(width, height);

        ImageView picture = new ImageView(imageFor(player, width, height));
        picture.setFitWidth(width);
        picture.setFitHeight(height);

        HBox strip = new HBox();
        strip.setAlignment(Pos.CENTER);
        strip.setMaxHeight(javafx.scene.layout.Region.USE_PREF_SIZE);
        strip.setStyle("-fx-background-color: rgba(0,0,0,0.68);");
        String[] labels = CardStats.labels(player);
        int[] values = CardStats.values(player);
        for (int i = 0; i < CardStats.COUNT; i++) {
            Label label = new Label(labels[i]);
            label.setStyle("-fx-text-fill: #cfd8dc; -fx-font-size: 8px;");
            Label value = new Label(String.valueOf(values[i]));
            value.setStyle("-fx-text-fill: white; -fx-font-size: 13px; -fx-font-weight: bold;");
            VBox cell = new VBox(0, label, value);
            cell.setAlignment(Pos.CENTER);
            HBox.setHgrow(cell, Priority.ALWAYS);
            cell.setMaxWidth(Double.MAX_VALUE);
            strip.getChildren().add(cell);
        }

        getChildren().addAll(picture, strip);
        StackPane.setAlignment(strip, Pos.BOTTOM_CENTER);

        javafx.scene.control.Tooltip.install(this,
                new javafx.scene.control.Tooltip(CardStats.positionTip(player)));

        setSelected(false);
    }

    public Player getPlayer() {
        return player;
    }

    /** ไฮไลต์กรอบทองเมื่อถูกเลือก */
    public void setSelected(boolean selected) {
        setStyle(selected ? BORDER_SELECTED : BORDER_NORMAL);
    }

    private static Image imageFor(Player player, double width, double height) {
        String path = PlayerImageResolver.getPlayerImagePath(player.getName());
        String key = path + "@" + (int) width;
        Image image = IMAGE_CACHE.get(key);
        if (image == null) {
            image = new Image(PlayerCard.class.getResource(path).toExternalForm(),
                    width * 2, height * 2, false, true);
            IMAGE_CACHE.put(key, image);
        }
        return image;
    }
}
