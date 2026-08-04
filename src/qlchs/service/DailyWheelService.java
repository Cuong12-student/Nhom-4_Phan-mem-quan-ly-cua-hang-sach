package qlchs.service;

import qlchs.dao.DBConnect;

import java.security.SecureRandom;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.SQLIntegrityConstraintViolationException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Vòng quay một lượt mỗi ngày theo giờ Việt Nam.
 *
 * Kết quả do SecureRandom chọn trong service. UNIQUE(customerID, spinDate)
 * cùng transaction MySQL ngăn nhận lặp khi bấm nhanh, mở nhiều cửa sổ hoặc
 * khởi động lại ứng dụng.
 */
public final class DailyWheelService {

    public enum PrizeType {
        XU, FRAME
    }

    public record WheelPrize(
            int index,
            String label,
            String shortLabel,
            PrizeType type,
            int baseXu,
            String frameCode,
            int weight
    ) {
    }

    public record WheelStatus(
            boolean canSpin,
            LocalDate spinDate,
            String resultLabel,
            int rewardXu,
            String frameCode
    ) {
    }

    public record WheelResult(
            boolean success,
            String message,
            int winningIndex,
            String resultLabel,
            int rewardXu,
            String frameCode,
            double walletBalance
    ) {
    }

    private record LockedCustomer(
            double walletBalance,
            String customerRank
    ) {
    }

    private static final List<WheelPrize> PRIZES = List.of(
            new WheelPrize(
                    0, "20 Xu", "+20 Xu",
                    PrizeType.XU, 20, null, 25),
            new WheelPrize(
                    1, "30 Xu", "+30 Xu",
                    PrizeType.XU, 30, null, 20),
            new WheelPrize(
                    2, "50 Xu", "+50 Xu",
                    PrizeType.XU, 50, null, 18),
            new WheelPrize(
                    3, "80 Xu", "+80 Xu",
                    PrizeType.XU, 80, null, 14),
            new WheelPrize(
                    4, "100 Xu", "+100 Xu",
                    PrizeType.XU, 100, null, 10),
            new WheelPrize(
                    5, "150 Xu", "+150 Xu",
                    PrizeType.XU, 150, null, 7),
            new WheelPrize(
                    6, "Khung Tinh Quang", "Tinh Quang",
                    PrizeType.FRAME, 0, "TINH_QUANG", 4),
            new WheelPrize(
                    7, "Khung Ngân Hà", "Ngân Hà",
                    PrizeType.FRAME, 0, "NGAN_HA", 2)
    );

    private final SecureRandom secureRandom = new SecureRandom();
    private final AvatarFrameService avatarFrameService;
    private volatile boolean schemaReady;

    public DailyWheelService(AvatarFrameService avatarFrameService) {
        this.avatarFrameService = avatarFrameService;
    }

    public synchronized void ensureSchema() {
        if (schemaReady) return;
        avatarFrameService.ensureSchema();
        try (Connection connection = DBConnect.getConnection();
             Statement statement = connection.createStatement()) {
            statement.execute("""
                    CREATE TABLE IF NOT EXISTS daily_wheel_spin (
                        spinID BIGINT NOT NULL AUTO_INCREMENT,
                        customerID INT NOT NULL,
                        spinDate DATE NOT NULL,
                        rewardType VARCHAR(20) NOT NULL,
                        rewardXu INT NOT NULL DEFAULT 0,
                        frameCode VARCHAR(40) NULL,
                        resultLabel VARCHAR(100) NOT NULL,
                        spinAt DATETIME NOT NULL
                            DEFAULT CURRENT_TIMESTAMP,
                        PRIMARY KEY (spinID),
                        UNIQUE KEY uk_daily_wheel_customer_date
                            (customerID, spinDate),
                        KEY idx_daily_wheel_date (spinDate)
                    ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
                      COLLATE=utf8mb4_unicode_ci
                    """);
            schemaReady = true;
        } catch (SQLException exception) {
            throw new IllegalStateException(
                    "Không thể khởi tạo dữ liệu vòng quay.",
                    exception
            );
        }
    }

    public List<WheelPrize> prizes() {
        return PRIZES;
    }

    public WheelStatus loadStatus(int customerId) {
        ensureSchema();
        if (customerId <= 0) {
            return new WheelStatus(
                    false, LocalDate.now(), "", 0, null);
        }

        try (Connection connection = DBConnect.getConnection()) {
            LocalDate today = getVietnamNow(
                    connection).toLocalDate();
            String sql = """
                    SELECT resultLabel, rewardXu, frameCode
                    FROM daily_wheel_spin
                    WHERE customerID = ? AND spinDate = ?
                    LIMIT 1
                    """;
            try (PreparedStatement statement =
                         connection.prepareStatement(sql)) {
                statement.setInt(1, customerId);
                statement.setObject(2, today);
                try (ResultSet resultSet =
                             statement.executeQuery()) {
                    if (!resultSet.next()) {
                        return new WheelStatus(
                                true, today, "", 0, null);
                    }
                    return new WheelStatus(
                            false,
                            today,
                            resultSet.getString("resultLabel"),
                            resultSet.getInt("rewardXu"),
                            resultSet.getString("frameCode")
                    );
                }
            }
        } catch (SQLException exception) {
            throw new IllegalStateException(
                    "Không thể tải lượt vòng quay.", exception);
        }
    }

    public WheelResult spin(int customerId) {
        ensureSchema();
        if (customerId <= 0) {
            return failed("Tài khoản khách hàng không hợp lệ.");
        }

        try (Connection connection = DBConnect.getConnection()) {
            connection.setAutoCommit(false);
            try {
                LocalDateTime now = getVietnamNow(connection);
                LocalDate today = now.toLocalDate();
                LockedCustomer customer = lockCustomer(
                        connection, customerId);
                if (customer == null) {
                    connection.rollback();
                    return failed(
                            "Không tìm thấy tài khoản khách hàng.");
                }

                WheelPrize selected = choosePrize();
                int rewardXu = 0;
                String frameCode = null;
                String resultLabel;
                PrizeType actualType = selected.type();

                if (selected.type() == PrizeType.XU) {
                    rewardXu = RankService.applyRewardBonus(
                            selected.baseXu(), customer.customerRank());
                    resultLabel = rewardXu + " Xu";
                } else {
                    boolean newlyUnlocked =
                            avatarFrameService.unlockWheelFrame(
                                    connection,
                                    customerId,
                                    selected.frameCode(),
                                    now
                            );
                    if (newlyUnlocked) {
                        frameCode = selected.frameCode();
                        resultLabel = selected.label();
                    } else {
                        /*
                         * Nếu đã sở hữu khung hiếm, đổi thành Xu để lượt quay
                         * không bao giờ bị mất trắng.
                         */
                        actualType = PrizeType.XU;
                        int duplicateBaseXu =
                                "NGAN_HA".equals(selected.frameCode())
                                        ? 180 : 120;
                        rewardXu = RankService.applyRewardBonus(
                                duplicateBaseXu,
                                customer.customerRank()
                        );
                        resultLabel = rewardXu
                                + " Xu (đổi từ khung đã có)";
                    }
                }

                insertSpin(
                        connection,
                        customerId,
                        today,
                        actualType,
                        rewardXu,
                        frameCode,
                        resultLabel,
                        now
                );

                double newWallet =
                        customer.walletBalance() + rewardXu;
                if (rewardXu > 0) {
                    updateWallet(
                            connection, customerId, newWallet);
                }
                insertTransactionHistory(
                        connection,
                        customerId,
                        rewardXu,
                        resultLabel,
                        now
                );
                connection.commit();

                return new WheelResult(
                        true,
                        "Vòng quay đã trao thưởng thành công.",
                        selected.index(),
                        resultLabel,
                        rewardXu,
                        frameCode,
                        newWallet
                );
            } catch (SQLIntegrityConstraintViolationException duplicate) {
                connection.rollback();
                return failed(
                        "Hôm nay bạn đã dùng lượt quay rồi.");
            } catch (SQLException exception) {
                connection.rollback();
                if (isDuplicate(exception)) {
                    return failed(
                            "Hôm nay bạn đã dùng lượt quay rồi.");
                }
                throw exception;
            } catch (Exception exception) {
                connection.rollback();
                throw exception;
            } finally {
                connection.setAutoCommit(true);
            }
        } catch (Exception exception) {
            exception.printStackTrace();
            return failed(
                    "Vòng quay chưa hoạt động được. "
                            + "Vui lòng kiểm tra MySQL rồi thử lại.");
        }
    }

    private WheelPrize choosePrize() {
        int totalWeight = PRIZES.stream()
                .mapToInt(WheelPrize::weight)
                .sum();
        int ticket = secureRandom.nextInt(totalWeight);
        int accumulated = 0;
        for (WheelPrize prize : PRIZES) {
            accumulated += prize.weight();
            if (ticket < accumulated) return prize;
        }
        return PRIZES.get(0);
    }

    private LockedCustomer lockCustomer(
            Connection connection, int customerId
    ) throws SQLException {
        String sql = """
                SELECT walletBalance, customerRank
                FROM customer
                WHERE customerID = ?
                FOR UPDATE
                """;
        try (PreparedStatement statement =
                     connection.prepareStatement(sql)) {
            statement.setInt(1, customerId);
            try (ResultSet resultSet = statement.executeQuery()) {
                if (!resultSet.next()) return null;
                String rank = resultSet.getString("customerRank");
                return new LockedCustomer(
                        resultSet.getDouble("walletBalance"),
                        rank == null || rank.isBlank()
                                ? RankService.BRONZE : rank
                );
            }
        }
    }

    private void insertSpin(
            Connection connection,
            int customerId,
            LocalDate spinDate,
            PrizeType rewardType,
            int rewardXu,
            String frameCode,
            String resultLabel,
            LocalDateTime now
    ) throws SQLException {
        String sql = """
                INSERT INTO daily_wheel_spin(
                    customerID, spinDate, rewardType, rewardXu,
                    frameCode, resultLabel, spinAt
                ) VALUES (?, ?, ?, ?, ?, ?, ?)
                """;
        try (PreparedStatement statement =
                     connection.prepareStatement(sql)) {
            statement.setInt(1, customerId);
            statement.setObject(2, spinDate);
            statement.setString(3, rewardType.name());
            statement.setInt(4, rewardXu);
            statement.setString(5, frameCode);
            statement.setString(6, resultLabel);
            statement.setTimestamp(7, Timestamp.valueOf(now));
            statement.executeUpdate();
        }
    }

    private void updateWallet(
            Connection connection,
            int customerId,
            double walletBalance
    ) throws SQLException {
        String sql = """
                UPDATE customer
                SET walletBalance = ?
                WHERE customerID = ?
                """;
        try (PreparedStatement statement =
                     connection.prepareStatement(sql)) {
            statement.setDouble(1, walletBalance);
            statement.setInt(2, customerId);
            statement.executeUpdate();
        }
    }

    private void insertTransactionHistory(
            Connection connection,
            int customerId,
            int rewardXu,
            String resultLabel,
            LocalDateTime now
    ) throws SQLException {
        String sql = """
                INSERT INTO transactionhistory(
                    customerID, transType, amount,
                    transDate, description
                ) VALUES (?, 'Vòng Quay', ?, ?, ?)
                """;
        try (PreparedStatement statement =
                     connection.prepareStatement(sql)) {
            statement.setInt(1, customerId);
            statement.setInt(2, rewardXu);
            statement.setTimestamp(3, Timestamp.valueOf(now));
            statement.setString(
                    4, "Quà vòng quay mỗi ngày: " + resultLabel);
            statement.executeUpdate();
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

    private boolean isDuplicate(SQLException exception) {
        String state = exception.getSQLState();
        return state != null && state.startsWith("23");
    }

    private WheelResult failed(String message) {
        return new WheelResult(
                false, message, -1, "", 0, null, 0);
    }
}
