package qlchs.service;

import qlchs.dao.DBConnect;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.sql.Types;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Voucher V1 dùng chung cho Manager và E-Library.
 *
 * - Manager chỉ tạo voucher trong hạn mức của hạng thành viên.
 * - Phát hành theo hạng bằng INSERT IGNORE, không thể cấp trùng.
 * - Thanh toán, trừ ví, dùng voucher, cập nhật thư viện và lịch sử giao dịch
 *   chạy trong cùng một transaction.
 * - Khóa bản ghi giúp hai cửa sổ không thể dùng cùng voucher hai lần.
 */
public final class VoucherService {

    public static final String DRAFT = "Bản nháp";
    public static final String ACTIVE = "Đang phát hành";
    public static final String PAUSED = "Tạm dừng";
    public static final String ENDED = "Đã kết thúc";

    private static final String AVAILABLE = "AVAILABLE";
    private static final String USED = "USED";
    private static final String VIETNAM_NOW_SQL =
            "SELECT UTC_TIMESTAMP()+INTERVAL 7 HOUR vietnamNow";

    public record ActionResult(
            boolean success,
            String message,
            int targetId) {
    }

    public record VoucherStats(
            int activeCampaigns,
            int availableWallets,
            int redemptionsThisMonth,
            BigDecimal savingsThisMonth) {
    }

    public record Campaign(
            int campaignId,
            String code,
            String voucherName,
            String description,
            String minimumRank,
            BigDecimal discountPercent,
            BigDecimal maxDiscountXu,
            BigDecimal minimumSpendXu,
            int totalQuota,
            int usedCount,
            int perCustomerLimit,
            boolean autoApply,
            String status,
            LocalDateTime validFrom,
            LocalDateTime validUntil,
            int issuedCount,
            LocalDateTime createdAt) {
    }

    public record Redemption(
            long redemptionId,
            String voucherCode,
            String voucherName,
            String customerName,
            String customerRank,
            BigDecimal orderAmount,
            BigDecimal discountAmount,
            String transactionType,
            LocalDateTime redeemedAt) {
    }

    public record CustomerVoucherSummary(
            int availableCount,
            int usedThisMonth,
            int monthlyLimit,
            String bestVoucherCode,
            LocalDateTime nearestExpiry) {
    }

    public record CommerceResult(
            boolean success,
            String message,
            double chargedXu,
            double voucherDiscountXu,
            String voucherCode,
            double walletBalance,
            int rewardPoints,
            String customerRank,
            long transactionId) {
    }

    private record LockedCustomer(
            BigDecimal wallet,
            int rewardPoints,
            String rank) {
    }

    private record LockedVoucher(
            long customerVoucherId,
            int campaignId,
            String code,
            BigDecimal percent,
            BigDecimal maxDiscount,
            int usedCount,
            int allowedUses) {
    }

    public void ensureSchema() {
        try (Connection connection = DBConnect.getConnection();
             Statement statement = connection.createStatement()) {
            statement.execute("""
                    CREATE TABLE IF NOT EXISTS voucher_campaign (
                        campaignID INT NOT NULL AUTO_INCREMENT,
                        code VARCHAR(24) NOT NULL,
                        voucherName VARCHAR(120) NOT NULL,
                        description VARCHAR(500) NULL,
                        minimumRank VARCHAR(30) NOT NULL DEFAULT 'Đồng',
                        discountPercent DECIMAL(5,2) NOT NULL DEFAULT 5,
                        maxDiscountXu DECIMAL(18,2) NOT NULL DEFAULT 300,
                        minimumSpendXu DECIMAL(18,2) NOT NULL DEFAULT 0,
                        totalQuota INT NOT NULL DEFAULT 100,
                        usedCount INT NOT NULL DEFAULT 0,
                        perCustomerLimit INT NOT NULL DEFAULT 1,
                        autoApply TINYINT(1) NOT NULL DEFAULT 1,
                        status VARCHAR(30) NOT NULL DEFAULT 'Bản nháp',
                        validFrom DATETIME NOT NULL,
                        validUntil DATETIME NOT NULL,
                        createdByManagerID INT NULL,
                        createdAt DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
                        updatedAt DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP
                            ON UPDATE CURRENT_TIMESTAMP,
                        PRIMARY KEY(campaignID),
                        UNIQUE KEY uk_voucher_campaign_code(code),
                        KEY idx_voucher_campaign_state(
                            status, validFrom, validUntil
                        )
                    ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
                      COLLATE=utf8mb4_unicode_ci
                    """);

            statement.execute("""
                    CREATE TABLE IF NOT EXISTS customer_voucher (
                        customerVoucherID BIGINT NOT NULL AUTO_INCREMENT,
                        campaignID INT NOT NULL,
                        customerID INT NOT NULL,
                        status VARCHAR(20) NOT NULL DEFAULT 'AVAILABLE',
                        allowedUses INT NOT NULL DEFAULT 1,
                        usedCount INT NOT NULL DEFAULT 0,
                        issuedByManagerID INT NULL,
                        issuedAt DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
                        lastUsedAt DATETIME NULL,
                        PRIMARY KEY(customerVoucherID),
                        UNIQUE KEY uk_customer_voucher(
                            campaignID, customerID
                        ),
                        KEY idx_customer_voucher_wallet(
                            customerID, status
                        )
                    ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
                      COLLATE=utf8mb4_unicode_ci
                    """);

            statement.execute("""
                    CREATE TABLE IF NOT EXISTS voucher_redemption (
                        redemptionID BIGINT NOT NULL AUTO_INCREMENT,
                        campaignID INT NOT NULL,
                        customerVoucherID BIGINT NOT NULL,
                        customerID INT NOT NULL,
                        transactionID BIGINT NOT NULL,
                        transactionType VARCHAR(40) NOT NULL,
                        orderAmountXu DECIMAL(18,2) NOT NULL,
                        discountAmountXu DECIMAL(18,2) NOT NULL,
                        redeemedAt DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
                        PRIMARY KEY(redemptionID),
                        UNIQUE KEY uk_voucher_transaction(transactionID),
                        KEY idx_voucher_redemption_customer(
                            customerID, redeemedAt
                        ),
                        KEY idx_voucher_redemption_campaign(
                            campaignID, redeemedAt
                        )
                    ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
                      COLLATE=utf8mb4_unicode_ci
                    """);

            statement.execute("""
                    CREATE TABLE IF NOT EXISTS manager_action_log (
                        logID INT NOT NULL AUTO_INCREMENT,
                        managerID INT NULL,
                        actionType VARCHAR(100) NULL,
                        targetTable VARCHAR(100) NULL,
                        targetID INT NULL,
                        description TEXT NULL,
                        createdAt DATETIME DEFAULT CURRENT_TIMESTAMP,
                        PRIMARY KEY(logID)
                    ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
                      COLLATE=utf8mb4_unicode_ci
                    """);

            tryAlter(statement, """
                    ALTER TABLE transactionhistory
                    ADD COLUMN status VARCHAR(30)
                    DEFAULT 'Thành công'
                    """);
            tryAlter(statement, """
                    ALTER TABLE transactionhistory
                    ADD COLUMN channel VARCHAR(30)
                    DEFAULT 'WEB'
                    """);
            tryAlter(statement, """
                    ALTER TABLE transactionhistory
                    ADD COLUMN referenceCode VARCHAR(100) NULL
                    """);
        } catch (SQLException exception) {
            throw new IllegalStateException(
                    "Không thể khởi tạo hệ thống voucher.",
                    exception);
        }
    }

    public VoucherStats loadStats() {
        String sql = """
                SELECT
                  (SELECT COUNT(*)
                   FROM voucher_campaign
                   WHERE status='Đang phát hành'
                     AND validFrom<=UTC_TIMESTAMP()+INTERVAL 7 HOUR
                     AND validUntil>=UTC_TIMESTAMP()+INTERVAL 7 HOUR)
                    activeCampaigns,
                  (SELECT COUNT(*)
                   FROM customer_voucher cv
                   JOIN voucher_campaign vc
                     ON vc.campaignID=cv.campaignID
                   WHERE cv.status='AVAILABLE'
                     AND cv.usedCount<cv.allowedUses
                     AND vc.status='Đang phát hành'
                     AND vc.validUntil>=
                       UTC_TIMESTAMP()+INTERVAL 7 HOUR)
                    availableWallets,
                  (SELECT COUNT(*)
                   FROM voucher_redemption
                   WHERE YEAR(redeemedAt)=YEAR(
                     UTC_TIMESTAMP()+INTERVAL 7 HOUR)
                     AND MONTH(redeemedAt)=MONTH(
                     UTC_TIMESTAMP()+INTERVAL 7 HOUR))
                    redemptionsThisMonth,
                  (SELECT COALESCE(SUM(discountAmountXu),0)
                   FROM voucher_redemption
                   WHERE YEAR(redeemedAt)=YEAR(
                     UTC_TIMESTAMP()+INTERVAL 7 HOUR)
                     AND MONTH(redeemedAt)=MONTH(
                     UTC_TIMESTAMP()+INTERVAL 7 HOUR))
                    savingsThisMonth
                """;
        try (Connection connection = DBConnect.getConnection();
             PreparedStatement statement =
                     connection.prepareStatement(sql);
             ResultSet resultSet = statement.executeQuery()) {
            if (!resultSet.next()) {
                return new VoucherStats(
                        0, 0, 0, BigDecimal.ZERO);
            }
            return new VoucherStats(
                    resultSet.getInt("activeCampaigns"),
                    resultSet.getInt("availableWallets"),
                    resultSet.getInt("redemptionsThisMonth"),
                    safeMoney(
                            resultSet.getBigDecimal(
                                    "savingsThisMonth")));
        } catch (SQLException exception) {
            throw new IllegalStateException(
                    "Không tải được thống kê voucher.",
                    exception);
        }
    }

    public List<Campaign> loadCampaigns(
            String keyword,
            String statusFilter) {
        String cleanKeyword = keyword == null
                ? "" : keyword.trim().toLowerCase(Locale.ROOT);
        String status = statusFilter == null
                || "Tất cả".equalsIgnoreCase(statusFilter)
                ? "" : statusFilter.trim();
        String sql = """
                SELECT vc.*,
                       (SELECT COUNT(*)
                        FROM customer_voucher cv
                        WHERE cv.campaignID=vc.campaignID)
                         issuedCount
                FROM voucher_campaign vc
                WHERE (?='' OR vc.status=?)
                  AND (
                    ?=''
                    OR LOWER(vc.code) LIKE ?
                    OR LOWER(vc.voucherName) LIKE ?
                    OR LOWER(COALESCE(vc.description,'')) LIKE ?
                  )
                ORDER BY
                  CASE vc.status
                    WHEN 'Đang phát hành' THEN 0
                    WHEN 'Bản nháp' THEN 1
                    WHEN 'Tạm dừng' THEN 2
                    ELSE 3
                  END,
                  vc.createdAt DESC
                LIMIT 100
                """;
        try (Connection connection = DBConnect.getConnection();
             PreparedStatement statement =
                     connection.prepareStatement(sql)) {
            String like = "%" + cleanKeyword + "%";
            statement.setString(1, status);
            statement.setString(2, status);
            statement.setString(3, cleanKeyword);
            statement.setString(4, like);
            statement.setString(5, like);
            statement.setString(6, like);
            try (ResultSet resultSet = statement.executeQuery()) {
                List<Campaign> result = new ArrayList<>();
                while (resultSet.next()) {
                    result.add(mapCampaign(resultSet));
                }
                return result;
            }
        } catch (SQLException exception) {
            throw new IllegalStateException(
                    "Không tải được chiến dịch voucher.",
                    exception);
        }
    }

    public ActionResult saveCampaign(
            int managerId,
            int campaignId,
            String code,
            String voucherName,
            String description,
            String minimumRank,
            BigDecimal discountPercent,
            BigDecimal maxDiscountXu,
            BigDecimal minimumSpendXu,
            int totalQuota,
            int perCustomerLimit,
            boolean autoApply,
            LocalDateTime validFrom,
            LocalDateTime validUntil) {
        String safeCode = code == null
                ? "" : code.trim().toUpperCase(Locale.ROOT);
        String safeName = voucherName == null
                ? "" : voucherName.trim();
        String rank = normalizeRank(minimumRank);
        BigDecimal percent = safeMoney(discountPercent);
        BigDecimal maxDiscount = safeMoney(maxDiscountXu);
        BigDecimal minimumSpend = safeMoney(minimumSpendXu);

        String validation = validateCampaign(
                safeCode, safeName, rank, percent,
                maxDiscount, minimumSpend,
                totalQuota, perCustomerLimit,
                validFrom, validUntil);
        if (validation != null) {
            return new ActionResult(
                    false, validation, campaignId);
        }

        try (Connection connection = DBConnect.getConnection()) {
            connection.setAutoCommit(false);
            try {
                ensureManagerRole(connection, managerId);
                LocalDateTime now = serverNow(connection);
                int savedId = campaignId;
                if (campaignId > 0) {
                    int alreadyUsed;
                    try (PreparedStatement lock =
                                 connection.prepareStatement("""
                                         SELECT usedCount
                                         FROM voucher_campaign
                                         WHERE campaignID=?
                                         FOR UPDATE
                                         """)) {
                        lock.setInt(1, campaignId);
                        try (ResultSet resultSet =
                                     lock.executeQuery()) {
                            if (!resultSet.next()) {
                                connection.rollback();
                                return new ActionResult(
                                        false,
                                        "Không tìm thấy chiến dịch.",
                                        campaignId);
                            }
                            alreadyUsed =
                                    resultSet.getInt("usedCount");
                        }
                    }
                    if (totalQuota < alreadyUsed) {
                        connection.rollback();
                        return new ActionResult(
                                false,
                                "Tổng lượt không được nhỏ hơn "
                                        + alreadyUsed
                                        + " lượt đã sử dụng.",
                                campaignId);
                    }
                    try (PreparedStatement statement =
                                 connection.prepareStatement("""
                                         UPDATE voucher_campaign
                                         SET code=?, voucherName=?,
                                             description=?,
                                             minimumRank=?,
                                             discountPercent=?,
                                             maxDiscountXu=?,
                                             minimumSpendXu=?,
                                             totalQuota=?,
                                             perCustomerLimit=?,
                                             autoApply=?,
                                             validFrom=?,
                                             validUntil=?
                                         WHERE campaignID=?
                                         """)) {
                        bindCampaign(
                                statement, safeCode, safeName,
                                description, rank, percent,
                                maxDiscount, minimumSpend,
                                totalQuota, perCustomerLimit,
                                autoApply, validFrom, validUntil);
                        statement.setInt(13, campaignId);
                        statement.executeUpdate();
                    }
                } else {
                    try (PreparedStatement statement =
                                 connection.prepareStatement("""
                                         INSERT INTO voucher_campaign(
                                           code, voucherName,
                                           description, minimumRank,
                                           discountPercent,
                                           maxDiscountXu,
                                           minimumSpendXu,
                                           totalQuota,
                                           perCustomerLimit,
                                           autoApply, status,
                                           validFrom, validUntil,
                                           createdByManagerID,
                                           createdAt
                                         ) VALUES(
                                           ?, ?, ?, ?, ?, ?, ?, ?, ?,
                                           ?, 'Bản nháp', ?, ?, ?, ?
                                         )
                                         """,
                                         Statement.RETURN_GENERATED_KEYS)) {
                        bindCampaign(
                                statement, safeCode, safeName,
                                description, rank, percent,
                                maxDiscount, minimumSpend,
                                totalQuota, perCustomerLimit,
                                autoApply, validFrom, validUntil);
                        statement.setInt(13, managerId);
                        statement.setTimestamp(
                                14, Timestamp.valueOf(now));
                        statement.executeUpdate();
                        try (ResultSet keys =
                                     statement.getGeneratedKeys()) {
                            if (!keys.next()) {
                                throw new SQLException(
                                        "Không tạo được mã chiến dịch.");
                            }
                            savedId = keys.getInt(1);
                        }
                    }
                }
                insertManagerLog(
                        connection, managerId,
                        campaignId > 0
                                ? "CAP_NHAT_VOUCHER"
                                : "TAO_VOUCHER",
                        "voucher_campaign", savedId,
                        safeCode + " • " + safeName, now);
                connection.commit();
                return new ActionResult(
                        true,
                        campaignId > 0
                                ? "Đã cập nhật chiến dịch voucher."
                                : "Đã tạo voucher ở trạng thái Bản nháp.",
                        savedId);
            } catch (SQLException exception) {
                connection.rollback();
                if (isDuplicate(exception)) {
                    return new ActionResult(
                            false,
                            "Mã voucher đã tồn tại.",
                            campaignId);
                }
                throw exception;
            } finally {
                connection.setAutoCommit(true);
            }
        } catch (Exception exception) {
            throw new IllegalStateException(
                    "Không thể lưu chiến dịch voucher.",
                    exception);
        }
    }

    public ActionResult publishCampaign(
            int managerId,
            int campaignId) {
        try (Connection connection = DBConnect.getConnection()) {
            connection.setAutoCommit(false);
            try {
                ensureManagerRole(connection, managerId);
                LocalDateTime now = serverNow(connection);
                Campaign campaign =
                        lockCampaign(connection, campaignId);
                if (campaign == null) {
                    connection.rollback();
                    return new ActionResult(
                            false,
                            "Không tìm thấy chiến dịch.",
                            campaignId);
                }
                if (!campaign.validUntil().isAfter(now)) {
                    updateCampaignStatus(
                            connection, campaignId, ENDED);
                    connection.commit();
                    return new ActionResult(
                            false,
                            "Voucher đã quá hạn phát hành.",
                            campaignId);
                }
                updateCampaignStatus(
                        connection, campaignId, ACTIVE);
                int issued;
                try (PreparedStatement statement =
                             connection.prepareStatement("""
                                     INSERT IGNORE INTO customer_voucher(
                                       campaignID, customerID,
                                       status, allowedUses,
                                       usedCount,
                                       issuedByManagerID, issuedAt
                                     )
                                     SELECT ?, c.customerID,
                                            'AVAILABLE', ?, 0, ?, ?
                                     FROM customer c
                                     WHERE
                                       CASE c.customerRank
                                         WHEN 'Kim Cương' THEN 4
                                         WHEN 'Bạch Kim' THEN 3
                                         WHEN 'Vàng' THEN 2
                                         WHEN 'Bạc' THEN 1
                                         ELSE 0
                                       END >= ?
                                     """)) {
                    statement.setInt(1, campaignId);
                    statement.setInt(
                            2, campaign.perCustomerLimit());
                    statement.setInt(3, managerId);
                    statement.setTimestamp(
                            4, Timestamp.valueOf(now));
                    statement.setInt(
                            5,
                            RankService.rankIndex(
                                    campaign.minimumRank()));
                    issued = statement.executeUpdate();
                }
                insertManagerLog(
                        connection, managerId,
                        "PHAT_HANH_VOUCHER",
                        "voucher_campaign", campaignId,
                        campaign.code() + " • cấp mới "
                                + issued + " tài khoản",
                        now);
                connection.commit();
                return new ActionResult(
                        true,
                        issued > 0
                                ? "Đã phát hành cho "
                                + issued + " tài khoản đủ hạng."
                                : "Đã đồng bộ; không có tài khoản "
                                + "mới cần cấp.",
                        campaignId);
            } catch (Exception exception) {
                connection.rollback();
                throw exception;
            } finally {
                connection.setAutoCommit(true);
            }
        } catch (Exception exception) {
            throw new IllegalStateException(
                    "Không thể phát hành voucher.",
                    exception);
        }
    }

    public ActionResult setCampaignStatus(
            int managerId,
            int campaignId,
            String status) {
        String finalStatus =
                PAUSED.equalsIgnoreCase(status)
                        ? PAUSED : ENDED;
        try (Connection connection = DBConnect.getConnection()) {
            connection.setAutoCommit(false);
            try {
                ensureManagerRole(connection, managerId);
                LocalDateTime now = serverNow(connection);
                Campaign campaign =
                        lockCampaign(connection, campaignId);
                if (campaign == null) {
                    connection.rollback();
                    return new ActionResult(
                            false,
                            "Không tìm thấy chiến dịch.",
                            campaignId);
                }
                updateCampaignStatus(
                        connection, campaignId, finalStatus);
                insertManagerLog(
                        connection, managerId,
                        "DOI_TRANG_THAI_VOUCHER",
                        "voucher_campaign", campaignId,
                        campaign.code() + " → " + finalStatus,
                        now);
                connection.commit();
                return new ActionResult(
                        true,
                        "Đã chuyển voucher sang "
                                + finalStatus + ".",
                        campaignId);
            } catch (Exception exception) {
                connection.rollback();
                throw exception;
            } finally {
                connection.setAutoCommit(true);
            }
        } catch (Exception exception) {
            throw new IllegalStateException(
                    "Không thể đổi trạng thái voucher.",
                    exception);
        }
    }

    public List<Redemption> loadRecentRedemptions(
            int limit) {
        int safeLimit = Math.max(1, Math.min(limit, 100));
        String sql = """
                SELECT vr.redemptionID, vc.code,
                       vc.voucherName, c.customerName,
                       c.customerRank, vr.orderAmountXu,
                       vr.discountAmountXu,
                       vr.transactionType, vr.redeemedAt
                FROM voucher_redemption vr
                JOIN voucher_campaign vc
                  ON vc.campaignID=vr.campaignID
                JOIN customer c
                  ON c.customerID=vr.customerID
                ORDER BY vr.redeemedAt DESC
                LIMIT ?
                """;
        try (Connection connection = DBConnect.getConnection();
             PreparedStatement statement =
                     connection.prepareStatement(sql)) {
            statement.setInt(1, safeLimit);
            try (ResultSet resultSet = statement.executeQuery()) {
                List<Redemption> result = new ArrayList<>();
                while (resultSet.next()) {
                    result.add(new Redemption(
                            resultSet.getLong("redemptionID"),
                            resultSet.getString("code"),
                            resultSet.getString("voucherName"),
                            resultSet.getString("customerName"),
                            resultSet.getString("customerRank"),
                            safeMoney(resultSet.getBigDecimal(
                                    "orderAmountXu")),
                            safeMoney(resultSet.getBigDecimal(
                                    "discountAmountXu")),
                            resultSet.getString("transactionType"),
                            toLocalDateTime(resultSet.getTimestamp(
                                    "redeemedAt"))));
                }
                return result;
            }
        } catch (SQLException exception) {
            throw new IllegalStateException(
                    "Không tải được lịch sử dùng voucher.",
                    exception);
        }
    }

    public CustomerVoucherSummary loadCustomerSummary(
            int customerId,
            String customerRank) {
        if (customerId <= 0) {
            return new CustomerVoucherSummary(
                    0, 0,
                    RankService.voucherMonthlyUses(customerRank),
                    null, null);
        }
        String sql = """
                SELECT
                  (SELECT COUNT(*)
                   FROM customer_voucher cv
                   JOIN voucher_campaign vc
                     ON vc.campaignID=cv.campaignID
                   WHERE cv.customerID=?
                     AND cv.status='AVAILABLE'
                     AND cv.usedCount<cv.allowedUses
                     AND vc.status='Đang phát hành'
                     AND vc.validFrom<=
                       UTC_TIMESTAMP()+INTERVAL 7 HOUR
                     AND vc.validUntil>=
                       UTC_TIMESTAMP()+INTERVAL 7 HOUR)
                    availableCount,
                  (SELECT COUNT(*)
                   FROM voucher_redemption
                   WHERE customerID=?
                     AND YEAR(redeemedAt)=YEAR(
                       UTC_TIMESTAMP()+INTERVAL 7 HOUR)
                     AND MONTH(redeemedAt)=MONTH(
                       UTC_TIMESTAMP()+INTERVAL 7 HOUR))
                    usedThisMonth,
                  (SELECT vc.code
                   FROM customer_voucher cv
                   JOIN voucher_campaign vc
                     ON vc.campaignID=cv.campaignID
                   WHERE cv.customerID=?
                     AND cv.status='AVAILABLE'
                     AND cv.usedCount<cv.allowedUses
                     AND vc.status='Đang phát hành'
                     AND vc.validFrom<=
                       UTC_TIMESTAMP()+INTERVAL 7 HOUR
                     AND vc.validUntil>=
                       UTC_TIMESTAMP()+INTERVAL 7 HOUR
                   ORDER BY vc.discountPercent DESC,
                            vc.maxDiscountXu DESC,
                            vc.validUntil
                   LIMIT 1) bestCode,
                  (SELECT MIN(vc.validUntil)
                   FROM customer_voucher cv
                   JOIN voucher_campaign vc
                     ON vc.campaignID=cv.campaignID
                   WHERE cv.customerID=?
                     AND cv.status='AVAILABLE'
                     AND cv.usedCount<cv.allowedUses
                     AND vc.status='Đang phát hành'
                     AND vc.validUntil>=
                       UTC_TIMESTAMP()+INTERVAL 7 HOUR)
                    nearestExpiry
                """;
        try (Connection connection = DBConnect.getConnection();
             PreparedStatement statement =
                     connection.prepareStatement(sql)) {
            statement.setInt(1, customerId);
            statement.setInt(2, customerId);
            statement.setInt(3, customerId);
            statement.setInt(4, customerId);
            try (ResultSet resultSet = statement.executeQuery()) {
                if (!resultSet.next()) {
                    return new CustomerVoucherSummary(
                            0, 0,
                            RankService.voucherMonthlyUses(
                                    customerRank),
                            null, null);
                }
                return new CustomerVoucherSummary(
                        resultSet.getInt("availableCount"),
                        resultSet.getInt("usedThisMonth"),
                        RankService.voucherMonthlyUses(
                                customerRank),
                        resultSet.getString("bestCode"),
                        toLocalDateTime(
                                resultSet.getTimestamp(
                                        "nearestExpiry")));
            }
        } catch (SQLException exception) {
            return new CustomerVoucherSummary(
                    0, 0,
                    RankService.voucherMonthlyUses(customerRank),
                    null, null);
        }
    }

    public CommerceResult processBookCheckout(
            int customerId,
            int bookId,
            double rankDiscountedPrice,
            int rentalHours,
            boolean permanent,
            String transactionDescription) {
        if (customerId <= 0 || bookId <= 0) {
            return failedCommerce(
                    "Tài khoản hoặc sách không hợp lệ.");
        }
        BigDecimal orderAmount = BigDecimal.valueOf(
                        Math.max(0, rankDiscountedPrice))
                .setScale(0, RoundingMode.HALF_UP);
        if (orderAmount.signum() <= 0) {
            return failedCommerce(
                    "Giá sách không hợp lệ.");
        }

        try (Connection connection = DBConnect.getConnection()) {
            connection.setAutoCommit(false);
            try {
                LocalDateTime now = serverNow(connection);
                LockedCustomer customer =
                        lockCustomer(connection, customerId);
                if (customer == null) {
                    connection.rollback();
                    return failedCommerce(
                            "Không tìm thấy tài khoản Khách hàng.");
                }
                ensureBook(connection, bookId);

                int monthlyUsed =
                        countMonthlyRedemptions(
                                connection, customerId, now);
                int monthlyLimit =
                        RankService.voucherMonthlyUses(
                                customer.rank());
                LockedVoucher voucher =
                        monthlyUsed < monthlyLimit
                        ? lockBestVoucher(
                                connection, customerId,
                                customer.rank(), orderAmount, now)
                        : null;

                BigDecimal voucherDiscount =
                        calculateVoucherDiscount(
                                voucher, customer.rank(),
                                orderAmount);
                BigDecimal charged =
                        orderAmount.subtract(voucherDiscount)
                                .max(BigDecimal.ZERO)
                                .setScale(
                                        0, RoundingMode.HALF_UP);
                if (customer.wallet().compareTo(charged) < 0) {
                    connection.rollback();
                    return failedCommerce(
                            "Ví chưa đủ Xu để hoàn tất giao dịch.");
                }

                int earnedExp = permanent
                        ? Math.max(
                                10,
                                charged.divide(
                                        BigDecimal.valueOf(80),
                                        0,
                                        RoundingMode.HALF_UP)
                                        .intValue())
                        : Math.max(
                                3,
                                charged.divide(
                                        BigDecimal.valueOf(100),
                                        0,
                                        RoundingMode.HALF_UP)
                                        .intValue());
                int newPoints =
                        customer.rewardPoints() + earnedExp;
                double lifetimeTopup =
                        MembershipService.loadLifetimeTopupXu(
                                connection, customerId);
                String newRank = RankService.rankFor(
                        newPoints, lifetimeTopup);
                BigDecimal newWallet =
                        customer.wallet().subtract(charged);

                updateCustomer(
                        connection, customerId, newWallet,
                        newPoints, newRank);
                upsertLibrary(
                        connection, customerId, bookId,
                        rentalHours, permanent, now);

                String voucherSuffix = voucher == null
                        ? ""
                        : " • Voucher " + voucher.code()
                        + " giảm "
                        + formatPlain(voucherDiscount) + " Xu";
                long transactionId = insertTransaction(
                        connection,
                        customerId,
                        permanent ? "Mua Sách" : "Thuê Sách",
                        charged,
                        safeDescription(
                                safeDescription(
                                        transactionDescription)
                                        + voucherSuffix),
                        bookReference(
                                now, customerId, bookId),
                        now);

                if (voucher != null
                        && voucherDiscount.signum() > 0) {
                    consumeVoucher(
                            connection, customerId,
                            voucher, transactionId,
                            permanent ? "Mua Sách" : "Thuê Sách",
                            orderAmount, voucherDiscount, now);
                }

                connection.commit();
                return new CommerceResult(
                        true,
                        voucher == null
                                || voucherDiscount.signum() <= 0
                                ? "Giao dịch thành công."
                                : "Đã tự động áp dụng voucher "
                                + voucher.code() + ".",
                        charged.doubleValue(),
                        voucherDiscount.doubleValue(),
                        voucher == null
                                ? null : voucher.code(),
                        newWallet.doubleValue(),
                        newPoints,
                        newRank,
                        transactionId);
            } catch (Exception exception) {
                connection.rollback();
                throw exception;
            } finally {
                connection.setAutoCommit(true);
            }
        } catch (Exception exception) {
            exception.printStackTrace();
            return failedCommerce(
                    "Chưa thể hoàn tất giao dịch. "
                            + "Vui lòng thử lại.");
        }
    }

    private String validateCampaign(
            String code,
            String name,
            String rank,
            BigDecimal percent,
            BigDecimal maxDiscount,
            BigDecimal minimumSpend,
            int totalQuota,
            int perCustomerLimit,
            LocalDateTime validFrom,
            LocalDateTime validUntil) {
        if (!code.matches("[A-Z0-9_-]{4,24}")) {
            return "Mã voucher cần 4–24 ký tự: "
                    + "chữ in hoa, số, _ hoặc -.";
        }
        if (name.length() < 3 || name.length() > 120) {
            return "Tên voucher phải có từ 3 đến 120 ký tự.";
        }
        int maxPercent =
                RankService.voucherMaxPercent(rank);
        int maxXu = RankService.voucherMaxXu(rank);
        if (percent.signum() <= 0
                || percent.compareTo(
                BigDecimal.valueOf(maxPercent)) > 0) {
            return "Hạng " + rank
                    + " chỉ cho phép voucher tối đa "
                    + maxPercent + "%.";
        }
        if (maxDiscount.signum() <= 0
                || maxDiscount.compareTo(
                BigDecimal.valueOf(maxXu)) > 0) {
            return "Hạng " + rank
                    + " chỉ cho phép giảm tối đa "
                    + maxXu + " Xu.";
        }
        if (minimumSpend.signum() < 0) {
            return "Giá trị tối thiểu không được âm.";
        }
        if (totalQuota < 1 || totalQuota > 1_000_000) {
            return "Tổng lượt dùng phải từ 1 đến 1.000.000.";
        }
        int monthlyLimit =
                RankService.voucherMonthlyUses(rank);
        if (perCustomerLimit < 1
                || perCustomerLimit > monthlyLimit) {
            return "Hạng " + rank + " được dùng tối đa "
                    + monthlyLimit + " voucher mỗi tháng.";
        }
        if (validFrom == null || validUntil == null
                || !validUntil.isAfter(validFrom)) {
            return "Thời gian kết thúc phải sau thời gian bắt đầu.";
        }
        return null;
    }

    private void bindCampaign(
            PreparedStatement statement,
            String code,
            String name,
            String description,
            String rank,
            BigDecimal percent,
            BigDecimal maxDiscount,
            BigDecimal minimumSpend,
            int totalQuota,
            int perCustomerLimit,
            boolean autoApply,
            LocalDateTime validFrom,
            LocalDateTime validUntil) throws SQLException {
        statement.setString(1, code);
        statement.setString(2, name);
        statement.setString(
                3, trimToNull(description));
        statement.setString(4, rank);
        statement.setBigDecimal(5, percent);
        statement.setBigDecimal(6, maxDiscount);
        statement.setBigDecimal(7, minimumSpend);
        statement.setInt(8, totalQuota);
        statement.setInt(9, perCustomerLimit);
        statement.setBoolean(10, autoApply);
        statement.setTimestamp(
                11, Timestamp.valueOf(validFrom));
        statement.setTimestamp(
                12, Timestamp.valueOf(validUntil));
    }

    private Campaign lockCampaign(
            Connection connection,
            int campaignId) throws SQLException {
        String sql = """
                SELECT vc.*,
                       (SELECT COUNT(*)
                        FROM customer_voucher cv
                        WHERE cv.campaignID=vc.campaignID)
                         issuedCount
                FROM voucher_campaign vc
                WHERE vc.campaignID=?
                FOR UPDATE
                """;
        try (PreparedStatement statement =
                     connection.prepareStatement(sql)) {
            statement.setInt(1, campaignId);
            try (ResultSet resultSet =
                         statement.executeQuery()) {
                return resultSet.next()
                        ? mapCampaign(resultSet) : null;
            }
        }
    }

    private Campaign mapCampaign(
            ResultSet resultSet) throws SQLException {
        return new Campaign(
                resultSet.getInt("campaignID"),
                resultSet.getString("code"),
                resultSet.getString("voucherName"),
                resultSet.getString("description"),
                resultSet.getString("minimumRank"),
                safeMoney(resultSet.getBigDecimal(
                        "discountPercent")),
                safeMoney(resultSet.getBigDecimal(
                        "maxDiscountXu")),
                safeMoney(resultSet.getBigDecimal(
                        "minimumSpendXu")),
                resultSet.getInt("totalQuota"),
                resultSet.getInt("usedCount"),
                resultSet.getInt("perCustomerLimit"),
                resultSet.getBoolean("autoApply"),
                resultSet.getString("status"),
                toLocalDateTime(resultSet.getTimestamp(
                        "validFrom")),
                toLocalDateTime(resultSet.getTimestamp(
                        "validUntil")),
                resultSet.getInt("issuedCount"),
                toLocalDateTime(resultSet.getTimestamp(
                        "createdAt")));
    }

    private LockedCustomer lockCustomer(
            Connection connection,
            int customerId) throws SQLException {
        try (PreparedStatement statement =
                     connection.prepareStatement("""
                             SELECT walletBalance,
                                    rewardPoints,
                                    customerRank
                             FROM customer
                             WHERE customerID=?
                             FOR UPDATE
                             """)) {
            statement.setInt(1, customerId);
            try (ResultSet resultSet =
                         statement.executeQuery()) {
                if (!resultSet.next()) return null;
                return new LockedCustomer(
                        safeMoney(resultSet.getBigDecimal(
                                "walletBalance")),
                        resultSet.getInt("rewardPoints"),
                        normalizeRank(resultSet.getString(
                                "customerRank")));
            }
        }
    }

    private LockedVoucher lockBestVoucher(
            Connection connection,
            int customerId,
            String customerRank,
            BigDecimal orderAmount,
            LocalDateTime now) throws SQLException {
        String sql = """
                SELECT cv.customerVoucherID,
                       cv.usedCount walletUsed,
                       cv.allowedUses,
                       vc.campaignID, vc.code,
                       vc.discountPercent,
                       vc.maxDiscountXu
                FROM customer_voucher cv
                JOIN voucher_campaign vc
                  ON vc.campaignID=cv.campaignID
                WHERE cv.customerID=?
                  AND cv.status='AVAILABLE'
                  AND cv.usedCount<cv.allowedUses
                  AND vc.status='Đang phát hành'
                  AND vc.autoApply=1
                  AND vc.validFrom<=?
                  AND vc.validUntil>=?
                  AND vc.usedCount<vc.totalQuota
                  AND vc.minimumSpendXu<=?
                  AND
                    CASE ?
                      WHEN 'Kim Cương' THEN 4
                      WHEN 'Bạch Kim' THEN 3
                      WHEN 'Vàng' THEN 2
                      WHEN 'Bạc' THEN 1
                      ELSE 0
                    END >=
                    CASE vc.minimumRank
                      WHEN 'Kim Cương' THEN 4
                      WHEN 'Bạch Kim' THEN 3
                      WHEN 'Vàng' THEN 2
                      WHEN 'Bạc' THEN 1
                      ELSE 0
                    END
                ORDER BY
                  LEAST(
                    ?*vc.discountPercent/100,
                    vc.maxDiscountXu
                  ) DESC,
                  vc.validUntil,
                  vc.campaignID
                LIMIT 1
                FOR UPDATE
                """;
        try (PreparedStatement statement =
                     connection.prepareStatement(sql)) {
            statement.setInt(1, customerId);
            statement.setTimestamp(
                    2, Timestamp.valueOf(now));
            statement.setTimestamp(
                    3, Timestamp.valueOf(now));
            statement.setBigDecimal(4, orderAmount);
            statement.setString(5, customerRank);
            statement.setBigDecimal(6, orderAmount);
            try (ResultSet resultSet =
                         statement.executeQuery()) {
                if (!resultSet.next()) return null;
                return new LockedVoucher(
                        resultSet.getLong(
                                "customerVoucherID"),
                        resultSet.getInt("campaignID"),
                        resultSet.getString("code"),
                        safeMoney(resultSet.getBigDecimal(
                                "discountPercent")),
                        safeMoney(resultSet.getBigDecimal(
                                "maxDiscountXu")),
                        resultSet.getInt("walletUsed"),
                        resultSet.getInt("allowedUses"));
            }
        }
    }

    private BigDecimal calculateVoucherDiscount(
            LockedVoucher voucher,
            String customerRank,
            BigDecimal orderAmount) {
        if (voucher == null) return BigDecimal.ZERO;
        BigDecimal allowedPercent = BigDecimal.valueOf(
                RankService.voucherMaxPercent(customerRank));
        BigDecimal effectivePercent =
                voucher.percent().min(allowedPercent);
        BigDecimal allowedMax = BigDecimal.valueOf(
                RankService.voucherMaxXu(customerRank));
        BigDecimal effectiveMax =
                voucher.maxDiscount().min(allowedMax);
        return orderAmount
                .multiply(effectivePercent)
                .divide(
                        BigDecimal.valueOf(100),
                        0, RoundingMode.HALF_UP)
                .min(effectiveMax)
                .min(orderAmount)
                .max(BigDecimal.ZERO);
    }

    private void consumeVoucher(
            Connection connection,
            int customerId,
            LockedVoucher voucher,
            long transactionId,
            String transactionType,
            BigDecimal orderAmount,
            BigDecimal discount,
            LocalDateTime now) throws SQLException {
        try (PreparedStatement campaign =
                     connection.prepareStatement("""
                             UPDATE voucher_campaign
                             SET usedCount=usedCount+1
                             WHERE campaignID=?
                               AND usedCount<totalQuota
                             """)) {
            campaign.setInt(1, voucher.campaignId());
            if (campaign.executeUpdate() != 1) {
                throw new SQLException(
                        "Voucher vừa hết lượt sử dụng.");
            }
        }
        int nextUsed = voucher.usedCount() + 1;
        try (PreparedStatement wallet =
                     connection.prepareStatement("""
                             UPDATE customer_voucher
                             SET usedCount=?,
                                 status=?,
                                 lastUsedAt=?
                             WHERE customerVoucherID=?
                               AND usedCount=?
                             """)) {
            wallet.setInt(1, nextUsed);
            wallet.setString(
                    2,
                    nextUsed >= voucher.allowedUses()
                            ? USED : AVAILABLE);
            wallet.setTimestamp(
                    3, Timestamp.valueOf(now));
            wallet.setLong(
                    4, voucher.customerVoucherId());
            wallet.setInt(5, voucher.usedCount());
            if (wallet.executeUpdate() != 1) {
                throw new SQLException(
                        "Voucher đã được dùng ở phiên khác.");
            }
        }
        try (PreparedStatement redemption =
                     connection.prepareStatement("""
                             INSERT INTO voucher_redemption(
                               campaignID, customerVoucherID,
                               customerID, transactionID,
                               transactionType, orderAmountXu,
                               discountAmountXu, redeemedAt
                             ) VALUES(?, ?, ?, ?, ?, ?, ?, ?)
                             """)) {
            redemption.setInt(1, voucher.campaignId());
            redemption.setLong(
                    2, voucher.customerVoucherId());
            redemption.setInt(3, customerId);
            redemption.setLong(4, transactionId);
            redemption.setString(5, transactionType);
            redemption.setBigDecimal(6, orderAmount);
            redemption.setBigDecimal(7, discount);
            redemption.setTimestamp(
                    8, Timestamp.valueOf(now));
            redemption.executeUpdate();
        }
    }

    private void updateCustomer(
            Connection connection,
            int customerId,
            BigDecimal wallet,
            int rewardPoints,
            String rank) throws SQLException {
        try (PreparedStatement statement =
                     connection.prepareStatement("""
                             UPDATE customer
                             SET walletBalance=?,
                                 rewardPoints=?,
                                 customerRank=?
                             WHERE customerID=?
                             """)) {
            statement.setBigDecimal(1, wallet);
            statement.setInt(2, rewardPoints);
            statement.setString(3, rank);
            statement.setInt(4, customerId);
            if (statement.executeUpdate() != 1) {
                throw new SQLException(
                        "Không cập nhật được ví Khách hàng.");
            }
        }
    }

    private void upsertLibrary(
            Connection connection,
            int customerId,
            int bookId,
            int rentalHours,
            boolean permanent,
            LocalDateTime now) throws SQLException {
        Integer libraryId = null;
        String oldStatus = null;
        try (PreparedStatement lock =
                     connection.prepareStatement("""
                             SELECT id, status
                             FROM mylibrary
                             WHERE customerID=? AND bookID=?
                             ORDER BY id DESC
                             LIMIT 1
                             FOR UPDATE
                             """)) {
            lock.setInt(1, customerId);
            lock.setInt(2, bookId);
            try (ResultSet resultSet =
                         lock.executeQuery()) {
                if (resultSet.next()) {
                    libraryId = resultSet.getInt("id");
                    oldStatus = resultSet.getString("status");
                }
            }
        }
        if (!permanent
                && "BOUGHT".equalsIgnoreCase(oldStatus)) {
            throw new SQLException(
                    "Sách đã thuộc sở hữu vĩnh viễn.");
        }
        Timestamp expiry = permanent
                ? null
                : Timestamp.valueOf(
                now.plusHours(Math.max(1, rentalHours)));
        if (libraryId == null) {
            try (PreparedStatement statement =
                         connection.prepareStatement("""
                                 INSERT INTO mylibrary(
                                   customerID, bookID,
                                   unlockDate, status, expiryDate
                                 ) VALUES(?, ?, ?, ?, ?)
                                 """)) {
                statement.setInt(1, customerId);
                statement.setInt(2, bookId);
                statement.setTimestamp(
                        3, Timestamp.valueOf(now));
                statement.setString(
                        4, permanent ? "BOUGHT" : "RENTED");
                if (expiry == null) {
                    statement.setNull(5, Types.TIMESTAMP);
                } else {
                    statement.setTimestamp(5, expiry);
                }
                statement.executeUpdate();
            }
        } else {
            try (PreparedStatement statement =
                         connection.prepareStatement("""
                                 UPDATE mylibrary
                                 SET unlockDate=?, status=?,
                                     expiryDate=?
                                 WHERE id=?
                                 """)) {
                statement.setTimestamp(
                        1, Timestamp.valueOf(now));
                statement.setString(
                        2, permanent ? "BOUGHT" : "RENTED");
                if (expiry == null) {
                    statement.setNull(3, Types.TIMESTAMP);
                } else {
                    statement.setTimestamp(3, expiry);
                }
                statement.setInt(4, libraryId);
                statement.executeUpdate();
            }
        }
    }

    private long insertTransaction(
            Connection connection,
            int customerId,
            String type,
            BigDecimal amount,
            String description,
            String reference,
            LocalDateTime now) throws SQLException {
        try (PreparedStatement statement =
                     connection.prepareStatement("""
                             INSERT INTO transactionhistory(
                               customerID, transType, amount,
                               transDate, description,
                               status, channel, referenceCode
                             ) VALUES(
                               ?, ?, ?, ?, ?,
                               'Thành công', 'WEB', ?
                             )
                             """,
                             Statement.RETURN_GENERATED_KEYS)) {
            statement.setInt(1, customerId);
            statement.setString(2, type);
            statement.setBigDecimal(3, amount);
            statement.setTimestamp(
                    4, Timestamp.valueOf(now));
            statement.setString(5, description);
            statement.setString(6, reference);
            statement.executeUpdate();
            try (ResultSet keys =
                         statement.getGeneratedKeys()) {
                if (!keys.next()) {
                    throw new SQLException(
                            "Không tạo được lịch sử giao dịch.");
                }
                return keys.getLong(1);
            }
        }
    }

    private int countMonthlyRedemptions(
            Connection connection,
            int customerId,
            LocalDateTime now) throws SQLException {
        try (PreparedStatement statement =
                     connection.prepareStatement("""
                             SELECT COUNT(*)
                             FROM voucher_redemption
                             WHERE customerID=?
                               AND YEAR(redeemedAt)=?
                               AND MONTH(redeemedAt)=?
                             """)) {
            statement.setInt(1, customerId);
            statement.setInt(2, now.getYear());
            statement.setInt(3, now.getMonthValue());
            try (ResultSet resultSet =
                         statement.executeQuery()) {
                return resultSet.next()
                        ? resultSet.getInt(1) : 0;
            }
        }
    }

    private void ensureBook(
            Connection connection,
            int bookId) throws SQLException {
        try (PreparedStatement statement =
                     connection.prepareStatement(
                             "SELECT 1 FROM book WHERE bookID=?")) {
            statement.setInt(1, bookId);
            try (ResultSet resultSet =
                         statement.executeQuery()) {
                if (!resultSet.next()) {
                    throw new SQLException(
                            "Không tìm thấy sách.");
                }
            }
        }
    }

    private void ensureManagerRole(
            Connection connection,
            int managerId) throws SQLException {
        if (managerId <= 0) {
            throw new SQLException(
                    "Phiên Manager không hợp lệ.");
        }
        try (PreparedStatement statement =
                     connection.prepareStatement("""
                             SELECT role,
                                    COALESCE(
                                      status,
                                      'Đang làm việc') status
                             FROM employee
                             WHERE employeeID=?
                             """)) {
            statement.setInt(1, managerId);
            try (ResultSet resultSet =
                         statement.executeQuery()) {
                if (!resultSet.next()) {
                    throw new SQLException(
                            "Không tìm thấy tài khoản Manager.");
                }
                String role = resultSet.getString("role");
                String normalized = role == null
                        ? "" : role.toLowerCase(Locale.ROOT);
                boolean manager =
                        normalized.contains("manager")
                        || normalized.contains("quản lý")
                        || normalized.contains("quan ly");
                boolean admin =
                        normalized.contains("admin")
                        || normalized.contains("quản trị")
                        || normalized.contains("quan tri");
                if (!manager || admin) {
                    throw new SQLException(
                            "Chỉ Manager được quản lý voucher.");
                }
                if (!"Đang làm việc".equalsIgnoreCase(
                        resultSet.getString("status"))) {
                    throw new SQLException(
                            "Tài khoản Manager đã ngừng hoạt động.");
                }
            }
        }
    }

    private void updateCampaignStatus(
            Connection connection,
            int campaignId,
            String status) throws SQLException {
        try (PreparedStatement statement =
                     connection.prepareStatement("""
                             UPDATE voucher_campaign
                             SET status=?
                             WHERE campaignID=?
                             """)) {
            statement.setString(1, status);
            statement.setInt(2, campaignId);
            if (statement.executeUpdate() != 1) {
                throw new SQLException(
                        "Không cập nhật được chiến dịch.");
            }
        }
    }

    private void insertManagerLog(
            Connection connection,
            int managerId,
            String action,
            String targetTable,
            int targetId,
            String description,
            LocalDateTime now) throws SQLException {
        try (PreparedStatement statement =
                     connection.prepareStatement("""
                             INSERT INTO manager_action_log(
                               managerID, actionType,
                               targetTable, targetID,
                               description, createdAt
                             ) VALUES(?, ?, ?, ?, ?, ?)
                             """)) {
            statement.setInt(1, managerId);
            statement.setString(2, action);
            statement.setString(3, targetTable);
            statement.setInt(4, targetId);
            statement.setString(5, description);
            statement.setTimestamp(
                    6, Timestamp.valueOf(now));
            statement.executeUpdate();
        }
    }

    private LocalDateTime serverNow(
            Connection connection) throws SQLException {
        try (PreparedStatement statement =
                     connection.prepareStatement(
                             VIETNAM_NOW_SQL);
             ResultSet resultSet = statement.executeQuery()) {
            if (!resultSet.next()) {
                throw new SQLException(
                        "Không lấy được giờ máy chủ.");
            }
            return resultSet.getTimestamp(
                    "vietnamNow").toLocalDateTime();
        }
    }

    private String normalizeRank(String rank) {
        if (RankService.DIAMOND.equalsIgnoreCase(rank)) {
            return RankService.DIAMOND;
        }
        if (RankService.PLATINUM.equalsIgnoreCase(rank)) {
            return RankService.PLATINUM;
        }
        if (RankService.GOLD.equalsIgnoreCase(rank)) {
            return RankService.GOLD;
        }
        if (RankService.SILVER.equalsIgnoreCase(rank)) {
            return RankService.SILVER;
        }
        return RankService.BRONZE;
    }

    private BigDecimal safeMoney(BigDecimal value) {
        return value == null ? BigDecimal.ZERO : value;
    }

    private String trimToNull(String value) {
        return value == null || value.trim().isBlank()
                ? null : value.trim();
    }

    private LocalDateTime toLocalDateTime(
            Timestamp value) {
        return value == null
                ? null : value.toLocalDateTime();
    }

    private boolean isDuplicate(SQLException exception) {
        return "23000".equals(exception.getSQLState())
                || exception.getErrorCode() == 1062
                || (exception.getMessage() != null
                && exception.getMessage()
                .toLowerCase(Locale.ROOT)
                .contains("duplicate"));
    }

    private String safeDescription(String value) {
        String safe = value == null
                ? "Giao dịch sách" : value.trim();
        return safe.length() <= 210
                ? safe : safe.substring(0, 210);
    }

    private String bookReference(
            LocalDateTime now,
            int customerId,
            int bookId) {
        return "BOOK-"
                + now.format(DateTimeFormatter.ofPattern(
                "yyyyMMddHHmmss"))
                + "-" + customerId + "-" + bookId
                + "-" + Math.floorMod(
                System.nanoTime(), 100_000);
    }

    private String formatPlain(BigDecimal value) {
        return safeMoney(value)
                .setScale(0, RoundingMode.HALF_UP)
                .toPlainString();
    }

    private CommerceResult failedCommerce(String message) {
        return new CommerceResult(
                false, message, 0, 0,
                null, 0, 0,
                RankService.BRONZE, -1);
    }

    private void tryAlter(
            Statement statement,
            String sql) {
        try {
            statement.execute(sql);
        } catch (SQLException ignored) {
        }
    }
}
