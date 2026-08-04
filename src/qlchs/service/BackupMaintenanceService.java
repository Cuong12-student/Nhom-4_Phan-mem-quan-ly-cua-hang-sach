package qlchs.service;

import qlchs.dao.DBConnect;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardOpenOption;
import java.security.MessageDigest;
import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Time;
import java.sql.Timestamp;
import java.sql.Types;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;

/**
 * Backup SQL thuần JDBC, không đưa mật khẩu database lên dòng lệnh.
 *
 * File backup do chính dịch vụ tạo có một câu lệnh trên mỗi dòng nên có thể
 * phục hồi an toàn mà không phụ thuộc mysqldump/mysql.exe.
 */
public final class BackupMaintenanceService {

    public static final String BACKUP_SUCCESS = "SUCCESS";
    public static final String BACKUP_FAILED = "FAILED";
    public static final String MAINTENANCE_SUCCESS = "SUCCESS";
    private static final String BACKUP_MARKER =
            "-- CREATIVE_BOOK_BACKUP_V1";
    private static final DateTimeFormatter FILE_TIME =
            DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss");

    public record OperationResult(
            boolean success,
            String message,
            Path outputPath) {
    }

    public record BackupRecord(
            long backupId,
            String fileName,
            String filePath,
            long fileSizeBytes,
            String checksum,
            String backupType,
            String status,
            String message,
            String creatorName,
            LocalDateTime createdAt,
            LocalDateTime completedAt) {
    }

    public record MaintenanceRecord(
            long maintenanceId,
            String maintenanceType,
            String status,
            String details,
            String creatorName,
            LocalDateTime startedAt,
            LocalDateTime completedAt) {
    }

    public record BackupSettings(
            boolean enabled,
            String frequency,
            String directory,
            int retentionCount) {
    }

    public record HealthCheck(
            String code,
            String title,
            String value,
            String status,
            String detail) {
    }

    private record Actor(
            int employeeId,
            String username,
            String role) {
    }

    private final SecurityAuditService auditService =
            new SecurityAuditService();

    public void ensureSchema() {
        auditService.ensureSchema();
        try (Connection connection = DBConnect.getConnection();
             Statement statement = connection.createStatement()) {
            statement.execute("""
                    CREATE TABLE IF NOT EXISTS backup_history (
                        backupID BIGINT NOT NULL AUTO_INCREMENT,
                        fileName VARCHAR(255) NOT NULL,
                        filePath VARCHAR(1000) NOT NULL,
                        fileSizeBytes BIGINT NOT NULL DEFAULT 0,
                        checksumSha256 VARCHAR(64) NULL,
                        backupType VARCHAR(30) NOT NULL,
                        status VARCHAR(20) NOT NULL,
                        message VARCHAR(500) NULL,
                        createdByEmployeeID INT NULL,
                        createdAt DATETIME NOT NULL
                            DEFAULT CURRENT_TIMESTAMP,
                        completedAt DATETIME NULL,
                        PRIMARY KEY(backupID),
                        KEY idx_backup_history_time(createdAt),
                        KEY idx_backup_history_status(status)
                    ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
                      COLLATE=utf8mb4_unicode_ci
                    """);
            statement.execute("""
                    CREATE TABLE IF NOT EXISTS maintenance_history (
                        maintenanceID BIGINT NOT NULL AUTO_INCREMENT,
                        maintenanceType VARCHAR(60) NOT NULL,
                        status VARCHAR(20) NOT NULL,
                        details VARCHAR(2000) NULL,
                        createdByEmployeeID INT NULL,
                        startedAt DATETIME NOT NULL
                            DEFAULT CURRENT_TIMESTAMP,
                        completedAt DATETIME NULL,
                        PRIMARY KEY(maintenanceID),
                        KEY idx_maintenance_time(startedAt)
                    ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
                      COLLATE=utf8mb4_unicode_ci
                    """);
            insertDefaultSetting(
                    connection,
                    "backup.enabled",
                    "false",
                    "Bật backup tự động");
            insertDefaultSetting(
                    connection,
                    "backup.frequency",
                    "DAILY",
                    "Chu kỳ DAILY hoặc WEEKLY");
            insertDefaultSetting(
                    connection,
                    "backup.directory",
                    defaultBackupDirectory().toString(),
                    "Thư mục backup tự động");
            insertDefaultSetting(
                    connection,
                    "backup.retention",
                    "10",
                    "Số bản auto backup được giữ");
        } catch (SQLException exception) {
            throw new IllegalStateException(
                    "Không thể khởi tạo Backup & Maintenance.",
                    exception);
        }
    }

    public BackupSettings loadSettings() {
        boolean enabled = false;
        String frequency = "DAILY";
        String directory =
                defaultBackupDirectory().toString();
        int retention = 10;
        try (Connection connection = DBConnect.getConnection();
             PreparedStatement statement =
                     connection.prepareStatement("""
                             SELECT settingKey, settingValue
                             FROM system_setting
                             WHERE settingKey IN(
                               'backup.enabled',
                               'backup.frequency',
                               'backup.directory',
                               'backup.retention'
                             )
                             """);
             ResultSet resultSet = statement.executeQuery()) {
            while (resultSet.next()) {
                String key =
                        resultSet.getString("settingKey");
                String value =
                        resultSet.getString("settingValue");
                if ("backup.enabled".equals(key)) {
                    enabled = Boolean.parseBoolean(value);
                } else if ("backup.frequency".equals(key)) {
                    frequency =
                            "WEEKLY".equalsIgnoreCase(value)
                                    ? "WEEKLY" : "DAILY";
                } else if ("backup.directory".equals(key)
                        && value != null
                        && !value.isBlank()) {
                    directory = value;
                } else if ("backup.retention".equals(key)) {
                    try {
                        retention = Integer.parseInt(value);
                    } catch (NumberFormatException ignored) {
                        retention = 10;
                    }
                }
            }
        } catch (SQLException exception) {
            exception.printStackTrace();
        }
        return new BackupSettings(
                enabled,
                frequency,
                directory,
                Math.max(1, Math.min(retention, 100)));
    }

    public OperationResult saveSettings(
            int actorEmployeeId,
            boolean enabled,
            String frequency,
            String directory,
            int retentionCount) {
        String safeFrequency =
                "WEEKLY".equalsIgnoreCase(frequency)
                        ? "WEEKLY" : "DAILY";
        if (directory == null || directory.trim().isBlank()) {
            return new OperationResult(
                    false,
                    "Hãy chọn thư mục lưu backup.",
                    null);
        }
        if (retentionCount < 1 || retentionCount > 100) {
            return new OperationResult(
                    false,
                    "Số bản lưu phải từ 1 đến 100.",
                    null);
        }
        Path safeDirectory =
                Paths.get(directory.trim()).toAbsolutePath()
                        .normalize();
        try (Connection connection = DBConnect.getConnection()) {
            connection.setAutoCommit(false);
            try {
                Actor actor =
                        ensureAdmin(connection, actorEmployeeId);
                upsertSetting(
                        connection, "backup.enabled",
                        String.valueOf(enabled),
                        actorEmployeeId);
                upsertSetting(
                        connection, "backup.frequency",
                        safeFrequency,
                        actorEmployeeId);
                upsertSetting(
                        connection, "backup.directory",
                        safeDirectory.toString(),
                        actorEmployeeId);
                upsertSetting(
                        connection, "backup.retention",
                        String.valueOf(retentionCount),
                        actorEmployeeId);
                connection.commit();
                auditService.record(
                        actor.employeeId(),
                        actor.username(),
                        actor.role(),
                        "UPDATE_BACKUP_POLICY",
                        "BACKUP_MAINTENANCE",
                        "SYSTEM_SETTING",
                        "backup.*",
                        "Cập nhật chính sách backup tự động.",
                        null,
                        "Enabled=" + enabled
                                + "; Frequency=" + safeFrequency
                                + "; Retention=" + retentionCount,
                        SecurityAuditService.INFO,
                        SecurityAuditService.SUCCESS);
                return new OperationResult(
                        true,
                        "Đã lưu chính sách backup.",
                        safeDirectory);
            } catch (Exception exception) {
                connection.rollback();
                throw exception;
            } finally {
                connection.setAutoCommit(true);
            }
        } catch (Exception exception) {
            return new OperationResult(
                    false, readable(exception), null);
        }
    }

    public OperationResult createManualBackup(
            int actorEmployeeId,
            Path targetFile) {
        return createBackup(
                actorEmployeeId,
                targetFile,
                "MANUAL");
    }

    public OperationResult runScheduledBackupIfDue(
            int actorEmployeeId) {
        BackupSettings settings = loadSettings();
        if (!settings.enabled()) {
            return new OperationResult(
                    true,
                    "Backup tự động đang tắt.",
                    null);
        }
        LocalDateTime lastSuccess =
                loadLastSuccessfulBackupAt("AUTO");
        long dueHours = "WEEKLY".equals(
                settings.frequency()) ? 168 : 24;
        if (lastSuccess != null
                && lastSuccess.plusHours(dueHours)
                .isAfter(LocalDateTime.now())) {
            return new OperationResult(
                    true,
                    "Chưa đến lịch backup tiếp theo.",
                    null);
        }
        Path directory = Paths.get(
                        settings.directory())
                .toAbsolutePath().normalize();
        Path target = directory.resolve(
                "CreativeBook_Auto_"
                        + LocalDateTime.now()
                        .format(FILE_TIME)
                        + ".sql");
        OperationResult result = createBackup(
                actorEmployeeId, target, "AUTO");
        if (result.success()) {
            enforceRetention(
                    directory,
                    settings.retentionCount());
        }
        return result;
    }

    public OperationResult restoreBackup(
            int actorEmployeeId,
            Path backupFile) {
        if (backupFile == null
                || !Files.isRegularFile(backupFile)) {
            return new OperationResult(
                    false,
                    "File backup không tồn tại.",
                    null);
        }
        Path normalized =
                backupFile.toAbsolutePath().normalize();
        try {
            validateBackupFile(normalized);
        } catch (Exception exception) {
            return new OperationResult(
                    false,
                    "Đây không phải backup hợp lệ của Creative Book.",
                    normalized);
        }

        Path parent = normalized.getParent();
        if (parent == null) {
            parent = defaultBackupDirectory();
        }
        Path safety = parent.resolve(
                "CreativeBook_PreRestore_"
                        + LocalDateTime.now()
                        .format(FILE_TIME)
                        + ".sql");
        OperationResult safetyResult =
                createBackup(
                        actorEmployeeId,
                        safety,
                        "PRE_RESTORE");
        if (!safetyResult.success()) {
            return new OperationResult(
                    false,
                    "Không thể tạo bản an toàn trước khi phục hồi: "
                            + safetyResult.message(),
                    safety);
        }

        Actor actor;
        try (Connection validation =
                     DBConnect.getConnection()) {
            actor = ensureAdmin(
                    validation, actorEmployeeId);
        } catch (Exception exception) {
            return new OperationResult(
                    false, readable(exception), null);
        }

        try (Connection connection = DBConnect.getConnection();
             Statement statement = connection.createStatement();
             BufferedReader reader = Files.newBufferedReader(
                     normalized, StandardCharsets.UTF_8)) {
            statement.execute(
                    "SET FOREIGN_KEY_CHECKS=0");
            StringBuilder sql = new StringBuilder();
            String line;
            while ((line = reader.readLine()) != null) {
                String trimmed = line.trim();
                if (trimmed.isBlank()
                        || trimmed.startsWith("--")) {
                    continue;
                }
                sql.append(line).append('\n');
                if (trimmed.endsWith(";")) {
                    String command =
                            sql.toString().trim();
                    command = command.substring(
                            0, command.length() - 1);
                    if (!command.isBlank()) {
                        validateRestoreCommand(command);
                        statement.execute(command);
                    }
                    sql.setLength(0);
                }
            }
            if (!sql.toString().trim().isBlank()) {
                throw new IOException(
                        "Backup có câu lệnh chưa hoàn chỉnh.");
            }
            statement.execute(
                    "SET FOREIGN_KEY_CHECKS=1");
            ensureSchema();
            auditService.record(
                    actor.employeeId(),
                    actor.username(),
                    actor.role(),
                    "RESTORE_DATABASE",
                    "BACKUP_MAINTENANCE",
                    "BACKUP_FILE",
                    normalized.getFileName().toString(),
                    "Phục hồi database từ backup. "
                            + "Đã tạo bản an toàn trước phục hồi.",
                    null,
                    "SafetyBackup=" + safety.getFileName(),
                    SecurityAuditService.CRITICAL,
                    SecurityAuditService.SUCCESS);
            return new OperationResult(
                    true,
                    "Phục hồi thành công. Bản an toàn: "
                            + safety.getFileName(),
                    safety);
        } catch (Exception exception) {
            try (Connection connection =
                         DBConnect.getConnection();
                 Statement statement =
                         connection.createStatement()) {
                statement.execute(
                        "SET FOREIGN_KEY_CHECKS=1");
            } catch (Exception ignored) {
            }
            ensureSchemaQuietly();
            auditService.record(
                    actor.employeeId(),
                    actor.username(),
                    actor.role(),
                    "RESTORE_DATABASE",
                    "BACKUP_MAINTENANCE",
                    "BACKUP_FILE",
                    normalized.getFileName().toString(),
                    "Phục hồi database thất bại.",
                    null, null,
                    SecurityAuditService.CRITICAL,
                    SecurityAuditService.FAILED);
            return new OperationResult(
                    false,
                    "Phục hồi thất bại: "
                            + readable(exception)
                            + ". Bản an toàn nằm tại "
                            + safety,
                    safety);
        }
    }

    public OperationResult runSafeMaintenance(
            int actorEmployeeId) {
        long historyId = -1;
        Actor actor;
        LocalDateTime started = LocalDateTime.now();
        try (Connection connection = DBConnect.getConnection()) {
            actor = ensureAdmin(connection, actorEmployeeId);
            try (PreparedStatement statement =
                         connection.prepareStatement("""
                                 INSERT INTO maintenance_history(
                                   maintenanceType, status,
                                   details, createdByEmployeeID,
                                   startedAt
                                 ) VALUES(
                                   'ANALYZE_TABLES', 'RUNNING',
                                   'Đang phân tích bảng và kiểm tra toàn vẹn',
                                   ?,
                                   UTC_TIMESTAMP()+INTERVAL 7 HOUR
                                 )
                                 """,
                                 Statement
                                         .RETURN_GENERATED_KEYS)) {
                statement.setInt(1, actorEmployeeId);
                statement.executeUpdate();
                try (ResultSet keys =
                             statement.getGeneratedKeys()) {
                    if (keys.next()) {
                        historyId = keys.getLong(1);
                    }
                }
            }
        } catch (Exception exception) {
            return new OperationResult(
                    false, readable(exception), null);
        }

        int analyzed = 0;
        List<String> warnings = new ArrayList<>();
        try (Connection connection = DBConnect.getConnection();
             Statement statement = connection.createStatement()) {
            for (String table : loadTableNames(connection)) {
                try {
                    statement.execute(
                            "ANALYZE TABLE "
                                    + quoteIdentifier(table));
                    analyzed++;
                } catch (SQLException exception) {
                    warnings.add(table);
                }
            }
            long orphanEmployee = scalarLong(
                    connection,
                    """
                    SELECT COUNT(*)
                    FROM employee e
                    LEFT JOIN admin a ON a.adminID=e.adminID
                    WHERE a.adminID IS NULL
                    """);
            long orphanCategory = scalarLong(
                    connection,
                    """
                    SELECT COUNT(*)
                    FROM book b
                    LEFT JOIN category c
                      ON c.categoryID=b.categoryID
                    WHERE b.categoryID IS NOT NULL
                      AND c.categoryID IS NULL
                    """);
            String details = "Đã ANALYZE "
                    + analyzed + " bảng; "
                    + "hồ sơ nội bộ mồ côi="
                    + orphanEmployee
                    + "; sách sai danh mục="
                    + orphanCategory
                    + (warnings.isEmpty()
                    ? "" : "; lỗi=" + String.join(",", warnings));
            updateMaintenanceHistory(
                    historyId,
                    warnings.isEmpty()
                            ? MAINTENANCE_SUCCESS
                            : "WARNING",
                    details);
            auditService.record(
                    actor.employeeId(),
                    actor.username(),
                    actor.role(),
                    "RUN_SAFE_MAINTENANCE",
                    "BACKUP_MAINTENANCE",
                    "DATABASE",
                    "CURRENT",
                    "Chạy bảo trì an toàn; không xóa dữ liệu nghiệp vụ.",
                    null, details,
                    warnings.isEmpty()
                            ? SecurityAuditService.INFO
                            : SecurityAuditService.WARNING,
                    SecurityAuditService.SUCCESS);
            return new OperationResult(
                    true,
                    details,
                    null);
        } catch (Exception exception) {
            updateMaintenanceHistory(
                    historyId,
                    BACKUP_FAILED,
                    readable(exception));
            auditService.record(
                    actor.employeeId(),
                    actor.username(),
                    actor.role(),
                    "RUN_SAFE_MAINTENANCE",
                    "BACKUP_MAINTENANCE",
                    "DATABASE",
                    "CURRENT",
                    "Bảo trì database thất bại.",
                    null, null,
                    SecurityAuditService.CRITICAL,
                    SecurityAuditService.FAILED);
            return new OperationResult(
                    false, readable(exception), null);
        }
    }

    public List<HealthCheck> loadHealthChecks() {
        List<HealthCheck> checks = new ArrayList<>();
        try (Connection connection = DBConnect.getConnection()) {
            checks.add(new HealthCheck(
                    "DB_CONNECTION",
                    "Kết nối MySQL",
                    "ONLINE",
                    "OK",
                    "Ứng dụng đang kết nối được database "
                            + connection.getCatalog() + "."));
            List<String> tables = loadTableNames(connection);
            checks.add(new HealthCheck(
                    "TABLE_COUNT",
                    "Cấu trúc dữ liệu",
                    tables.size() + " bảng",
                    tables.contains("admin")
                            && tables.contains("employee")
                            && tables.contains("security_audit_log")
                            ? "OK" : "WARNING",
                    "Kiểm tra các bảng nền của hệ thống."));
            long orphanEmployee = scalarLong(
                    connection,
                    """
                    SELECT COUNT(*)
                    FROM employee e
                    LEFT JOIN admin a ON a.adminID=e.adminID
                    WHERE a.adminID IS NULL
                    """);
            checks.add(new HealthCheck(
                    "ACCOUNT_INTEGRITY",
                    "Toàn vẹn tài khoản nội bộ",
                    orphanEmployee + " lỗi",
                    orphanEmployee == 0 ? "OK" : "WARNING",
                    "Hồ sơ Employee phải có tài khoản đăng nhập."));
            long orphanCategory = scalarLong(
                    connection,
                    """
                    SELECT COUNT(*)
                    FROM book b
                    LEFT JOIN category c
                      ON c.categoryID=b.categoryID
                    WHERE b.categoryID IS NOT NULL
                      AND c.categoryID IS NULL
                    """);
            checks.add(new HealthCheck(
                    "CATEGORY_INTEGRITY",
                    "Toàn vẹn danh mục",
                    orphanCategory + " lỗi",
                    orphanCategory == 0 ? "OK" : "WARNING",
                    "Sách phải trỏ tới danh mục tồn tại."));
            LocalDateTime last =
                    loadLastSuccessfulBackupAt(null);
            long ageDays = last == null
                    ? Long.MAX_VALUE
                    : java.time.Duration.between(
                    last, LocalDateTime.now()).toDays();
            checks.add(new HealthCheck(
                    "BACKUP_AGE",
                    "Bản backup gần nhất",
                    last == null
                            ? "Chưa có"
                            : ageDays + " ngày trước",
                    ageDays <= 7 ? "OK" : "WARNING",
                    ageDays <= 7
                            ? "Backup vẫn nằm trong ngưỡng an toàn."
                            : "Nên tạo một bản backup mới."));
        } catch (Exception exception) {
            checks.clear();
            checks.add(new HealthCheck(
                    "DB_CONNECTION",
                    "Kết nối MySQL",
                    "OFFLINE",
                    "CRITICAL",
                    readable(exception)));
        }
        return checks;
    }

    public List<BackupRecord> loadBackupHistory(int limit) {
        int safeLimit = Math.max(1, Math.min(limit, 100));
        String sql = """
                SELECT bh.*, e.employeeName creatorName
                FROM backup_history bh
                LEFT JOIN employee e
                  ON e.employeeID=bh.createdByEmployeeID
                ORDER BY bh.createdAt DESC, bh.backupID DESC
                LIMIT ?
                """;
        try (Connection connection = DBConnect.getConnection();
             PreparedStatement statement =
                     connection.prepareStatement(sql)) {
            statement.setInt(1, safeLimit);
            try (ResultSet resultSet =
                         statement.executeQuery()) {
                List<BackupRecord> result =
                        new ArrayList<>();
                while (resultSet.next()) {
                    result.add(new BackupRecord(
                            resultSet.getLong("backupID"),
                            resultSet.getString("fileName"),
                            resultSet.getString("filePath"),
                            resultSet.getLong(
                                    "fileSizeBytes"),
                            resultSet.getString(
                                    "checksumSha256"),
                            resultSet.getString("backupType"),
                            resultSet.getString("status"),
                            resultSet.getString("message"),
                            resultSet.getString("creatorName"),
                            toLocal(resultSet.getTimestamp(
                                    "createdAt")),
                            toLocal(resultSet.getTimestamp(
                                    "completedAt"))));
                }
                return result;
            }
        } catch (SQLException exception) {
            return List.of();
        }
    }

    public List<MaintenanceRecord> loadMaintenanceHistory(
            int limit) {
        int safeLimit = Math.max(1, Math.min(limit, 100));
        String sql = """
                SELECT mh.*, e.employeeName creatorName
                FROM maintenance_history mh
                LEFT JOIN employee e
                  ON e.employeeID=mh.createdByEmployeeID
                ORDER BY mh.startedAt DESC,
                         mh.maintenanceID DESC
                LIMIT ?
                """;
        try (Connection connection = DBConnect.getConnection();
             PreparedStatement statement =
                     connection.prepareStatement(sql)) {
            statement.setInt(1, safeLimit);
            try (ResultSet resultSet =
                         statement.executeQuery()) {
                List<MaintenanceRecord> result =
                        new ArrayList<>();
                while (resultSet.next()) {
                    result.add(new MaintenanceRecord(
                            resultSet.getLong(
                                    "maintenanceID"),
                            resultSet.getString(
                                    "maintenanceType"),
                            resultSet.getString("status"),
                            resultSet.getString("details"),
                            resultSet.getString("creatorName"),
                            toLocal(resultSet.getTimestamp(
                                    "startedAt")),
                            toLocal(resultSet.getTimestamp(
                                    "completedAt"))));
                }
                return result;
            }
        } catch (SQLException exception) {
            return List.of();
        }
    }

    private OperationResult createBackup(
            int actorEmployeeId,
            Path targetFile,
            String backupType) {
        if (targetFile == null) {
            return new OperationResult(
                    false,
                    "Chưa chọn file backup.",
                    null);
        }
        Path normalized =
                ensureSqlExtension(
                        targetFile.toAbsolutePath()
                                .normalize());
        Actor actor;
        long historyId = -1;
        try (Connection connection = DBConnect.getConnection()) {
            actor = ensureAdmin(
                    connection, actorEmployeeId);
            Path parent = normalized.getParent();
            if (parent == null) {
                throw new IOException(
                        "Đường dẫn backup không hợp lệ.");
            }
            Files.createDirectories(parent);
            historyId = insertBackupHistory(
                    connection,
                    normalized,
                    backupType,
                    actorEmployeeId);
        } catch (Exception exception) {
            return new OperationResult(
                    false, readable(exception), normalized);
        }

        try (Connection connection = DBConnect.getConnection();
             BufferedWriter writer = Files.newBufferedWriter(
                     normalized,
                     StandardCharsets.UTF_8,
                     StandardOpenOption.CREATE,
                     StandardOpenOption.TRUNCATE_EXISTING,
                     StandardOpenOption.WRITE)) {
            writeBackup(connection, writer);
            long size = Files.size(normalized);
            String checksum = sha256(normalized);
            updateBackupHistory(
                    historyId,
                    BACKUP_SUCCESS,
                    "Backup hoàn tất.",
                    size,
                    checksum);
            auditService.record(
                    actor.employeeId(),
                    actor.username(),
                    actor.role(),
                    "CREATE_DATABASE_BACKUP",
                    "BACKUP_MAINTENANCE",
                    "BACKUP_FILE",
                    normalized.getFileName().toString(),
                    "Tạo backup database "
                            + backupType + ".",
                    null,
                    "Size=" + size
                            + "; SHA256=" + checksum,
                    SecurityAuditService.INFO,
                    SecurityAuditService.SUCCESS);
            return new OperationResult(
                    true,
                    "Đã tạo backup an toàn.",
                    normalized);
        } catch (Exception exception) {
            updateBackupHistory(
                    historyId,
                    BACKUP_FAILED,
                    readable(exception),
                    0,
                    null);
            auditService.record(
                    actor.employeeId(),
                    actor.username(),
                    actor.role(),
                    "CREATE_DATABASE_BACKUP",
                    "BACKUP_MAINTENANCE",
                    "BACKUP_FILE",
                    normalized.getFileName().toString(),
                    "Tạo backup thất bại.",
                    null, null,
                    SecurityAuditService.CRITICAL,
                    SecurityAuditService.FAILED);
            return new OperationResult(
                    false,
                    "Không thể tạo backup: "
                            + readable(exception),
                    normalized);
        }
    }

    private void writeBackup(
            Connection connection,
            BufferedWriter writer)
            throws SQLException, IOException {
        writer.write(BACKUP_MARKER);
        writer.newLine();
        writer.write("-- Database: "
                + connection.getCatalog());
        writer.newLine();
        writer.write("-- CreatedAt: "
                + LocalDateTime.now());
        writer.newLine();
        writer.write("SET NAMES utf8mb4;");
        writer.newLine();
        writer.write("SET FOREIGN_KEY_CHECKS=0;");
        writer.newLine();

        for (String table : loadTableNames(connection)) {
            String identifier = quoteIdentifier(table);
            writer.write("DROP TABLE IF EXISTS "
                    + identifier + ";");
            writer.newLine();
            try (PreparedStatement create =
                         connection.prepareStatement(
                                 "SHOW CREATE TABLE "
                                         + identifier);
                 ResultSet createResult =
                         create.executeQuery()) {
                if (createResult.next()) {
                    String ddl =
                            createResult.getString(2)
                                    .replace("\r", " ")
                                    .replace("\n", " ");
                    writer.write(ddl + ";");
                    writer.newLine();
                }
            }

            try (PreparedStatement select =
                         connection.prepareStatement(
                                 "SELECT * FROM "
                                         + identifier,
                                 ResultSet.TYPE_FORWARD_ONLY,
                                 ResultSet.CONCUR_READ_ONLY)) {
                select.setFetchSize(500);
                try (ResultSet rows =
                             select.executeQuery()) {
                    ResultSetMetaData metadata =
                            rows.getMetaData();
                    int columns = metadata.getColumnCount();
                    while (rows.next()) {
                        StringBuilder insert =
                                new StringBuilder(
                                        "INSERT INTO ")
                                        .append(identifier)
                                        .append(" VALUES(");
                        for (int index = 1;
                             index <= columns;
                             index++) {
                            if (index > 1) insert.append(',');
                            insert.append(toSqlLiteral(
                                    rows.getObject(index)));
                        }
                        insert.append(");");
                        writer.write(insert.toString());
                        writer.newLine();
                    }
                }
            }
        }
        writer.write("SET FOREIGN_KEY_CHECKS=1;");
        writer.newLine();
    }

    private List<String> loadTableNames(
            Connection connection) throws SQLException {
        List<String> result = new ArrayList<>();
        DatabaseMetaData metadata =
                connection.getMetaData();
        try (ResultSet tables = metadata.getTables(
                connection.getCatalog(),
                null,
                "%",
                new String[]{"TABLE"})) {
            while (tables.next()) {
                String name =
                        tables.getString("TABLE_NAME");
                if (name != null) result.add(name);
            }
        }
        result.sort(String.CASE_INSENSITIVE_ORDER);
        return result;
    }

    private String toSqlLiteral(Object value) {
        if (value == null) return "NULL";
        if (value instanceof byte[] bytes) {
            return "X'" + HexFormat.of().formatHex(bytes) + "'";
        }
        if (value instanceof Number
                || value instanceof BigDecimal) {
            return value.toString();
        }
        if (value instanceof Boolean bool) {
            return bool ? "1" : "0";
        }
        if (value instanceof Date
                || value instanceof Time
                || value instanceof Timestamp) {
            return quoteString(value.toString());
        }
        return quoteString(String.valueOf(value));
    }

    private String quoteString(String value) {
        String escaped = value
                .replace("\\", "\\\\")
                .replace("\r", "\\r")
                .replace("\n", "\\n")
                .replace("\t", "\\t")
                .replace("'", "''");
        return "'" + escaped + "'";
    }

    private String quoteIdentifier(String value) {
        return "`" + value.replace("`", "``") + "`";
    }

    private void validateBackupFile(Path path)
            throws IOException {
        try (BufferedReader reader =
                     Files.newBufferedReader(
                             path, StandardCharsets.UTF_8)) {
            String first = reader.readLine();
            if (!BACKUP_MARKER.equals(first)) {
                throw new IOException(
                        "Sai chữ ký backup.");
            }
        }
    }

    /**
     * Chỉ cho phép đúng nhóm câu lệnh mà writeBackup() sinh ra. Nhờ đó một
     * file SQL tự chế chỉ gắn marker ở đầu sẽ không thể chạy UPDATE, DELETE,
     * GRANT, tạo user hoặc chạm sang database khác.
     */
    private void validateRestoreCommand(String command)
            throws IOException {
        String normalized = command == null
                ? "" : command.trim();
        boolean allowed =
                normalized.matches(
                        "(?is)^SET\\s+NAMES\\s+utf8mb4$")
                || normalized.matches(
                        "(?is)^SET\\s+FOREIGN_KEY_CHECKS\\s*=\\s*[01]$")
                || normalized.matches(
                        "(?is)^DROP\\s+TABLE\\s+IF\\s+EXISTS\\s+"
                                + "`[^`]+`$")
                || normalized.matches(
                        "(?is)^CREATE\\s+TABLE\\s+`[^`]+`\\s*\\(.*$")
                || normalized.matches(
                        "(?is)^INSERT\\s+INTO\\s+`[^`]+`\\s+"
                                + "VALUES\\s*\\(.*\\)$");
        if (!allowed) {
            throw new IOException(
                    "Backup chứa câu lệnh không được phép.");
        }
    }

    private String sha256(Path path) throws Exception {
        MessageDigest digest =
                MessageDigest.getInstance("SHA-256");
        try (var input = Files.newInputStream(path)) {
            byte[] buffer = new byte[8192];
            int read;
            while ((read = input.read(buffer)) >= 0) {
                if (read > 0) digest.update(
                        buffer, 0, read);
            }
        }
        return HexFormat.of().formatHex(digest.digest());
    }

    private long insertBackupHistory(
            Connection connection,
            Path path,
            String type,
            int employeeId) throws SQLException {
        try (PreparedStatement statement =
                     connection.prepareStatement("""
                             INSERT INTO backup_history(
                               fileName, filePath, backupType,
                               status, message,
                               createdByEmployeeID, createdAt
                             ) VALUES(
                               ?, ?, ?, 'RUNNING',
                               'Đang tạo backup', ?,
                               UTC_TIMESTAMP()+INTERVAL 7 HOUR
                             )
                             """,
                             Statement.RETURN_GENERATED_KEYS)) {
            statement.setString(
                    1, path.getFileName().toString());
            statement.setString(2, path.toString());
            statement.setString(3, type);
            statement.setInt(4, employeeId);
            statement.executeUpdate();
            try (ResultSet keys =
                         statement.getGeneratedKeys()) {
                if (!keys.next()) {
                    throw new SQLException(
                            "Không tạo được lịch sử backup.");
                }
                return keys.getLong(1);
            }
        }
    }

    private void updateBackupHistory(
            long backupId,
            String status,
            String message,
            long size,
            String checksum) {
        if (backupId <= 0) return;
        try (Connection connection = DBConnect.getConnection();
             PreparedStatement statement =
                     connection.prepareStatement("""
                             UPDATE backup_history
                             SET status=?, message=?,
                                 fileSizeBytes=?,
                                 checksumSha256=?,
                                 completedAt=
                                   UTC_TIMESTAMP()+INTERVAL 7 HOUR
                             WHERE backupID=?
                             """)) {
            statement.setString(1, status);
            statement.setString(2, trim(message, 500));
            statement.setLong(3, Math.max(0, size));
            statement.setString(4, checksum);
            statement.setLong(5, backupId);
            statement.executeUpdate();
        } catch (SQLException exception) {
            exception.printStackTrace();
        }
    }

    private void updateMaintenanceHistory(
            long maintenanceId,
            String status,
            String details) {
        if (maintenanceId <= 0) return;
        try (Connection connection = DBConnect.getConnection();
             PreparedStatement statement =
                     connection.prepareStatement("""
                             UPDATE maintenance_history
                             SET status=?, details=?,
                                 completedAt=
                                   UTC_TIMESTAMP()+INTERVAL 7 HOUR
                             WHERE maintenanceID=?
                             """)) {
            statement.setString(1, status);
            statement.setString(
                    2, trim(details, 2000));
            statement.setLong(3, maintenanceId);
            statement.executeUpdate();
        } catch (SQLException exception) {
            exception.printStackTrace();
        }
    }

    private void insertDefaultSetting(
            Connection connection,
            String key,
            String value,
            String description) throws SQLException {
        try (PreparedStatement statement =
                     connection.prepareStatement("""
                             INSERT IGNORE INTO system_setting(
                               settingKey, settingValue,
                               description
                             ) VALUES(?, ?, ?)
                             """)) {
            statement.setString(1, key);
            statement.setString(2, value);
            statement.setString(3, description);
            statement.executeUpdate();
        }
    }

    private void upsertSetting(
            Connection connection,
            String key,
            String value,
            int employeeId) throws SQLException {
        try (PreparedStatement statement =
                     connection.prepareStatement("""
                             INSERT INTO system_setting(
                               settingKey, settingValue,
                               updatedByEmployeeID, updatedAt
                             ) VALUES(
                               ?, ?, ?,
                               UTC_TIMESTAMP()+INTERVAL 7 HOUR
                             )
                             ON DUPLICATE KEY UPDATE
                               settingValue=VALUES(settingValue),
                               updatedByEmployeeID=
                                 VALUES(updatedByEmployeeID),
                               updatedAt=VALUES(updatedAt)
                             """)) {
            statement.setString(1, key);
            statement.setString(2, value);
            statement.setInt(3, employeeId);
            statement.executeUpdate();
        }
    }

    private Actor ensureAdmin(
            Connection connection,
            int employeeId) throws SQLException {
        try (PreparedStatement statement =
                     connection.prepareStatement("""
                             SELECT e.role, e.status, a.username
                             FROM employee e
                             JOIN admin a ON a.adminID=e.adminID
                             WHERE e.employeeID=?
                             """)) {
            statement.setInt(1, employeeId);
            try (ResultSet resultSet =
                         statement.executeQuery()) {
                if (!resultSet.next()) {
                    throw new SQLException(
                            "Phiên Admin không hợp lệ.");
                }
                String role = resultSet.getString("role");
                String normalized = role == null
                        ? "" : role.toLowerCase(Locale.ROOT);
                if (!(normalized.contains("admin")
                        || normalized.contains("quản trị")
                        || normalized.contains("quan tri"))) {
                    throw new SQLException(
                            "Chỉ Admin được backup và bảo trì.");
                }
                if (!"Đang làm việc".equalsIgnoreCase(
                        resultSet.getString("status"))) {
                    throw new SQLException(
                            "Tài khoản Admin đã bị khóa.");
                }
                return new Actor(
                        employeeId,
                        resultSet.getString("username"),
                        role);
            }
        }
    }

    private long scalarLong(
            Connection connection,
            String sql) throws SQLException {
        try (PreparedStatement statement =
                     connection.prepareStatement(sql);
             ResultSet resultSet =
                     statement.executeQuery()) {
            return resultSet.next()
                    ? resultSet.getLong(1) : 0;
        }
    }

    private LocalDateTime loadLastSuccessfulBackupAt(
            String type) {
        String sql = """
                SELECT MAX(completedAt)
                FROM backup_history
                WHERE status='SUCCESS'
                  AND (? IS NULL OR backupType=?)
                """;
        try (Connection connection = DBConnect.getConnection();
             PreparedStatement statement =
                     connection.prepareStatement(sql)) {
            if (type == null) {
                statement.setNull(1, Types.VARCHAR);
                statement.setNull(2, Types.VARCHAR);
            } else {
                statement.setString(1, type);
                statement.setString(2, type);
            }
            try (ResultSet resultSet =
                         statement.executeQuery()) {
                return resultSet.next()
                        ? toLocal(resultSet.getTimestamp(1))
                        : null;
            }
        } catch (SQLException exception) {
            return null;
        }
    }

    private void enforceRetention(
            Path directory,
            int retention) {
        if (directory == null
                || retention < 1
                || !Files.isDirectory(directory)) {
            return;
        }
        try (Stream<Path> stream = Files.list(directory)) {
            List<Path> files = stream
                    .filter(Files::isRegularFile)
                    .filter(path -> path.getFileName()
                            .toString()
                            .startsWith(
                                    "CreativeBook_Auto_"))
                    .filter(path -> path.getFileName()
                            .toString().endsWith(".sql"))
                    .sorted(Comparator.comparingLong(
                            this::lastModifiedSafe)
                            .reversed())
                    .toList();
            for (int index = retention;
                 index < files.size(); index++) {
                Files.deleteIfExists(files.get(index));
            }
        } catch (IOException exception) {
            exception.printStackTrace();
        }
    }

    private long lastModifiedSafe(Path path) {
        try {
            return Files.getLastModifiedTime(path)
                    .toMillis();
        } catch (IOException exception) {
            return 0;
        }
    }

    private Path ensureSqlExtension(Path path) {
        String name = path.getFileName().toString();
        if (name.toLowerCase(Locale.ROOT)
                .endsWith(".sql")) {
            return path;
        }
        return path.resolveSibling(name + ".sql");
    }

    private Path defaultBackupDirectory() {
        return Paths.get(
                System.getProperty("user.home"),
                "Documents",
                "CreativeBookBackups");
    }

    private LocalDateTime toLocal(Timestamp value) {
        return value == null
                ? null : value.toLocalDateTime();
    }

    private String trim(
            String value,
            int maxLength) {
        if (value == null) return null;
        String safe = value.trim();
        return safe.length() <= maxLength
                ? safe : safe.substring(0, maxLength);
    }

    private String readable(Throwable throwable) {
        Throwable current = throwable;
        while (current.getCause() != null
                && current.getCause() != current) {
            current = current.getCause();
        }
        return current.getMessage() == null
                || current.getMessage().isBlank()
                ? "Không thể hoàn tất thao tác."
                : current.getMessage();
    }

    private void ensureSchemaQuietly() {
        try {
            ensureSchema();
        } catch (Exception ignored) {
        }
    }
}
