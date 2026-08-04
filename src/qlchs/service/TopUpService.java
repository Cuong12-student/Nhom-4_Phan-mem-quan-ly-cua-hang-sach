package qlchs.service;

import qlchs.dao.DBConnect;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLIntegrityConstraintViolationException;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.Set;

/**
 * Xử lý Nạp Xu trong một transaction duy nhất.
 *
 * Mã giao dịch của từng tài khoản + phương thức được đặt UNIQUE để không thể
 * gửi lại cùng một giao dịch nhằm cộng Xu hoặc tiến độ nhiệm vụ nhiều lần.
 */
public final class TopUpService {

    public record TopUpResult(
            boolean success,
            String message,
            double walletBalance,
            int rewardPoints,
            String customerRank,
            long moneyVnd,
            int xuReceived,
            String paymentMethod,
            String referenceCode
    ) {
    }

    private record LockedCustomer(
            double walletBalance,
            int rewardPoints
    ) {
    }

    public static final long MIN_TOPUP_VND = 50_000;
    public static final long MAX_TOPUP_VND = 50_000_000;
    public static final int VND_PER_XU = 100;

    private static final Set<String> PAYMENT_METHODS = Set.of(
            "VietQR",
            "MoMo",
            "Thẻ ngân hàng",
            "Thẻ cào"
    );

    public void ensureSchema() {
        try (Connection connection = DBConnect.getConnection();
             Statement statement = connection.createStatement()) {
            statement.execute("""
                    CREATE TABLE IF NOT EXISTS topup_receipt (
                        topupID BIGINT NOT NULL AUTO_INCREMENT,
                        customerID INT NOT NULL,
                        paymentMethod VARCHAR(40) NOT NULL,
                        referenceCode VARCHAR(64) NOT NULL,
                        moneyVnd BIGINT NOT NULL,
                        xuAmount INT NOT NULL,
                        status VARCHAR(20) NOT NULL DEFAULT 'SUCCESS',
                        createdAt DATETIME NOT NULL
                            DEFAULT CURRENT_TIMESTAMP,
                        PRIMARY KEY (topupID),
                        UNIQUE KEY uk_topup_reference (
                            customerID,
                            paymentMethod,
                            referenceCode
                        ),
                        KEY idx_topup_customer_created (
                            customerID, createdAt
                        )
                    ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
                      COLLATE=utf8mb4_unicode_ci
                    """);
        } catch (SQLException exception) {
            throw new IllegalStateException(
                    "Không thể khởi tạo dữ liệu Nạp Xu.",
                    exception
            );
        }
    }

    public TopUpResult processTopUp(
            int customerId,
            String paymentMethod,
            long moneyVnd,
            String referenceCode
    ) {
        String validationMessage = validate(
                customerId,
                paymentMethod,
                moneyVnd,
                referenceCode
        );
        if (validationMessage != null) {
            return failed(validationMessage);
        }

        String safeReference =
                referenceCode.trim().toUpperCase();
        int xuReceived = (int) Math.round(
                moneyVnd / (double) VND_PER_XU);

        try (Connection connection = DBConnect.getConnection()) {
            connection.setAutoCommit(false);
            try {
                LockedCustomer customer =
                        lockCustomer(connection, customerId);
                if (customer == null) {
                    connection.rollback();
                    return failed(
                            "Không tìm thấy tài khoản khách hàng.");
                }

                LocalDateTime now = getVietnamNow(connection);
                insertReceipt(
                        connection,
                        customerId,
                        paymentMethod,
                        safeReference,
                        moneyVnd,
                        xuReceived,
                        now
                );
                insertTransactionHistory(
                        connection,
                        customerId,
                        paymentMethod,
                        safeReference,
                        xuReceived,
                        now
                );

                double newWallet =
                        customer.walletBalance() + xuReceived;
                int earnedExp = Math.max(
                        10, xuReceived / 10);
                int newPoints =
                        customer.rewardPoints() + earnedExp;
                double lifetimeTopup =
                        MembershipService.loadLifetimeTopupXu(
                                connection, customerId);
                String newRank = RankService.rankFor(
                        newPoints, lifetimeTopup);

                updateCustomer(
                        connection,
                        customerId,
                        newWallet,
                        newPoints,
                        newRank
                );
                connection.commit();

                return new TopUpResult(
                        true,
                        "Nạp Xu thành công.",
                        newWallet,
                        newPoints,
                        newRank,
                        moneyVnd,
                        xuReceived,
                        paymentMethod,
                        safeReference
                );
            } catch (SQLIntegrityConstraintViolationException duplicate) {
                connection.rollback();
                return failed(
                        "Mã giao dịch này đã được sử dụng. "
                                + "Mỗi giao dịch chỉ được cộng Xu một lần.");
            } catch (Exception exception) {
                connection.rollback();
                throw exception;
            } finally {
                connection.setAutoCommit(true);
            }
        } catch (Exception exception) {
            exception.printStackTrace();
            return failed(
                    "Chưa thể xử lý giao dịch. "
                            + "Vui lòng kiểm tra kết nối MySQL rồi thử lại.");
        }
    }

    private String validate(
            int customerId,
            String paymentMethod,
            long moneyVnd,
            String referenceCode
    ) {
        if (customerId <= 0) {
            return "Tài khoản khách hàng không hợp lệ.";
        }
        if (paymentMethod == null
                || !PAYMENT_METHODS.contains(paymentMethod)) {
            return "Phương thức thanh toán không hợp lệ.";
        }
        if (moneyVnd < MIN_TOPUP_VND
                || moneyVnd > MAX_TOPUP_VND) {
            return "Số tiền nạp phải từ 50.000 VNĐ "
                    + "đến 50.000.000 VNĐ.";
        }
        if (moneyVnd % 10_000 != 0) {
            return "Số tiền nạp phải là bội số của 10.000 VNĐ.";
        }
        if (referenceCode == null
                || referenceCode.trim().length() < 6
                || referenceCode.trim().length() > 64) {
            return "Mã giao dịch phải có từ 6 đến 64 ký tự.";
        }
        if (!referenceCode.trim().matches(
                "[A-Za-z0-9._-]+")) {
            return "Mã giao dịch chỉ được chứa chữ, số, "
                    + "dấu chấm, gạch ngang hoặc gạch dưới.";
        }
        return null;
    }

    private LockedCustomer lockCustomer(
            Connection connection, int customerId
    ) throws SQLException {
        String sql = """
                SELECT walletBalance, rewardPoints
                FROM customer
                WHERE customerID = ?
                FOR UPDATE
                """;
        try (PreparedStatement statement =
                     connection.prepareStatement(sql)) {
            statement.setInt(1, customerId);
            try (ResultSet resultSet = statement.executeQuery()) {
                if (!resultSet.next()) return null;
                return new LockedCustomer(
                        resultSet.getDouble("walletBalance"),
                        resultSet.getInt("rewardPoints")
                );
            }
        }
    }

    private void insertReceipt(
            Connection connection,
            int customerId,
            String paymentMethod,
            String referenceCode,
            long moneyVnd,
            int xuReceived,
            LocalDateTime now
    ) throws SQLException {
        String sql = """
                INSERT INTO topup_receipt(
                    customerID,
                    paymentMethod,
                    referenceCode,
                    moneyVnd,
                    xuAmount,
                    status,
                    createdAt
                ) VALUES (?, ?, ?, ?, ?, 'SUCCESS', ?)
                """;
        try (PreparedStatement statement =
                     connection.prepareStatement(sql)) {
            statement.setInt(1, customerId);
            statement.setString(2, paymentMethod);
            statement.setString(3, referenceCode);
            statement.setLong(4, moneyVnd);
            statement.setInt(5, xuReceived);
            statement.setTimestamp(
                    6, Timestamp.valueOf(now));
            statement.executeUpdate();
        }
    }

    private void insertTransactionHistory(
            Connection connection,
            int customerId,
            String paymentMethod,
            String referenceCode,
            int xuReceived,
            LocalDateTime now
    ) throws SQLException {
        String sql = """
                INSERT INTO transactionhistory(
                    customerID,
                    transType,
                    amount,
                    transDate,
                    description
                ) VALUES (?, 'Nạp Xu', ?, ?, ?)
                """;
        try (PreparedStatement statement =
                     connection.prepareStatement(sql)) {
            statement.setInt(1, customerId);
            statement.setInt(2, xuReceived);
            statement.setTimestamp(
                    3, Timestamp.valueOf(now));
            statement.setString(
                    4,
                    "Nạp tiền qua " + paymentMethod
                            + " • Mã " + referenceCode
            );
            statement.executeUpdate();
        }
    }

    private void updateCustomer(
            Connection connection,
            int customerId,
            double walletBalance,
            int rewardPoints,
            String rank
    ) throws SQLException {
        String sql = """
                UPDATE customer
                SET walletBalance = ?,
                    rewardPoints = ?,
                    customerRank = ?
                WHERE customerID = ?
                """;
        try (PreparedStatement statement =
                     connection.prepareStatement(sql)) {
            statement.setDouble(1, walletBalance);
            statement.setInt(2, rewardPoints);
            statement.setString(3, rank);
            statement.setInt(4, customerId);
            statement.executeUpdate();
        }
    }

    private LocalDateTime getVietnamNow(
            Connection connection
    ) throws SQLException {
        String sql = """
                SELECT UTC_TIMESTAMP()
                       + INTERVAL 7 HOUR AS vietnamNow
                """;
        try (Statement statement = connection.createStatement();
             ResultSet resultSet = statement.executeQuery(sql)) {
            if (!resultSet.next()) {
                return LocalDateTime.now();
            }
            return resultSet.getTimestamp(
                    "vietnamNow").toLocalDateTime();
        }
    }

    private TopUpResult failed(String message) {
        return new TopUpResult(
                false,
                message,
                0,
                0,
                RankService.BRONZE,
                0,
                0,
                "",
                ""
        );
    }
}
