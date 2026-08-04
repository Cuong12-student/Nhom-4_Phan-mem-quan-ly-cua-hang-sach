package qlchs.ui;

import javafx.scene.image.Image;
import qlchs.model.Book;

import java.net.URL;
import java.text.Normalizer;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Tải bìa sách offline và luôn có fallback cho sách mới.
 *
 * Artwork không chứa chữ; tên sách/tác giả được JavaFX phủ lên để bảo đảm
 * tiếng Việt luôn chính xác. Ảnh được decode ở kích thước vừa đủ nhằm giữ UI
 * mượt ngay cả khi carousel hiển thị nhiều bìa cùng lúc.
 */
public final class BookCoverService {

    private static final String COVER_ROOT = "/qlchs.fxml/assets/covers/";
    private static final String[] FALLBACKS = {
        "psychology.png", "crime.png", "alchemy.png", "scifi.png",
        "history.png", "fantasy.png", "finance.png", "art-mystery.png"
    };

    private static final Map<String, String> TITLE_RULES = new LinkedHashMap<>();
    private static final Map<String, Image> CACHE = new ConcurrentHashMap<>();

    static {
        TITLE_RULES.put("tam ly hoc toi pham", "crime.png");
        TITLE_RULES.put("toi ac va hinh phat", "crime.png");
        TITLE_RULES.put("mat ma da vinci", "art-mystery.png");
        TITLE_RULES.put("nha dau tu thong minh", "finance.png");
        TITLE_RULES.put("cha giau cha ngheo", "finance.png");
        TITLE_RULES.put("luoc su thoi gian", "scifi.png");
        TITLE_RULES.put("dune", "scifi.png");
        TITLE_RULES.put("sapiens", "history.png");
        TITLE_RULES.put("harry potter", "fantasy.png");
        TITLE_RULES.put("nha gia kim", "alchemy.png");
        TITLE_RULES.put("dac nhan tam", "psychology.png");
    }

    private BookCoverService() {
    }

    public static Image getCover(Book book) {
        String title = book == null ? "" : book.getBookName();
        String fileName = resolveFileName(title);
        return CACHE.computeIfAbsent(fileName, BookCoverService::loadCover);
    }

    public static String resolveFileName(String title) {
        String normalized = normalize(title);
        for (Map.Entry<String, String> entry : TITLE_RULES.entrySet()) {
            if (normalized.contains(entry.getKey())) {
                return entry.getValue();
            }
        }
        int index = Math.floorMod(normalized.hashCode(), FALLBACKS.length);
        return FALLBACKS[index];
    }

    private static Image loadCover(String fileName) {
        URL url = BookCoverService.class.getResource(COVER_ROOT + fileName);
        if (url == null) {
            throw new IllegalStateException("Không tìm thấy ảnh bìa: " + COVER_ROOT + fileName);
        }
        return new Image(url.toExternalForm(), 540, 810, true, true, false);
    }

    private static String normalize(String value) {
        if (value == null) return "";
        String text = Normalizer.normalize(value, Normalizer.Form.NFD)
                .replaceAll("\\p{M}+", "")
                .toLowerCase()
                .replace('đ', 'd');
        return text.replaceAll("[^a-z0-9]+", " ").trim();
    }
}
