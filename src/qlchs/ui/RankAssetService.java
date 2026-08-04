package qlchs.ui;

import javafx.scene.image.Image;

import java.net.URL;
import java.util.HashMap;
import java.util.Map;

/**
 * Nạp và cache bộ ảnh thần thú hạng thành viên.
 */
public final class RankAssetService {

    private static final Map<String, Image> CACHE = new HashMap<>();

    private RankAssetService() {
    }

    public static Image getImage(String rank) {
        String resource = resourceForRank(rank);
        return CACHE.computeIfAbsent(resource, RankAssetService::loadImage);
    }

    public static String beastName(String rank) {
        if (rank == null) return "Kim Quy";
        return switch (rank) {
            case "Bạc" -> "Bạch Hổ";
            case "Vàng" -> "Phượng Hoàng";
            case "Bạch Kim" -> "Thanh Long";
            case "Kim Cương" -> "Kỳ Lân";
            default -> "Kim Quy";
        };
    }

    private static String resourceForRank(String rank) {
        if (rank == null) return "/qlchs.fxml/assets/ranks/rank-kim-quy.png";
        return switch (rank) {
            case "Bạc" -> "/qlchs.fxml/assets/ranks/rank-bach-ho.png";
            case "Vàng" -> "/qlchs.fxml/assets/ranks/rank-phuong-hoang.png";
            case "Bạch Kim" -> "/qlchs.fxml/assets/ranks/rank-thanh-long.png";
            case "Kim Cương" -> "/qlchs.fxml/assets/ranks/rank-ky-lan.png";
            default -> "/qlchs.fxml/assets/ranks/rank-kim-quy.png";
        };
    }

    private static Image loadImage(String resource) {
        URL url = RankAssetService.class.getResource(resource);
        if (url == null) {
            throw new IllegalStateException(
                    "Không tìm thấy ảnh hạng thành viên: " + resource);
        }
        return new Image(url.toExternalForm(), true);
    }
}
