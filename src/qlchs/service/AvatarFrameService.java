package qlchs.service;

import qlchs.dao.DBConnect;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Quản lý kho khung avatar riêng của từng tài khoản.
 *
 * Khung theo hạng được mở vĩnh viễn khi khách đạt hạng tương ứng. Khung hiếm
 * chỉ được mở bởi vòng quay và mọi trạng thái trang bị đều lưu trong MySQL.
 */
public final class AvatarFrameService {

    public record FrameDefinition(
            String code,
            String name,
            String shortName,
            String requiredRank,
            String source,
            String primaryColor,
            String secondaryColor,
            String glowColor,
            boolean wheelExclusive
    ) {
    }

    public record FrameInventoryItem(
            FrameDefinition frame,
            boolean owned,
            boolean equipped,
            String lockedMessage
    ) {
    }

    public record EquipResult(
            boolean success,
            String message,
            FrameDefinition equippedFrame
    ) {
    }

    public record BeastAppearance(
            String equippedRank,
            String highestUnlockedRank
    ) {
    }

    public record BeastEquipResult(
            boolean success,
            String message,
            String equippedRank
    ) {
    }

    private static final FrameDefinition NONE = new FrameDefinition(
            "NONE",
            "Tinh Khiết",
            "Không dùng khung",
            RankService.BRONZE,
            "Mặc định",
            "#7f8aa8",
            "#4b556f",
            "#91a1ba",
            false
    );

    private static final List<FrameDefinition> FRAMES = List.of(
            NONE,
            new FrameDefinition(
                    "KIM_QUY",
                    "Cổ Trấn Kim Quy",
                    "Kim Quy",
                    RankService.BRONZE,
                    "Đặc quyền hạng Đồng",
                    "#e6a35f",
                    "#7d4625",
                    "#f0b46f",
                    false
            ),
            new FrameDefinition(
                    "BACH_HO",
                    "Uy Vũ Bạch Hổ",
                    "Bạch Hổ",
                    RankService.SILVER,
                    "Đặc quyền hạng Bạc",
                    "#f2f6ff",
                    "#8392ad",
                    "#dce6f7",
                    false
            ),
            new FrameDefinition(
                    "PHUONG_HOANG",
                    "Liệt Diễm Phượng Hoàng",
                    "Phượng Hoàng",
                    RankService.GOLD,
                    "Đặc quyền hạng Vàng",
                    "#ffd45c",
                    "#e44b2c",
                    "#ff8c42",
                    false
            ),
            new FrameDefinition(
                    "THANH_LONG",
                    "Thiên Hải Thanh Long",
                    "Thanh Long",
                    RankService.PLATINUM,
                    "Đặc quyền hạng Bạch Kim",
                    "#9fe9ff",
                    "#2787eb",
                    "#59d8ff",
                    false
            ),
            new FrameDefinition(
                    "KY_LAN",
                    "Tinh Vân Kỳ Lân",
                    "Kỳ Lân",
                    RankService.DIAMOND,
                    "Đặc quyền hạng Kim Cương",
                    "#d4c2ff",
                    "#6654ef",
                    "#a68cff",
                    false
            ),
            new FrameDefinition(
                    "TINH_QUANG",
                    "Tinh Quang Huyền Ảnh",
                    "Tinh Quang",
                    RankService.BRONZE,
                    "Khung hiếm từ Vòng quay",
                    "#f9f2ff",
                    "#9b5de5",
                    "#e7b8ff",
                    true
            ),
            new FrameDefinition(
                    "NGAN_HA",
                    "Ngân Hà Vĩnh Dạ",
                    "Ngân Hà",
                    RankService.BRONZE,
                    "Khung huyền thoại từ Vòng quay",
                    "#67e8f9",
                    "#4338ca",
                    "#7dd3fc",
                    true
            )
    );

    private volatile boolean schemaReady;

    public synchronized void ensureSchema() {
        if (schemaReady) return;
        try (Connection connection = DBConnect.getConnection();
             Statement statement = connection.createStatement()) {
            statement.execute("""
                    CREATE TABLE IF NOT EXISTS customer_avatar_frame (
                        customerID INT NOT NULL,
                        frameCode VARCHAR(40) NOT NULL,
                        source VARCHAR(60) NOT NULL,
                        unlockedAt DATETIME NOT NULL
                            DEFAULT CURRENT_TIMESTAMP,
                        PRIMARY KEY (customerID, frameCode),
                        KEY idx_avatar_frame_unlocked (unlockedAt)
                    ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
                      COLLATE=utf8mb4_unicode_ci
                    """);

            statement.execute("""
                    CREATE TABLE IF NOT EXISTS customer_profile_style (
                        customerID INT NOT NULL,
                        equippedFrameCode VARCHAR(40) NOT NULL
                            DEFAULT 'NONE',
                        equippedBeastRank VARCHAR(20) NULL DEFAULT NULL,
                        highestUnlockedRank VARCHAR(20) NOT NULL
                            DEFAULT 'Đồng',
                        updatedAt DATETIME NOT NULL
                            DEFAULT CURRENT_TIMESTAMP,
                        PRIMARY KEY (customerID)
                    ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
                      COLLATE=utf8mb4_unicode_ci
                    """);
            ensureColumn(
                    connection,
                    "customer_profile_style",
                    "equippedBeastRank",
                    "VARCHAR(20) NULL DEFAULT NULL"
            );
            ensureColumn(
                    connection,
                    "customer_profile_style",
                    "highestUnlockedRank",
                    "VARCHAR(20) NOT NULL DEFAULT 'Đồng'"
            );
            schemaReady = true;
        } catch (SQLException exception) {
            throw new IllegalStateException(
                    "Không thể khởi tạo kho khung avatar.", exception);
        }
    }

    public List<FrameDefinition> definitions() {
        return FRAMES;
    }

    public List<FrameInventoryItem> loadInventory(
            int customerId, String currentRank
    ) {
        ensureSchema();
        List<FrameInventoryItem> inventory = new ArrayList<>();
        if (customerId <= 0) return inventory;

        try (Connection connection = DBConnect.getConnection()) {
            syncRankFrames(connection, customerId, currentRank);
            Set<String> ownedCodes = loadOwnedCodes(
                    connection, customerId);
            String equippedCode = loadEquippedCode(
                    connection, customerId);

            for (FrameDefinition frame : FRAMES) {
                boolean owned = frame == NONE
                        || ownedCodes.contains(frame.code());
                inventory.add(new FrameInventoryItem(
                        frame,
                        owned,
                        owned && frame.code().equals(equippedCode),
                        lockedMessage(frame)
                ));
            }
        } catch (SQLException exception) {
            throw new IllegalStateException(
                    "Không thể tải kho khung avatar.", exception);
        }
        return inventory;
    }

    /**
     * Tải thần thú đại diện của tài khoản.
     *
     * Hạng cao nhất đã mở được lưu vĩnh viễn. Nếu khách chưa từng tự chọn
     * ngoại hình thì thần thú của hạng hiện tại được dùng làm mặc định.
     */
    public BeastAppearance getBeastAppearance(
            int customerId, String currentRank
    ) {
        ensureSchema();
        String safeCurrentRank = normalizeRank(currentRank);
        if (customerId <= 0) {
            return new BeastAppearance(
                    safeCurrentRank, safeCurrentRank);
        }

        try (Connection connection = DBConnect.getConnection()) {
            return syncBeastAppearance(
                    connection, customerId, safeCurrentRank);
        } catch (SQLException exception) {
            exception.printStackTrace();
            return new BeastAppearance(
                    safeCurrentRank, safeCurrentRank);
        }
    }

    public String getEquippedBeastRank(
            int customerId, String currentRank
    ) {
        return getBeastAppearance(
                customerId, currentRank).equippedRank();
    }

    /**
     * Chỉ cho trang bị thần thú thuộc hạng tài khoản đã từng đạt.
     * Việc chọn này là ngoại hình, không thay đổi hạng hay quyền lợi thật.
     */
    public BeastEquipResult equipBeast(
            int customerId, String requestedRank
    ) {
        ensureSchema();
        if (customerId <= 0 || !isKnownRank(requestedRank)) {
            return new BeastEquipResult(
                    false,
                    "Thần thú thành viên không hợp lệ.",
                    RankService.BRONZE
            );
        }

        String selectedRank = normalizeRank(requestedRank);
        try (Connection connection = DBConnect.getConnection()) {
            connection.setAutoCommit(false);
            try {
                String currentRank = loadCustomerRank(
                        connection, customerId);
                BeastAppearance appearance =
                        syncBeastAppearance(
                                connection,
                                customerId,
                                currentRank
                        );
                if (RankService.rankIndex(selectedRank)
                        > RankService.rankIndex(
                                appearance.highestUnlockedRank())) {
                    connection.rollback();
                    return new BeastEquipResult(
                            false,
                            "Bạn cần đạt hạng " + selectedRank
                                    + " trước khi dùng thần thú này.",
                            appearance.equippedRank()
                    );
                }

                setEquippedBeastRank(
                        connection, customerId, selectedRank);
                connection.commit();
                return new BeastEquipResult(
                        true,
                        "Đã dùng lại "
                                + beastNameForRank(selectedRank)
                                + " làm avatar. Quyền lợi vẫn theo hạng "
                                + normalizeRank(currentRank) + ".",
                        selectedRank
                );
            } catch (Exception exception) {
                connection.rollback();
                throw exception;
            } finally {
                connection.setAutoCommit(true);
            }
        } catch (Exception exception) {
            exception.printStackTrace();
            return new BeastEquipResult(
                    false,
                    "Chưa thể đổi thần thú. Vui lòng thử lại.",
                    selectedRank
            );
        }
    }

    public FrameDefinition getEquippedFrame(
            int customerId, String currentRank
    ) {
        ensureSchema();
        if (customerId <= 0) return NONE;

        try (Connection connection = DBConnect.getConnection()) {
            syncRankFrames(connection, customerId, currentRank);
            String equippedCode = loadEquippedCode(
                    connection, customerId);
            FrameDefinition selected = findByCode(equippedCode);
            if (selected == null
                    || (selected != NONE
                    && !isOwned(
                            connection, customerId, selected.code()))) {
                setEquippedCode(connection, customerId, NONE.code());
                return NONE;
            }
            return selected;
        } catch (SQLException exception) {
            exception.printStackTrace();
            return NONE;
        }
    }

    public EquipResult equipFrame(int customerId, String frameCode) {
        ensureSchema();
        FrameDefinition selected = findByCode(frameCode);
        if (customerId <= 0 || selected == null) {
            return new EquipResult(
                    false, "Khung avatar không hợp lệ.", NONE);
        }

        try (Connection connection = DBConnect.getConnection()) {
            connection.setAutoCommit(false);
            try {
                String currentRank = loadCustomerRank(
                        connection, customerId);
                syncRankFrames(
                        connection, customerId, currentRank);
                if (selected != NONE
                        && !isOwned(
                                connection,
                                customerId,
                                selected.code())) {
                    connection.rollback();
                    return new EquipResult(
                            false,
                            "Khung này chưa có trong kho của bạn.",
                            NONE
                    );
                }

                setEquippedCode(
                        connection, customerId, selected.code());
                connection.commit();
                return new EquipResult(
                        true,
                        selected == NONE
                                ? "Đã gỡ khung avatar."
                                : "Đã trang bị " + selected.name() + ".",
                        selected
                );
            } catch (Exception exception) {
                connection.rollback();
                throw exception;
            } finally {
                connection.setAutoCommit(true);
            }
        } catch (Exception exception) {
            exception.printStackTrace();
            return new EquipResult(
                    false,
                    "Chưa thể trang bị khung. Vui lòng thử lại.",
                    NONE
            );
        }
    }

    /**
     * Dùng cùng transaction của vòng quay để mở khung một cách nguyên tử.
     *
     * @return true nếu đây là lần đầu tài khoản nhận khung.
     */
    public boolean unlockWheelFrame(
            Connection connection,
            int customerId,
            String frameCode,
            LocalDateTime now
    ) throws SQLException {
        FrameDefinition frame = findByCode(frameCode);
        if (frame == null || !frame.wheelExclusive()) return false;

        String sql = """
                INSERT IGNORE INTO customer_avatar_frame(
                    customerID, frameCode, source, unlockedAt
                ) VALUES (?, ?, ?, ?)
                """;
        try (PreparedStatement statement =
                     connection.prepareStatement(sql)) {
            statement.setInt(1, customerId);
            statement.setString(2, frame.code());
            statement.setString(3, "DAILY_WHEEL");
            statement.setTimestamp(4, Timestamp.valueOf(now));
            return statement.executeUpdate() == 1;
        }
    }

    private void syncRankFrames(
            Connection connection,
            int customerId,
            String currentRank
    ) throws SQLException {
        int rankIndex = RankService.rankIndex(currentRank);
        String sql = """
                INSERT IGNORE INTO customer_avatar_frame(
                    customerID, frameCode, source, unlockedAt
                ) VALUES (?, ?, ?, ?)
                """;
        try (PreparedStatement statement =
                     connection.prepareStatement(sql)) {
            LocalDateTime now = getVietnamNow(connection);
            for (FrameDefinition frame : FRAMES) {
                if (frame == NONE || frame.wheelExclusive()
                        || RankService.rankIndex(frame.requiredRank())
                        > rankIndex) {
                    continue;
                }
                statement.setInt(1, customerId);
                statement.setString(2, frame.code());
                statement.setString(3, "RANK_" + frame.requiredRank());
                statement.setTimestamp(4, Timestamp.valueOf(now));
                statement.addBatch();
            }
            statement.executeBatch();
        }
    }

    private BeastAppearance syncBeastAppearance(
            Connection connection,
            int customerId,
            String currentRank
    ) throws SQLException {
        String safeCurrentRank = normalizeRank(currentRank);
        LocalDateTime now = getVietnamNow(connection);
        String insertSql = """
                INSERT IGNORE INTO customer_profile_style(
                    customerID, equippedFrameCode,
                    equippedBeastRank, highestUnlockedRank, updatedAt
                ) VALUES (?, 'NONE', NULL, ?, ?)
                """;
        try (PreparedStatement statement =
                     connection.prepareStatement(insertSql)) {
            statement.setInt(1, customerId);
            statement.setString(2, safeCurrentRank);
            statement.setTimestamp(3, Timestamp.valueOf(now));
            statement.executeUpdate();
        }

        String equippedRank = null;
        String highestRank = RankService.BRONZE;
        String selectSql = """
                SELECT equippedBeastRank, highestUnlockedRank
                FROM customer_profile_style
                WHERE customerID = ?
                LIMIT 1
                """;
        try (PreparedStatement statement =
                     connection.prepareStatement(selectSql)) {
            statement.setInt(1, customerId);
            try (ResultSet resultSet = statement.executeQuery()) {
                if (resultSet.next()) {
                    equippedRank =
                            resultSet.getString("equippedBeastRank");
                    highestRank = normalizeRank(
                            resultSet.getString(
                                    "highestUnlockedRank"));
                }
            }
        }

        if (RankService.rankIndex(safeCurrentRank)
                > RankService.rankIndex(highestRank)) {
            highestRank = safeCurrentRank;
            String updateHighestSql = """
                    UPDATE customer_profile_style
                    SET highestUnlockedRank = ?, updatedAt = ?
                    WHERE customerID = ?
                    """;
            try (PreparedStatement statement =
                         connection.prepareStatement(
                                 updateHighestSql)) {
                statement.setString(1, highestRank);
                statement.setTimestamp(
                        2, Timestamp.valueOf(now));
                statement.setInt(3, customerId);
                statement.executeUpdate();
            }
        }

        if (equippedRank != null
                && (!isKnownRank(equippedRank)
                || RankService.rankIndex(equippedRank)
                > RankService.rankIndex(highestRank))) {
            equippedRank = null;
            setEquippedBeastRank(
                    connection, customerId, null);
        }

        return new BeastAppearance(
                equippedRank == null || equippedRank.isBlank()
                        ? safeCurrentRank
                        : normalizeRank(equippedRank),
                highestRank
        );
    }

    private Set<String> loadOwnedCodes(
            Connection connection, int customerId
    ) throws SQLException {
        Set<String> codes = new HashSet<>();
        String sql = """
                SELECT frameCode
                FROM customer_avatar_frame
                WHERE customerID = ?
                """;
        try (PreparedStatement statement =
                     connection.prepareStatement(sql)) {
            statement.setInt(1, customerId);
            try (ResultSet resultSet = statement.executeQuery()) {
                while (resultSet.next()) {
                    codes.add(resultSet.getString("frameCode"));
                }
            }
        }
        return codes;
    }

    private boolean isOwned(
            Connection connection,
            int customerId,
            String frameCode
    ) throws SQLException {
        String sql = """
                SELECT 1
                FROM customer_avatar_frame
                WHERE customerID = ? AND frameCode = ?
                LIMIT 1
                """;
        try (PreparedStatement statement =
                     connection.prepareStatement(sql)) {
            statement.setInt(1, customerId);
            statement.setString(2, frameCode);
            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next();
            }
        }
    }

    private String loadEquippedCode(
            Connection connection, int customerId
    ) throws SQLException {
        String sql = """
                SELECT equippedFrameCode
                FROM customer_profile_style
                WHERE customerID = ?
                LIMIT 1
                """;
        try (PreparedStatement statement =
                     connection.prepareStatement(sql)) {
            statement.setInt(1, customerId);
            try (ResultSet resultSet = statement.executeQuery()) {
                if (!resultSet.next()) return NONE.code();
                String code = resultSet.getString("equippedFrameCode");
                return code == null || code.isBlank()
                        ? NONE.code() : code;
            }
        }
    }

    private void setEquippedCode(
            Connection connection,
            int customerId,
            String frameCode
    ) throws SQLException {
        String sql = """
                INSERT INTO customer_profile_style(
                    customerID, equippedFrameCode, updatedAt
                ) VALUES (?, ?, ?)
                ON DUPLICATE KEY UPDATE
                    equippedFrameCode = VALUES(equippedFrameCode),
                    updatedAt = VALUES(updatedAt)
                """;
        try (PreparedStatement statement =
                     connection.prepareStatement(sql)) {
            statement.setInt(1, customerId);
            statement.setString(2, frameCode);
            statement.setTimestamp(
                    3, Timestamp.valueOf(getVietnamNow(connection)));
            statement.executeUpdate();
        }
    }

    private void setEquippedBeastRank(
            Connection connection,
            int customerId,
            String rank
    ) throws SQLException {
        String sql = """
                UPDATE customer_profile_style
                SET equippedBeastRank = ?, updatedAt = ?
                WHERE customerID = ?
                """;
        try (PreparedStatement statement =
                     connection.prepareStatement(sql)) {
            if (rank == null || rank.isBlank()) {
                statement.setNull(1, java.sql.Types.VARCHAR);
            } else {
                statement.setString(1, normalizeRank(rank));
            }
            statement.setTimestamp(
                    2, Timestamp.valueOf(
                            getVietnamNow(connection)));
            statement.setInt(3, customerId);
            statement.executeUpdate();
        }
    }

    private String loadCustomerRank(
            Connection connection, int customerId
    ) throws SQLException {
        String sql = """
                SELECT customerRank
                FROM customer
                WHERE customerID = ?
                LIMIT 1
                """;
        try (PreparedStatement statement =
                     connection.prepareStatement(sql)) {
            statement.setInt(1, customerId);
            try (ResultSet resultSet = statement.executeQuery()) {
                if (!resultSet.next()) return RankService.BRONZE;
                String rank = resultSet.getString("customerRank");
                return rank == null || rank.isBlank()
                        ? RankService.BRONZE : rank;
            }
        }
    }

    private LocalDateTime getVietnamNow(
            Connection connection
    ) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT UTC_TIMESTAMP() + INTERVAL 7 HOUR AS vietnamNow");
             ResultSet resultSet = statement.executeQuery()) {
            if (resultSet.next()) {
                Timestamp value = resultSet.getTimestamp("vietnamNow");
                if (value != null) return value.toLocalDateTime();
            }
        }
        return LocalDateTime.now();
    }

    private String lockedMessage(FrameDefinition frame) {
        if (frame.wheelExclusive()) {
            return "Nhận ngẫu nhiên từ Vòng quay mỗi ngày";
        }
        return "Mở khi đạt hạng " + frame.requiredRank();
    }

    private void ensureColumn(
            Connection connection,
            String tableName,
            String columnName,
            String definition
    ) throws SQLException {
        String checkSql = """
                SELECT COUNT(*) AS total
                FROM information_schema.COLUMNS
                WHERE TABLE_SCHEMA = DATABASE()
                  AND TABLE_NAME = ?
                  AND COLUMN_NAME = ?
                """;
        try (PreparedStatement statement =
                     connection.prepareStatement(checkSql)) {
            statement.setString(1, tableName);
            statement.setString(2, columnName);
            try (ResultSet resultSet = statement.executeQuery()) {
                if (resultSet.next()
                        && resultSet.getInt("total") > 0) {
                    return;
                }
            }
        }

        try (Statement statement = connection.createStatement()) {
            statement.executeUpdate(
                    "ALTER TABLE " + tableName
                            + " ADD COLUMN " + columnName
                            + " " + definition);
        } catch (SQLException exception) {
            /*
             * Hai màn hình có thể khởi tạo service gần như cùng lúc.
             * MySQL 1060 nghĩa là tiến trình còn lại vừa thêm cột xong.
             */
            if (exception.getErrorCode() != 1060) {
                throw exception;
            }
        }
    }

    private boolean isKnownRank(String rank) {
        if (rank == null) return false;
        return RankService.BRONZE.equalsIgnoreCase(rank.trim())
                || RankService.SILVER.equalsIgnoreCase(rank.trim())
                || RankService.GOLD.equalsIgnoreCase(rank.trim())
                || RankService.PLATINUM.equalsIgnoreCase(rank.trim())
                || RankService.DIAMOND.equalsIgnoreCase(rank.trim());
    }

    private String normalizeRank(String rank) {
        if (rank == null) return RankService.BRONZE;
        String value = rank.trim();
        if (RankService.SILVER.equalsIgnoreCase(value)) {
            return RankService.SILVER;
        }
        if (RankService.GOLD.equalsIgnoreCase(value)) {
            return RankService.GOLD;
        }
        if (RankService.PLATINUM.equalsIgnoreCase(value)) {
            return RankService.PLATINUM;
        }
        if (RankService.DIAMOND.equalsIgnoreCase(value)) {
            return RankService.DIAMOND;
        }
        return RankService.BRONZE;
    }

    private String beastNameForRank(String rank) {
        return switch (RankService.rankIndex(rank)) {
            case 1 -> "Bạch Hổ";
            case 2 -> "Phượng Hoàng";
            case 3 -> "Thanh Long";
            case 4 -> "Kỳ Lân";
            default -> "Kim Quy";
        };
    }

    public FrameDefinition findByCode(String frameCode) {
        if (frameCode == null) return NONE;
        for (FrameDefinition frame : FRAMES) {
            if (frame.code().equalsIgnoreCase(frameCode)) {
                return frame;
            }
        }
        return null;
    }
}
