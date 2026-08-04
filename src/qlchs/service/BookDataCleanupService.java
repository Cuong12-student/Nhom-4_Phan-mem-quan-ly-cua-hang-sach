package qlchs.service;

import qlchs.dao.DBConnect;

import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.text.Normalizer;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Hợp nhất các bản ghi sách trùng tên + tác giả trong một transaction.
 *
 * Trước khi xóa, toàn bộ bảng book được sao lưu một lần vào
 * book_dedup_backup. Các khóa tham chiếu trong thư viện, đơn hàng và lịch sử
 * xem được chuyển sang bản sách đầy đủ nhất.
 */
public final class BookDataCleanupService {

    private static final String BACKUP_TABLE = "book_dedup_backup";

    private BookDataCleanupService() {
    }

    public static int cleanupExactDuplicates() {
        try (Connection conn = DBConnect.getConnection()) {
            createBackup(conn);

            boolean previousAutoCommit = conn.getAutoCommit();
            conn.setAutoCommit(false);
            try {
                List<BookRow> allBooks = loadBooks(conn);
                Map<String, List<BookRow>> groups = new LinkedHashMap<>();
                for (BookRow row : allBooks) {
                    groups.computeIfAbsent(normalize(row.name) + "|" + normalize(row.author),
                            ignored -> new ArrayList<>()).add(row);
                }

                int removed = 0;
                for (List<BookRow> duplicates : groups.values()) {
                    if (duplicates.size() < 2) continue;
                    BookRow canonical = chooseCanonical(duplicates);
                    preserveHighestInventory(conn, canonical, duplicates);
                    for (BookRow duplicate : duplicates) {
                        if (duplicate.id == canonical.id) continue;
                        remapReferences(conn, duplicate.id, canonical.id);
                        deleteBook(conn, duplicate.id);
                        removed++;
                    }
                }

                consolidateLibraryRows(conn);
                conn.commit();
                conn.setAutoCommit(previousAutoCommit);
                return removed;
            } catch (Exception ex) {
                conn.rollback();
                conn.setAutoCommit(previousAutoCommit);
                throw ex;
            }
        } catch (Exception ex) {
            System.err.println("Không thể hợp nhất sách trùng: " + ex.getMessage());
            ex.printStackTrace();
            return 0;
        }
    }

    private static void createBackup(Connection conn) throws SQLException {
        try (Statement stmt = conn.createStatement()) {
            stmt.execute("CREATE TABLE IF NOT EXISTS " + BACKUP_TABLE + " LIKE book");
            stmt.execute("INSERT IGNORE INTO " + BACKUP_TABLE + " SELECT * FROM book");
        }
    }

    private static List<BookRow> loadBooks(Connection conn) throws SQLException {
        List<BookRow> rows = new ArrayList<>();
        String sql = "SELECT bookID, bookName, author, quantity, readLink, linkStatus "
                + "FROM book ORDER BY bookID";
        try (PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                rows.add(new BookRow(
                        rs.getInt("bookID"),
                        rs.getString("bookName"),
                        rs.getString("author"),
                        rs.getInt("quantity"),
                        rs.getString("readLink"),
                        rs.getString("linkStatus")
                ));
            }
        }
        return rows;
    }

    private static BookRow chooseCanonical(List<BookRow> rows) {
        return rows.stream()
                .max(Comparator
                        .comparingInt((BookRow row) -> hasUsableLink(row.readLink) ? 1 : 0)
                        .thenComparingInt(row -> "OK".equalsIgnoreCase(row.linkStatus) ? 1 : 0)
                        .thenComparingInt(row -> row.id))
                .orElseThrow();
    }

    private static boolean hasUsableLink(String link) {
        if (link == null || link.isBlank()) return false;
        String normalized = normalize(link);
        return !normalized.contains("dang cap nhat link");
    }

    private static void preserveHighestInventory(Connection conn, BookRow canonical,
                                                 List<BookRow> duplicates)
            throws SQLException {
        int highestQuantity = duplicates.stream()
                .mapToInt(row -> row.quantity)
                .max()
                .orElse(canonical.quantity);
        if (highestQuantity == canonical.quantity) return;
        try (PreparedStatement ps = conn.prepareStatement(
                "UPDATE book SET quantity = ? WHERE bookID = ?")) {
            ps.setInt(1, highestQuantity);
            ps.setInt(2, canonical.id);
            ps.executeUpdate();
        }
    }

    private static void remapReferences(Connection conn, int oldBookId, int canonicalBookId)
            throws SQLException {
        if (tableExists(conn, "mylibrary")) {
            updateBookReference(conn, "mylibrary", oldBookId, canonicalBookId);
        }
        if (tableExists(conn, "orderdetails")) {
            updateBookReference(conn, "orderdetails", oldBookId, canonicalBookId);
        }
        if (tableExists(conn, "bookviewhistory")) {
            updateBookReference(conn, "bookviewhistory", oldBookId, canonicalBookId);
        }
    }

    private static void updateBookReference(Connection conn, String table,
                                            int oldBookId, int canonicalBookId)
            throws SQLException {
        String sql = "UPDATE " + table + " SET bookID = ? WHERE bookID = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, canonicalBookId);
            ps.setInt(2, oldBookId);
            ps.executeUpdate();
        }
    }

    private static void deleteBook(Connection conn, int bookId) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement("DELETE FROM book WHERE bookID = ?")) {
            ps.setInt(1, bookId);
            ps.executeUpdate();
        }
    }

    private static void consolidateLibraryRows(Connection conn) throws SQLException {
        if (!tableExists(conn, "mylibrary")) return;

        Map<String, List<LibraryRow>> groups = new LinkedHashMap<>();
        String sql = "SELECT id, customerID, bookID, status, expiryDate, unlockDate "
                + "FROM mylibrary ORDER BY id";
        try (PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                LibraryRow row = new LibraryRow(
                        rs.getInt("id"),
                        rs.getInt("customerID"),
                        rs.getInt("bookID"),
                        rs.getString("status"),
                        rs.getTimestamp("expiryDate"),
                        rs.getTimestamp("unlockDate")
                );
                groups.computeIfAbsent(row.customerId + "|" + row.bookId,
                        ignored -> new ArrayList<>()).add(row);
            }
        }

        try (PreparedStatement delete = conn.prepareStatement(
                "DELETE FROM mylibrary WHERE id = ?")) {
            for (List<LibraryRow> rows : groups.values()) {
                if (rows.size() < 2) continue;
                LibraryRow keep = chooseLibraryRow(rows);
                for (LibraryRow row : rows) {
                    if (row.id == keep.id) continue;
                    delete.setInt(1, row.id);
                    delete.addBatch();
                }
            }
            delete.executeBatch();
        }
    }

    private static LibraryRow chooseLibraryRow(List<LibraryRow> rows) {
        return rows.stream()
                .max(Comparator
                        .comparingInt(BookDataCleanupService::libraryPriority)
                        .thenComparingLong(row -> row.unlockDate == null
                                ? Long.MIN_VALUE : row.unlockDate.getTime())
                        .thenComparingInt(row -> row.id))
                .orElseThrow();
    }

    private static int libraryPriority(LibraryRow row) {
        if ("BOUGHT".equalsIgnoreCase(row.status)) return 3;
        if ("RENTED".equalsIgnoreCase(row.status)
                && row.expiryDate != null
                && row.expiryDate.toLocalDateTime().isAfter(LocalDateTime.now())) {
            return 2;
        }
        return 1;
    }

    private static boolean tableExists(Connection conn, String tableName) throws SQLException {
        DatabaseMetaData meta = conn.getMetaData();
        try (ResultSet rs = meta.getTables(conn.getCatalog(), null, tableName,
                new String[]{"TABLE"})) {
            if (rs.next()) return true;
        }
        try (ResultSet rs = meta.getTables(conn.getCatalog(), null,
                tableName.toUpperCase(Locale.ROOT), new String[]{"TABLE"})) {
            return rs.next();
        }
    }

    private static String normalize(String value) {
        if (value == null) return "";
        return Normalizer.normalize(value, Normalizer.Form.NFD)
                .replaceAll("\\p{M}+", "")
                .toLowerCase(Locale.ROOT)
                .replace('đ', 'd')
                .replaceAll("[^a-z0-9]+", " ")
                .trim();
    }

    private record BookRow(int id, String name, String author, int quantity,
                           String readLink, String linkStatus) {
    }

    private record LibraryRow(int id, int customerId, int bookId,
                              String status, Timestamp expiryDate,
                              Timestamp unlockDate) {
    }
}
