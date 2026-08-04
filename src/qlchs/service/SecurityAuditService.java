package qlchs.service;

import qlchs.dao.DBConnect;

import java.net.InetAddress;
import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Nhật ký bảo mật dạng append-only.
 *
 * Không có API xóa/sửa log. Mật khẩu và dữ liệu nhạy cảm không được truyền
 * vào description/oldValue/newValue.
 */
public final class SecurityAuditService {

    public static final String INFO = "INFO";
    public static final String WARNING = "WARNING";
    public static final String CRITICAL = "CRITICAL";
    public static final String SUCCESS = "SUCCESS";
    public static final String FAILED = "FAILED";

    public record AuditEvent(
            long logId,
            Integer actorEmployeeId,
            String actorUsername,
            String actorRole,
            String actionType,
            String module,
            String targetType,
            String targetId,
            String description,
            String oldValue,
            String newValue,
            String severity,
            String resultStatus,
            String deviceName,
            LocalDateTime createdAt) {
    }

    public record AuditStats(
            long failedLogins24h,
            long criticalEvents7d,
            long accountChanges30d,
            long totalEvents30d) {
    }

    public void ensureSchema() {
        try (Connection connection = DBConnect.getConnection();
             Statement statement = connection.createStatement()) {
            tryAlter(statement, """
                    ALTER TABLE admin
                    MODIFY COLUMN password VARCHAR(255) NOT NULL
                    """);
            tryAlter(statement, """
                    ALTER TABLE admin
                    ADD COLUMN failedLoginCount INT NOT NULL DEFAULT 0
                    """);
            tryAlter(statement, """
                    ALTER TABLE admin
                    ADD COLUMN lockedUntil DATETIME NULL
                    """);
            tryAlter(statement, """
                    ALTER TABLE admin
                    ADD COLUMN lastLoginAt DATETIME NULL
                    """);
            tryAlter(statement, """
                    ALTER TABLE admin
                    ADD COLUMN passwordChangedAt DATETIME NULL
                    """);
            tryAlter(statement, """
                    ALTER TABLE admin
                    ADD COLUMN sessionVersion INT NOT NULL DEFAULT 0
                    """);
            tryAlter(statement, """
                    ALTER TABLE employee
                    ADD COLUMN updatedAt DATETIME NOT NULL
                    DEFAULT CURRENT_TIMESTAMP
                    ON UPDATE CURRENT_TIMESTAMP
                    """);

            statement.execute("""
                    CREATE TABLE IF NOT EXISTS security_audit_log (
                        logID BIGINT NOT NULL AUTO_INCREMENT,
                        actorEmployeeID INT NULL,
                        actorUsername VARCHAR(100) NULL,
                        actorRole VARCHAR(30) NULL,
                        actionType VARCHAR(80) NOT NULL,
                        module VARCHAR(50) NOT NULL,
                        targetType VARCHAR(60) NULL,
                        targetID VARCHAR(80) NULL,
                        description VARCHAR(500) NOT NULL,
                        oldValue TEXT NULL,
                        newValue TEXT NULL,
                        severity VARCHAR(20) NOT NULL DEFAULT 'INFO',
                        resultStatus VARCHAR(20) NOT NULL DEFAULT 'SUCCESS',
                        deviceName VARCHAR(160) NULL,
                        createdAt DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
                        PRIMARY KEY(logID),
                        KEY idx_security_audit_time(createdAt),
                        KEY idx_security_audit_actor(actorEmployeeID),
                        KEY idx_security_audit_module(module),
                        KEY idx_security_audit_severity(severity),
                        KEY idx_security_audit_action(actionType)
                    ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
                      COLLATE=utf8mb4_unicode_ci
                    """);

            statement.execute("""
                    CREATE TABLE IF NOT EXISTS system_setting (
                        settingKey VARCHAR(100) NOT NULL,
                        settingValue VARCHAR(1000) NULL,
                        description VARCHAR(255) NULL,
                        updatedByEmployeeID INT NULL,
                        updatedAt DATETIME NOT NULL
                            DEFAULT CURRENT_TIMESTAMP
                            ON UPDATE CURRENT_TIMESTAMP,
                        PRIMARY KEY(settingKey)
                    ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
                      COLLATE=utf8mb4_unicode_ci
                    """);
        } catch (SQLException exception) {
            throw new IllegalStateException(
                    "Không thể khởi tạo lớp bảo mật Admin.",
                    exception);
        }
    }

    public void record(
            Integer actorEmployeeId,
            String actorUsername,
            String actorRole,
            String actionType,
            String module,
            String targetType,
            String targetId,
            String description,
            String oldValue,
            String newValue,
            String severity,
            String resultStatus) {
        String sql = """
                INSERT INTO security_audit_log(
                  actorEmployeeID, actorUsername, actorRole,
                  actionType, module, targetType, targetID,
                  description, oldValue, newValue,
                  severity, resultStatus, deviceName, createdAt
                ) VALUES(?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?,
                         UTC_TIMESTAMP()+INTERVAL 7 HOUR)
                """;
        try (Connection connection = DBConnect.getConnection();
             PreparedStatement statement =
                     connection.prepareStatement(sql)) {
            if (actorEmployeeId == null
                    || actorEmployeeId <= 0) {
                statement.setNull(1, java.sql.Types.INTEGER);
            } else {
                statement.setInt(1, actorEmployeeId);
            }
            statement.setString(2, trim(actorUsername, 100));
            statement.setString(3, trim(actorRole, 30));
            statement.setString(
                    4, required(actionType, "UNKNOWN", 80));
            statement.setString(
                    5, required(module, "SYSTEM", 50));
            statement.setString(6, trim(targetType, 60));
            statement.setString(7, trim(targetId, 80));
            statement.setString(
                    8, required(description, "Không có mô tả", 500));
            statement.setString(9, trim(oldValue, 4000));
            statement.setString(10, trim(newValue, 4000));
            statement.setString(
                    11, normalizeSeverity(severity));
            statement.setString(
                    12,
                    FAILED.equalsIgnoreCase(resultStatus)
                            ? FAILED : SUCCESS);
            statement.setString(13, deviceName());
            statement.executeUpdate();
        } catch (SQLException exception) {
            exception.printStackTrace();
        }
    }

    public void recordLoginAttempt(
            String username,
            boolean success,
            String reason) {
        Integer employeeId = null;
        String role = null;
        try (Connection connection = DBConnect.getConnection();
             PreparedStatement statement =
                     connection.prepareStatement("""
                             SELECT e.employeeID, e.role
                             FROM admin a
                             LEFT JOIN employee e
                               ON e.adminID=a.adminID
                             WHERE a.username=?
                             LIMIT 1
                             """)) {
            statement.setString(1, username);
            try (ResultSet resultSet =
                         statement.executeQuery()) {
                if (resultSet.next()) {
                    int id = resultSet.getInt("employeeID");
                    employeeId = resultSet.wasNull()
                            ? null : id;
                    role = resultSet.getString("role");
                }
            }
        } catch (SQLException ignored) {
        }
        record(
                employeeId,
                username,
                role,
                success ? "LOGIN_SUCCESS" : "LOGIN_FAILED",
                "AUTHENTICATION",
                "INTERNAL_ACCOUNT",
                username,
                success
                        ? "Đăng nhập nội bộ thành công."
                        : "Đăng nhập nội bộ thất bại: "
                        + required(reason, "Sai thông tin", 180),
                null,
                null,
                success ? INFO : WARNING,
                success ? SUCCESS : FAILED);
    }

    public AuditStats loadStats() {
        String sql = """
                SELECT
                  SUM(CASE
                    WHEN actionType='LOGIN_FAILED'
                     AND createdAt>=
                       UTC_TIMESTAMP()+INTERVAL 7 HOUR-INTERVAL 24 HOUR
                    THEN 1 ELSE 0 END) failed24,
                  SUM(CASE
                    WHEN severity='CRITICAL'
                     AND createdAt>=
                       UTC_TIMESTAMP()+INTERVAL 7 HOUR-INTERVAL 7 DAY
                    THEN 1 ELSE 0 END) critical7,
                  SUM(CASE
                    WHEN module='INTERNAL_ACCOUNTS'
                     AND createdAt>=
                       UTC_TIMESTAMP()+INTERVAL 7 HOUR-INTERVAL 30 DAY
                    THEN 1 ELSE 0 END) account30,
                  SUM(CASE
                    WHEN createdAt>=
                       UTC_TIMESTAMP()+INTERVAL 7 HOUR-INTERVAL 30 DAY
                    THEN 1 ELSE 0 END) total30
                FROM security_audit_log
                """;
        try (Connection connection = DBConnect.getConnection();
             PreparedStatement statement =
                     connection.prepareStatement(sql);
             ResultSet resultSet = statement.executeQuery()) {
            if (!resultSet.next()) {
                return new AuditStats(0, 0, 0, 0);
            }
            return new AuditStats(
                    resultSet.getLong("failed24"),
                    resultSet.getLong("critical7"),
                    resultSet.getLong("account30"),
                    resultSet.getLong("total30"));
        } catch (SQLException exception) {
            return new AuditStats(0, 0, 0, 0);
        }
    }

    public List<AuditEvent> loadEvents(
            String keyword,
            String module,
            String severity,
            LocalDate from,
            LocalDate to,
            int limit) {
        String cleanKeyword = keyword == null
                ? "" : keyword.trim().toLowerCase(Locale.ROOT);
        String cleanModule = normalizeFilter(module);
        String cleanSeverity = normalizeFilter(severity);
        LocalDate safeFrom = from == null
                ? LocalDate.now().minusDays(30) : from;
        LocalDate safeTo = to == null
                ? LocalDate.now() : to;
        int safeLimit = Math.max(1, Math.min(limit, 500));
        String sql = """
                SELECT *
                FROM security_audit_log
                WHERE DATE(createdAt) BETWEEN ? AND ?
                  AND (?='' OR module=?)
                  AND (?='' OR severity=?)
                  AND (
                    ?=''
                    OR LOWER(COALESCE(actorUsername,'')) LIKE ?
                    OR LOWER(COALESCE(actionType,'')) LIKE ?
                    OR LOWER(COALESCE(description,'')) LIKE ?
                    OR LOWER(COALESCE(targetID,'')) LIKE ?
                  )
                ORDER BY createdAt DESC, logID DESC
                LIMIT ?
                """;
        try (Connection connection = DBConnect.getConnection();
             PreparedStatement statement =
                     connection.prepareStatement(sql)) {
            statement.setDate(1, Date.valueOf(safeFrom));
            statement.setDate(2, Date.valueOf(safeTo));
            statement.setString(3, cleanModule);
            statement.setString(4, cleanModule);
            statement.setString(5, cleanSeverity);
            statement.setString(6, cleanSeverity);
            String like = "%" + cleanKeyword + "%";
            statement.setString(7, cleanKeyword);
            statement.setString(8, like);
            statement.setString(9, like);
            statement.setString(10, like);
            statement.setString(11, like);
            statement.setInt(12, safeLimit);
            try (ResultSet resultSet =
                         statement.executeQuery()) {
                List<AuditEvent> result = new ArrayList<>();
                while (resultSet.next()) {
                    result.add(mapEvent(resultSet));
                }
                return result;
            }
        } catch (SQLException exception) {
            throw new IllegalStateException(
                    "Không tải được Security Audit Log.",
                    exception);
        }
    }

    public List<String> loadModules() {
        List<String> result = new ArrayList<>();
        result.add("Tất cả");
        try (Connection connection = DBConnect.getConnection();
             PreparedStatement statement =
                     connection.prepareStatement("""
                             SELECT DISTINCT module
                             FROM security_audit_log
                             WHERE module IS NOT NULL
                             ORDER BY module
                             """);
             ResultSet resultSet = statement.executeQuery()) {
            while (resultSet.next()) {
                result.add(resultSet.getString(1));
            }
        } catch (SQLException ignored) {
        }
        return result;
    }

    private AuditEvent mapEvent(
            ResultSet resultSet) throws SQLException {
        int actorId = resultSet.getInt("actorEmployeeID");
        Integer nullableActor = resultSet.wasNull()
                ? null : actorId;
        Timestamp created =
                resultSet.getTimestamp("createdAt");
        return new AuditEvent(
                resultSet.getLong("logID"),
                nullableActor,
                resultSet.getString("actorUsername"),
                resultSet.getString("actorRole"),
                resultSet.getString("actionType"),
                resultSet.getString("module"),
                resultSet.getString("targetType"),
                resultSet.getString("targetID"),
                resultSet.getString("description"),
                resultSet.getString("oldValue"),
                resultSet.getString("newValue"),
                resultSet.getString("severity"),
                resultSet.getString("resultStatus"),
                resultSet.getString("deviceName"),
                created == null
                        ? null : created.toLocalDateTime());
    }

    private void tryAlter(
            Statement statement,
            String sql) {
        try {
            statement.execute(sql);
        } catch (SQLException ignored) {
        }
    }

    private String normalizeFilter(String value) {
        if (value == null
                || value.isBlank()
                || "Tất cả".equalsIgnoreCase(value)) {
            return "";
        }
        return value.trim();
    }

    private String normalizeSeverity(String value) {
        if (CRITICAL.equalsIgnoreCase(value)) return CRITICAL;
        if (WARNING.equalsIgnoreCase(value)) return WARNING;
        return INFO;
    }

    private String required(
            String value,
            String fallback,
            int maxLength) {
        String safe = value == null || value.isBlank()
                ? fallback : value.trim();
        return safe.length() <= maxLength
                ? safe : safe.substring(0, maxLength);
    }

    private String trim(
            String value,
            int maxLength) {
        if (value == null || value.isBlank()) return null;
        String safe = value.trim();
        return safe.length() <= maxLength
                ? safe : safe.substring(0, maxLength);
    }

    private String deviceName() {
        try {
            String host = InetAddress.getLocalHost().getHostName();
            String os = System.getProperty("os.name", "Unknown OS");
            String user = System.getProperty("user.name", "Unknown");
            return trim(host + " • " + os + " • " + user, 160);
        } catch (Exception exception) {
            return trim(
                    System.getProperty("os.name", "Unknown OS"),
                    160);
        }
    }
}
