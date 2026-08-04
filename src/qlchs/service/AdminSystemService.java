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
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Nghiệp vụ hệ thống dành riêng cho Admin.
 *
 * Không có API doanh thu, đơn hàng, khách hàng hoặc kho. Tài khoản đăng nhập
 * và hồ sơ Nhân viên luôn được tạo/cập nhật trong cùng transaction.
 */
public final class AdminSystemService {

    public static final String ROLE_MANAGER = "manager";
    public static final String ROLE_STAFF = "staff";
    public static final String WORKING = "Đang làm việc";
    public static final String STOPPED = "Đã nghỉ việc";
    public static final String CATEGORY_ACTIVE = "ACTIVE";
    public static final String CATEGORY_DISABLED = "DISABLED";

    public record ActionResult(
            boolean success,
            String message,
            int targetId) {
    }

    public record SystemOverview(
            boolean databaseOnline,
            int tableCount,
            double databaseSizeMb,
            int activeAccounts,
            int managerAccounts,
            int staffAccounts,
            int lockedAccounts,
            long failedLogins24h,
            LocalDateTime lastBackupAt,
            String lastBackupStatus,
            LocalDateTime lastMaintenanceAt,
            String lastMaintenanceStatus) {
    }

    public record AccountItem(
            int employeeId,
            int adminId,
            String employeeName,
            String username,
            String role,
            String phone,
            String address,
            String status,
            int failedLoginCount,
            LocalDateTime lockedUntil,
            LocalDateTime lastLoginAt,
            LocalDateTime passwordChangedAt,
            LocalDateTime updatedAt) {

        public boolean isProtectedAdmin() {
            String safe = role == null
                    ? "" : role.toLowerCase(Locale.ROOT);
            return safe.contains("admin")
                    || safe.contains("quản trị")
                    || safe.contains("quan tri");
        }

        public boolean isTemporarilyLocked() {
            return lockedUntil != null
                    && lockedUntil.isAfter(
                    LocalDateTime.now());
        }
    }

    public record CategoryItem(
            int categoryId,
            String categoryName,
            String description,
            String status,
            int sortOrder,
            boolean systemCategory,
            int bookCount) {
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
            tryAlter(statement, """
                    ALTER TABLE category
                    ADD COLUMN description VARCHAR(255) NULL
                    """);
            tryAlter(statement, """
                    ALTER TABLE category
                    ADD COLUMN status VARCHAR(20)
                    NOT NULL DEFAULT 'ACTIVE'
                    """);
            tryAlter(statement, """
                    ALTER TABLE category
                    ADD COLUMN sortOrder INT NOT NULL DEFAULT 0
                    """);
            tryAlter(statement, """
                    ALTER TABLE category
                    ADD COLUMN isSystem TINYINT(1)
                    NOT NULL DEFAULT 0
                    """);
            statement.executeUpdate("""
                    UPDATE category
                    SET isSystem=1, status='ACTIVE'
                    WHERE categoryID=1
                       OR LOWER(TRIM(categoryName))='tất cả'
                    """);
        } catch (SQLException exception) {
            throw new IllegalStateException(
                    "Không thể chuẩn hóa dữ liệu Admin.",
                    exception);
        }
    }

    public SystemOverview loadOverview() {
        int tableCount = 0;
        double sizeMb = 0;
        int active = 0;
        int managers = 0;
        int staff = 0;
        int locked = 0;
        LocalDateTime backupAt = null;
        String backupStatus = "Chưa có";
        LocalDateTime maintenanceAt = null;
        String maintenanceStatus = "Chưa có";

        try (Connection connection = DBConnect.getConnection()) {
            try (PreparedStatement statement =
                         connection.prepareStatement("""
                                 SELECT COUNT(*) tableCount,
                                   COALESCE(SUM(
                                     data_length+index_length
                                   ),0)/1024/1024 sizeMb
                                 FROM information_schema.tables
                                 WHERE table_schema=DATABASE()
                                   AND table_type='BASE TABLE'
                                 """);
                 ResultSet resultSet =
                         statement.executeQuery()) {
                if (resultSet.next()) {
                    tableCount =
                            resultSet.getInt("tableCount");
                    sizeMb = resultSet.getDouble("sizeMb");
                }
            }

            try (PreparedStatement statement =
                         connection.prepareStatement("""
                                 SELECT
                                   SUM(CASE WHEN
                                     COALESCE(e.status,'Đang làm việc')
                                       ='Đang làm việc'
                                     THEN 1 ELSE 0 END) activeCount,
                                   SUM(CASE WHEN
                                     LOWER(e.role) LIKE '%manager%'
                                     OR LOWER(e.role) LIKE '%quản lý%'
                                     THEN 1 ELSE 0 END) managers,
                                   SUM(CASE WHEN
                                     LOWER(e.role) IN(
                                       'staff','nhân viên','nhan vien')
                                     THEN 1 ELSE 0 END) staffCount,
                                   SUM(CASE WHEN
                                     COALESCE(e.status,'Đang làm việc')
                                       <>'Đang làm việc'
                                     OR (
                                       a.lockedUntil IS NOT NULL
                                       AND a.lockedUntil>
                                         UTC_TIMESTAMP()+INTERVAL 7 HOUR
                                     )
                                     THEN 1 ELSE 0 END) lockedCount
                                 FROM employee e
                                 JOIN admin a ON a.adminID=e.adminID
                                 """);
                 ResultSet resultSet =
                         statement.executeQuery()) {
                if (resultSet.next()) {
                    active =
                            resultSet.getInt("activeCount");
                    managers =
                            resultSet.getInt("managers");
                    staff =
                            resultSet.getInt("staffCount");
                    locked =
                            resultSet.getInt("lockedCount");
                }
            }

            try {
                try (PreparedStatement statement =
                             connection.prepareStatement("""
                                     SELECT createdAt, status
                                     FROM backup_history
                                     ORDER BY backupID DESC
                                     LIMIT 1
                                     """);
                     ResultSet resultSet =
                             statement.executeQuery()) {
                    if (resultSet.next()) {
                        backupAt = toLocal(
                                resultSet.getTimestamp(
                                        "createdAt"));
                        backupStatus =
                                resultSet.getString("status");
                    }
                }
            } catch (SQLException ignored) {
            }

            try {
                try (PreparedStatement statement =
                             connection.prepareStatement("""
                                     SELECT startedAt, status
                                     FROM maintenance_history
                                     ORDER BY maintenanceID DESC
                                     LIMIT 1
                                     """);
                     ResultSet resultSet =
                             statement.executeQuery()) {
                    if (resultSet.next()) {
                        maintenanceAt = toLocal(
                                resultSet.getTimestamp(
                                        "startedAt"));
                        maintenanceStatus =
                                resultSet.getString("status");
                    }
                }
            } catch (SQLException ignored) {
            }
        } catch (SQLException exception) {
            return new SystemOverview(
                    false, 0, 0, 0, 0, 0, 0,
                    0, null, "Mất kết nối",
                    null, "Mất kết nối");
        }

        return new SystemOverview(
                true,
                tableCount,
                BigDecimal.valueOf(sizeMb)
                        .setScale(2, RoundingMode.HALF_UP)
                        .doubleValue(),
                active,
                managers,
                staff,
                locked,
                auditService.loadStats().failedLogins24h(),
                backupAt,
                backupStatus,
                maintenanceAt,
                maintenanceStatus);
    }

    public List<AccountItem> loadAccounts(
            String keyword,
            String roleFilter,
            String statusFilter) {
        String search = keyword == null
                ? "" : keyword.trim().toLowerCase(Locale.ROOT);
        String role = normalizeFilter(roleFilter);
        String status = normalizeFilter(statusFilter);
        String sql = """
                SELECT e.employeeID, e.adminID,
                       e.employeeName, e.role,
                       e.phone, e.address, e.status,
                       e.updatedAt, a.username,
                       a.failedLoginCount, a.lockedUntil,
                       a.lastLoginAt, a.passwordChangedAt
                FROM employee e
                JOIN admin a ON a.adminID=e.adminID
                WHERE (
                  ?=''
                  OR LOWER(e.employeeName) LIKE ?
                  OR LOWER(a.username) LIKE ?
                  OR LOWER(COALESCE(e.phone,'')) LIKE ?
                )
                  AND (?='' OR LOWER(e.role)=LOWER(?))
                  AND (
                    ?=''
                    OR (
                      ?='ACTIVE'
                      AND e.status='Đang làm việc'
                      AND (
                        a.lockedUntil IS NULL
                        OR a.lockedUntil<=
                          UTC_TIMESTAMP()+INTERVAL 7 HOUR
                      )
                    )
                    OR (
                      ?='LOCKED'
                      AND (
                        e.status<>'Đang làm việc'
                        OR a.lockedUntil>
                          UTC_TIMESTAMP()+INTERVAL 7 HOUR
                      )
                    )
                  )
                ORDER BY
                  CASE
                    WHEN LOWER(e.role) LIKE '%admin%' THEN 0
                    WHEN LOWER(e.role) LIKE '%manager%' THEN 1
                    ELSE 2
                  END,
                  e.employeeName
                """;
        try (Connection connection = DBConnect.getConnection();
             PreparedStatement statement =
                     connection.prepareStatement(sql)) {
            String like = "%" + search + "%";
            statement.setString(1, search);
            statement.setString(2, like);
            statement.setString(3, like);
            statement.setString(4, like);
            statement.setString(5, role);
            statement.setString(6, role);
            statement.setString(7, status);
            statement.setString(8, status);
            statement.setString(9, status);
            try (ResultSet resultSet =
                         statement.executeQuery()) {
                List<AccountItem> result =
                        new ArrayList<>();
                while (resultSet.next()) {
                    result.add(mapAccount(resultSet));
                }
                return result;
            }
        } catch (SQLException exception) {
            throw new IllegalStateException(
                    "Không tải được tài khoản nội bộ.",
                    exception);
        }
    }

    public ActionResult createAccount(
            int actorEmployeeId,
            String employeeName,
            String username,
            String rawPassword,
            String role,
            String phone,
            String address) {
        String safeName = required(
                employeeName, "Tên nhân sự", 100);
        String safeUsername = username == null
                ? "" : username.trim();
        String safeRole = normalizeManagedRole(role);
        String validation = validateAccount(
                safeName, safeUsername,
                rawPassword, safeRole);
        if (validation != null) {
            return new ActionResult(false, validation, -1);
        }

        try (Connection connection = DBConnect.getConnection()) {
            connection.setAutoCommit(false);
            try {
                Actor actor =
                        ensureAdmin(connection, actorEmployeeId);
                if (usernameExists(
                        connection, safeUsername, null)) {
                    connection.rollback();
                    return new ActionResult(
                            false,
                            "Tên đăng nhập đã tồn tại.",
                            -1);
                }

                int adminId;
                try (PreparedStatement statement =
                             connection.prepareStatement("""
                                     INSERT INTO admin(
                                       username, password,
                                       failedLoginCount,
                                       passwordChangedAt
                                     ) VALUES(
                                       ?, ?, 0,
                                       UTC_TIMESTAMP()+INTERVAL 7 HOUR
                                     )
                                     """,
                                     Statement
                                             .RETURN_GENERATED_KEYS)) {
                    statement.setString(1, safeUsername);
                    statement.setString(
                            2,
                            PasswordSecurityService
                                    .hash(rawPassword));
                    statement.executeUpdate();
                    try (ResultSet keys =
                                 statement.getGeneratedKeys()) {
                        if (!keys.next()) {
                            throw new SQLException(
                                    "Không tạo được tài khoản đăng nhập.");
                        }
                        adminId = keys.getInt(1);
                    }
                }

                int employeeId;
                try (PreparedStatement statement =
                             connection.prepareStatement("""
                                     INSERT INTO employee(
                                       adminID, employeeName,
                                       role, phone, address, status
                                     ) VALUES(
                                       ?, ?, ?, ?, ?, 'Đang làm việc'
                                     )
                                     """,
                                     Statement
                                             .RETURN_GENERATED_KEYS)) {
                    statement.setInt(1, adminId);
                    statement.setString(2, safeName);
                    statement.setString(3, safeRole);
                    statement.setString(
                            4, blankToNull(phone));
                    statement.setString(
                            5, blankToNull(address));
                    statement.executeUpdate();
                    try (ResultSet keys =
                                 statement.getGeneratedKeys()) {
                        if (!keys.next()) {
                            throw new SQLException(
                                    "Không tạo được hồ sơ nhân sự.");
                        }
                        employeeId = keys.getInt(1);
                    }
                }
                connection.commit();
                auditService.record(
                        actor.employeeId(),
                        actor.username(),
                        actor.role(),
                        "CREATE_INTERNAL_ACCOUNT",
                        "INTERNAL_ACCOUNTS",
                        "EMPLOYEE",
                        String.valueOf(employeeId),
                        "Tạo tài khoản nội bộ "
                                + safeUsername + ".",
                        null,
                        "Tên=" + safeName
                                + "; Vai trò=" + safeRole
                                + "; Trạng thái=" + WORKING,
                        SecurityAuditService.INFO,
                        SecurityAuditService.SUCCESS);
                return new ActionResult(
                        true,
                        "Đã tạo tài khoản "
                                + safeUsername + ".",
                        employeeId);
            } catch (Exception exception) {
                connection.rollback();
                throw exception;
            } finally {
                connection.setAutoCommit(true);
            }
        } catch (Exception exception) {
            return new ActionResult(
                    false,
                    readable(exception),
                    -1);
        }
    }

    public ActionResult updateAccount(
            int actorEmployeeId,
            int targetEmployeeId,
            String employeeName,
            String role,
            String phone,
            String address) {
        String safeName = required(
                employeeName, "Tên nhân sự", 100);
        String safeRole = normalizeManagedRole(role);
        if (targetEmployeeId <= 0 || safeName.isBlank()) {
            return new ActionResult(
                    false, "Hồ sơ chưa hợp lệ.",
                    targetEmployeeId);
        }
        try (Connection connection = DBConnect.getConnection()) {
            connection.setAutoCommit(false);
            try {
                Actor actor =
                        ensureAdmin(connection, actorEmployeeId);
                AccountItem before =
                        lockAccount(connection, targetEmployeeId);
                if (before == null) {
                    connection.rollback();
                    return new ActionResult(
                            false,
                            "Không tìm thấy tài khoản.",
                            targetEmployeeId);
                }
                if (before.isProtectedAdmin()) {
                    connection.rollback();
                    return new ActionResult(
                            false,
                            "Không được sửa quyền Admin gốc.",
                            targetEmployeeId);
                }
                try (PreparedStatement statement =
                             connection.prepareStatement("""
                                     UPDATE employee
                                     SET employeeName=?, role=?,
                                         phone=?, address=?
                                     WHERE employeeID=?
                                     """)) {
                    statement.setString(1, safeName);
                    statement.setString(2, safeRole);
                    statement.setString(
                            3, blankToNull(phone));
                    statement.setString(
                            4, blankToNull(address));
                    statement.setInt(5, targetEmployeeId);
                    statement.executeUpdate();
                }
                connection.commit();
                auditService.record(
                        actor.employeeId(),
                        actor.username(),
                        actor.role(),
                        "UPDATE_INTERNAL_ACCOUNT",
                        "INTERNAL_ACCOUNTS",
                        "EMPLOYEE",
                        String.valueOf(targetEmployeeId),
                        "Cập nhật hồ sơ "
                                + before.username() + ".",
                        accountSnapshot(before),
                        "Tên=" + safeName
                                + "; Vai trò=" + safeRole
                                + "; SĐT="
                                + safe(phone),
                        SecurityAuditService.INFO,
                        SecurityAuditService.SUCCESS);
                return new ActionResult(
                        true,
                        "Đã cập nhật hồ sơ nội bộ.",
                        targetEmployeeId);
            } catch (Exception exception) {
                connection.rollback();
                throw exception;
            } finally {
                connection.setAutoCommit(true);
            }
        } catch (Exception exception) {
            return new ActionResult(
                    false, readable(exception),
                    targetEmployeeId);
        }
    }

    public ActionResult resetPassword(
            int actorEmployeeId,
            int targetEmployeeId,
            String newPassword) {
        try {
            PasswordSecurityService
                    .validateRawPassword(newPassword);
        } catch (IllegalArgumentException exception) {
            return new ActionResult(
                    false,
                    exception.getMessage(),
                    targetEmployeeId);
        }
        try (Connection connection = DBConnect.getConnection()) {
            connection.setAutoCommit(false);
            try {
                Actor actor =
                        ensureAdmin(connection, actorEmployeeId);
                AccountItem target =
                        lockAccount(connection, targetEmployeeId);
                if (target == null) {
                    connection.rollback();
                    return new ActionResult(
                            false, "Không tìm thấy tài khoản.",
                            targetEmployeeId);
                }
                if (target.isProtectedAdmin()
                        && targetEmployeeId
                        != actorEmployeeId) {
                    connection.rollback();
                    return new ActionResult(
                            false,
                            "Không được đặt lại mật khẩu "
                                    + "Admin khác.",
                            targetEmployeeId);
                }
                try (PreparedStatement statement =
                             connection.prepareStatement("""
                                     UPDATE admin
                                     SET password=?,
                                         failedLoginCount=0,
                                         lockedUntil=NULL,
                                         passwordChangedAt=
                                           UTC_TIMESTAMP()
                                           +INTERVAL 7 HOUR,
                                         sessionVersion=
                                           sessionVersion+1
                                     WHERE adminID=?
                                     """)) {
                    statement.setString(
                            1,
                            PasswordSecurityService
                                    .hash(newPassword));
                    statement.setInt(2, target.adminId());
                    statement.executeUpdate();
                }
                connection.commit();
                auditService.record(
                        actor.employeeId(),
                        actor.username(),
                        actor.role(),
                        "RESET_PASSWORD",
                        "INTERNAL_ACCOUNTS",
                        "EMPLOYEE",
                        String.valueOf(targetEmployeeId),
                        "Đặt lại mật khẩu cho "
                                + target.username() + ".",
                        null,
                        null,
                        SecurityAuditService.WARNING,
                        SecurityAuditService.SUCCESS);
                return new ActionResult(
                        true,
                        "Đã đặt lại mật khẩu và mở khóa tài khoản.",
                        targetEmployeeId);
            } catch (Exception exception) {
                connection.rollback();
                throw exception;
            } finally {
                connection.setAutoCommit(true);
            }
        } catch (Exception exception) {
            return new ActionResult(
                    false, readable(exception),
                    targetEmployeeId);
        }
    }

    public ActionResult setAccountWorkingStatus(
            int actorEmployeeId,
            int targetEmployeeId,
            boolean active) {
        try (Connection connection = DBConnect.getConnection()) {
            connection.setAutoCommit(false);
            try {
                Actor actor =
                        ensureAdmin(connection, actorEmployeeId);
                AccountItem target =
                        lockAccount(connection, targetEmployeeId);
                if (target == null) {
                    connection.rollback();
                    return new ActionResult(
                            false, "Không tìm thấy tài khoản.",
                            targetEmployeeId);
                }
                if (target.isProtectedAdmin()
                        || targetEmployeeId == actorEmployeeId) {
                    connection.rollback();
                    return new ActionResult(
                            false,
                            "Không thể khóa hoặc thay đổi "
                                    + "Admin đang đăng nhập.",
                            targetEmployeeId);
                }
                String nextStatus = active
                        ? WORKING : STOPPED;
                try (PreparedStatement employee =
                             connection.prepareStatement("""
                                     UPDATE employee
                                     SET status=?
                                     WHERE employeeID=?
                                     """);
                     PreparedStatement account =
                             connection.prepareStatement("""
                                     UPDATE admin
                                     SET failedLoginCount=0,
                                         lockedUntil=NULL,
                                         sessionVersion=
                                           sessionVersion+1
                                     WHERE adminID=?
                                     """)) {
                    employee.setString(1, nextStatus);
                    employee.setInt(2, targetEmployeeId);
                    employee.executeUpdate();
                    account.setInt(1, target.adminId());
                    account.executeUpdate();
                }
                connection.commit();
                auditService.record(
                        actor.employeeId(),
                        actor.username(),
                        actor.role(),
                        active ? "UNLOCK_ACCOUNT"
                                : "LOCK_ACCOUNT",
                        "INTERNAL_ACCOUNTS",
                        "EMPLOYEE",
                        String.valueOf(targetEmployeeId),
                        (active ? "Mở khóa " : "Khóa ")
                                + target.username() + ".",
                        target.status(),
                        nextStatus,
                        active
                                ? SecurityAuditService.INFO
                                : SecurityAuditService.WARNING,
                        SecurityAuditService.SUCCESS);
                return new ActionResult(
                        true,
                        active
                                ? "Đã mở lại tài khoản."
                                : "Đã khóa tài khoản.",
                        targetEmployeeId);
            } catch (Exception exception) {
                connection.rollback();
                throw exception;
            } finally {
                connection.setAutoCommit(true);
            }
        } catch (Exception exception) {
            return new ActionResult(
                    false, readable(exception),
                    targetEmployeeId);
        }
    }

    public ActionResult clearTemporaryLock(
            int actorEmployeeId,
            int targetEmployeeId) {
        try (Connection connection = DBConnect.getConnection()) {
            connection.setAutoCommit(false);
            try {
                Actor actor =
                        ensureAdmin(connection, actorEmployeeId);
                AccountItem target =
                        lockAccount(connection, targetEmployeeId);
                if (target == null) {
                    connection.rollback();
                    return new ActionResult(
                            false, "Không tìm thấy tài khoản.",
                            targetEmployeeId);
                }
                try (PreparedStatement statement =
                             connection.prepareStatement("""
                                     UPDATE admin
                                     SET failedLoginCount=0,
                                         lockedUntil=NULL
                                     WHERE adminID=?
                                     """)) {
                    statement.setInt(1, target.adminId());
                    statement.executeUpdate();
                }
                connection.commit();
                auditService.record(
                        actor.employeeId(),
                        actor.username(),
                        actor.role(),
                        "CLEAR_LOGIN_LOCK",
                        "INTERNAL_ACCOUNTS",
                        "EMPLOYEE",
                        String.valueOf(targetEmployeeId),
                        "Xóa khóa đăng nhập tạm thời cho "
                                + target.username() + ".",
                        null, null,
                        SecurityAuditService.INFO,
                        SecurityAuditService.SUCCESS);
                return new ActionResult(
                        true,
                        "Đã xóa khóa đăng nhập tạm thời.",
                        targetEmployeeId);
            } catch (Exception exception) {
                connection.rollback();
                throw exception;
            } finally {
                connection.setAutoCommit(true);
            }
        } catch (Exception exception) {
            return new ActionResult(
                    false, readable(exception),
                    targetEmployeeId);
        }
    }

    public List<CategoryItem> loadCategories(
            String keyword,
            String statusFilter) {
        String search = keyword == null
                ? "" : keyword.trim().toLowerCase(Locale.ROOT);
        String status = normalizeFilter(statusFilter);
        String sql = """
                SELECT c.categoryID, c.categoryName,
                       c.description, c.status,
                       c.sortOrder, c.isSystem,
                       COUNT(b.bookID) bookCount
                FROM category c
                LEFT JOIN book b ON b.categoryID=c.categoryID
                WHERE (
                  ?=''
                  OR LOWER(c.categoryName) LIKE ?
                  OR LOWER(COALESCE(c.description,'')) LIKE ?
                )
                  AND (?='' OR c.status=?)
                GROUP BY c.categoryID, c.categoryName,
                         c.description, c.status,
                         c.sortOrder, c.isSystem
                ORDER BY c.isSystem DESC,
                         c.sortOrder, c.categoryName
                """;
        try (Connection connection = DBConnect.getConnection();
             PreparedStatement statement =
                     connection.prepareStatement(sql)) {
            String like = "%" + search + "%";
            statement.setString(1, search);
            statement.setString(2, like);
            statement.setString(3, like);
            statement.setString(4, status);
            statement.setString(5, status);
            try (ResultSet resultSet =
                         statement.executeQuery()) {
                List<CategoryItem> result =
                        new ArrayList<>();
                while (resultSet.next()) {
                    result.add(new CategoryItem(
                            resultSet.getInt("categoryID"),
                            resultSet.getString("categoryName"),
                            resultSet.getString("description"),
                            resultSet.getString("status"),
                            resultSet.getInt("sortOrder"),
                            resultSet.getBoolean("isSystem"),
                            resultSet.getInt("bookCount")));
                }
                return result;
            }
        } catch (SQLException exception) {
            throw new IllegalStateException(
                    "Không tải được danh mục gốc.",
                    exception);
        }
    }

    public ActionResult saveCategory(
            int actorEmployeeId,
            int categoryId,
            String categoryName,
            String description,
            String status,
            int sortOrder) {
        String safeName = categoryName == null
                ? "" : categoryName.trim();
        String safeStatus =
                CATEGORY_DISABLED.equalsIgnoreCase(status)
                        ? CATEGORY_DISABLED
                        : CATEGORY_ACTIVE;
        if (safeName.length() < 2
                || safeName.length() > 100) {
            return new ActionResult(
                    false,
                    "Tên danh mục phải có từ 2 đến 100 ký tự.",
                    categoryId);
        }
        if (sortOrder < 0 || sortOrder > 10_000) {
            return new ActionResult(
                    false,
                    "Thứ tự phải nằm trong khoảng 0–10.000.",
                    categoryId);
        }

        try (Connection connection = DBConnect.getConnection()) {
            connection.setAutoCommit(false);
            try {
                Actor actor =
                        ensureAdmin(connection, actorEmployeeId);
                CategoryItem before = categoryId > 0
                        ? lockCategory(connection, categoryId)
                        : null;
                if (categoryId > 0 && before == null) {
                    connection.rollback();
                    return new ActionResult(
                            false, "Không tìm thấy danh mục.",
                            categoryId);
                }
                if (before != null
                        && before.systemCategory()
                        && (!before.categoryName()
                        .equals(safeName)
                        || CATEGORY_DISABLED
                        .equals(safeStatus))) {
                    connection.rollback();
                    return new ActionResult(
                            false,
                            "Danh mục hệ thống được bảo vệ, "
                                    + "không thể đổi tên hoặc tắt.",
                            categoryId);
                }
                if (categoryNameExists(
                        connection, safeName,
                        categoryId > 0 ? categoryId : null)) {
                    connection.rollback();
                    return new ActionResult(
                            false,
                            "Tên danh mục đã tồn tại.",
                            categoryId);
                }

                int savedId = categoryId;
                if (categoryId > 0) {
                    try (PreparedStatement statement =
                                 connection.prepareStatement("""
                                         UPDATE category
                                         SET categoryName=?,
                                             description=?,
                                             status=?, sortOrder=?
                                         WHERE categoryID=?
                                         """)) {
                        statement.setString(1, safeName);
                        statement.setString(
                                2, blankToNull(description));
                        statement.setString(3, safeStatus);
                        statement.setInt(4, sortOrder);
                        statement.setInt(5, categoryId);
                        statement.executeUpdate();
                    }
                } else {
                    try (PreparedStatement statement =
                                 connection.prepareStatement("""
                                         INSERT INTO category(
                                           categoryName, description,
                                           status, sortOrder, isSystem
                                         ) VALUES(?, ?, ?, ?, 0)
                                         """,
                                         Statement
                                                 .RETURN_GENERATED_KEYS)) {
                        statement.setString(1, safeName);
                        statement.setString(
                                2, blankToNull(description));
                        statement.setString(3, safeStatus);
                        statement.setInt(4, sortOrder);
                        statement.executeUpdate();
                        try (ResultSet keys =
                                     statement
                                             .getGeneratedKeys()) {
                            if (!keys.next()) {
                                throw new SQLException(
                                        "Không tạo được danh mục.");
                            }
                            savedId = keys.getInt(1);
                        }
                    }
                }
                connection.commit();
                auditService.record(
                        actor.employeeId(),
                        actor.username(),
                        actor.role(),
                        categoryId > 0
                                ? "UPDATE_MASTER_CATEGORY"
                                : "CREATE_MASTER_CATEGORY",
                        "MASTER_DATA",
                        "CATEGORY",
                        String.valueOf(savedId),
                        (categoryId > 0
                                ? "Cập nhật " : "Tạo ")
                                + "danh mục " + safeName + ".",
                        before == null
                                ? null : categorySnapshot(before),
                        "Tên=" + safeName
                                + "; Trạng thái=" + safeStatus
                                + "; Thứ tự=" + sortOrder,
                        SecurityAuditService.INFO,
                        SecurityAuditService.SUCCESS);
                return new ActionResult(
                        true,
                        categoryId > 0
                                ? "Đã cập nhật danh mục."
                                : "Đã tạo danh mục gốc.",
                        savedId);
            } catch (Exception exception) {
                connection.rollback();
                throw exception;
            } finally {
                connection.setAutoCommit(true);
            }
        } catch (Exception exception) {
            return new ActionResult(
                    false, readable(exception),
                    categoryId);
        }
    }

    private Actor ensureAdmin(
            Connection connection,
            int employeeId) throws SQLException {
        if (employeeId <= 0) {
            throw new SQLException(
                    "Phiên Admin không hợp lệ.");
        }
        try (PreparedStatement statement =
                     connection.prepareStatement("""
                             SELECT e.employeeID, e.role,
                                    e.status, a.username
                             FROM employee e
                             JOIN admin a ON a.adminID=e.adminID
                             WHERE e.employeeID=?
                             """)) {
            statement.setInt(1, employeeId);
            try (ResultSet resultSet =
                         statement.executeQuery()) {
                if (!resultSet.next()) {
                    throw new SQLException(
                            "Không tìm thấy tài khoản Admin.");
                }
                String role = resultSet.getString("role");
                String normalized = role == null
                        ? "" : role.toLowerCase(Locale.ROOT);
                if (!(normalized.contains("admin")
                        || normalized.contains("quản trị")
                        || normalized.contains("quan tri"))) {
                    throw new SQLException(
                            "Chỉ Admin được sử dụng chức năng này.");
                }
                if (!WORKING.equalsIgnoreCase(
                        resultSet.getString("status"))) {
                    throw new SQLException(
                            "Tài khoản Admin đã ngừng hoạt động.");
                }
                return new Actor(
                        employeeId,
                        resultSet.getString("username"),
                        role);
            }
        }
    }

    private AccountItem lockAccount(
            Connection connection,
            int employeeId) throws SQLException {
        try (PreparedStatement statement =
                     connection.prepareStatement("""
                             SELECT e.employeeID, e.adminID,
                                    e.employeeName, e.role,
                                    e.phone, e.address, e.status,
                                    e.updatedAt, a.username,
                                    a.failedLoginCount,
                                    a.lockedUntil, a.lastLoginAt,
                                    a.passwordChangedAt
                             FROM employee e
                             JOIN admin a ON a.adminID=e.adminID
                             WHERE e.employeeID=?
                             FOR UPDATE
                             """)) {
            statement.setInt(1, employeeId);
            try (ResultSet resultSet =
                         statement.executeQuery()) {
                return resultSet.next()
                        ? mapAccount(resultSet) : null;
            }
        }
    }

    private CategoryItem lockCategory(
            Connection connection,
            int categoryId) throws SQLException {
        try (PreparedStatement statement =
                     connection.prepareStatement("""
                             SELECT c.categoryID, c.categoryName,
                               c.description, c.status,
                               c.sortOrder, c.isSystem,
                               (SELECT COUNT(*)
                                FROM book b
                                WHERE b.categoryID=c.categoryID)
                                 bookCount
                             FROM category c
                             WHERE c.categoryID=?
                             FOR UPDATE
                             """)) {
            statement.setInt(1, categoryId);
            try (ResultSet resultSet =
                         statement.executeQuery()) {
                if (!resultSet.next()) return null;
                return new CategoryItem(
                        resultSet.getInt("categoryID"),
                        resultSet.getString("categoryName"),
                        resultSet.getString("description"),
                        resultSet.getString("status"),
                        resultSet.getInt("sortOrder"),
                        resultSet.getBoolean("isSystem"),
                        resultSet.getInt("bookCount"));
            }
        }
    }

    private AccountItem mapAccount(
            ResultSet resultSet) throws SQLException {
        return new AccountItem(
                resultSet.getInt("employeeID"),
                resultSet.getInt("adminID"),
                resultSet.getString("employeeName"),
                resultSet.getString("username"),
                resultSet.getString("role"),
                resultSet.getString("phone"),
                resultSet.getString("address"),
                resultSet.getString("status"),
                resultSet.getInt("failedLoginCount"),
                toLocal(resultSet.getTimestamp("lockedUntil")),
                toLocal(resultSet.getTimestamp("lastLoginAt")),
                toLocal(resultSet.getTimestamp(
                        "passwordChangedAt")),
                toLocal(resultSet.getTimestamp("updatedAt")));
    }

    private boolean usernameExists(
            Connection connection,
            String username,
            Integer exceptAdminId) throws SQLException {
        try (PreparedStatement statement =
                     connection.prepareStatement("""
                             SELECT COUNT(*)
                             FROM admin
                             WHERE LOWER(username)=LOWER(?)
                               AND (? IS NULL OR adminID<>?)
                             """)) {
            statement.setString(1, username);
            if (exceptAdminId == null) {
                statement.setNull(2, Types.INTEGER);
                statement.setNull(3, Types.INTEGER);
            } else {
                statement.setInt(2, exceptAdminId);
                statement.setInt(3, exceptAdminId);
            }
            try (ResultSet resultSet =
                         statement.executeQuery()) {
                return resultSet.next()
                        && resultSet.getInt(1) > 0;
            }
        }
    }

    private boolean categoryNameExists(
            Connection connection,
            String categoryName,
            Integer exceptId) throws SQLException {
        try (PreparedStatement statement =
                     connection.prepareStatement("""
                             SELECT COUNT(*)
                             FROM category
                             WHERE LOWER(TRIM(categoryName))
                               =LOWER(TRIM(?))
                               AND (? IS NULL OR categoryID<>?)
                             """)) {
            statement.setString(1, categoryName);
            if (exceptId == null) {
                statement.setNull(2, Types.INTEGER);
                statement.setNull(3, Types.INTEGER);
            } else {
                statement.setInt(2, exceptId);
                statement.setInt(3, exceptId);
            }
            try (ResultSet resultSet =
                         statement.executeQuery()) {
                return resultSet.next()
                        && resultSet.getInt(1) > 0;
            }
        }
    }

    private String validateAccount(
            String name,
            String username,
            String password,
            String role) {
        if (name.length() < 2 || name.length() > 100) {
            return "Tên nhân sự phải có từ 2 đến 100 ký tự.";
        }
        if (!username.matches(
                "[A-Za-z0-9._-]{4,50}")) {
            return "Tên đăng nhập cần 4–50 ký tự, "
                    + "chỉ gồm chữ, số, dấu chấm, _ hoặc -.";
        }
        if (!(ROLE_MANAGER.equals(role)
                || ROLE_STAFF.equals(role))) {
            return "Admin chỉ được tạo Manager hoặc Nhân viên.";
        }
        try {
            PasswordSecurityService
                    .validateRawPassword(password);
        } catch (IllegalArgumentException exception) {
            return exception.getMessage();
        }
        return null;
    }

    private String normalizeManagedRole(String role) {
        String value = role == null
                ? "" : role.trim().toLowerCase(Locale.ROOT);
        return value.contains("manager")
                || value.contains("quản lý")
                || value.contains("quan ly")
                ? ROLE_MANAGER : ROLE_STAFF;
    }

    private String normalizeFilter(String value) {
        if (value == null || value.isBlank()
                || "Tất cả".equalsIgnoreCase(value)) {
            return "";
        }
        if ("Đang hoạt động".equalsIgnoreCase(value)) {
            return "ACTIVE";
        }
        if ("Đã khóa".equalsIgnoreCase(value)) {
            return "LOCKED";
        }
        return value.trim();
    }

    private String accountSnapshot(AccountItem item) {
        return "Tên=" + safe(item.employeeName())
                + "; Vai trò=" + safe(item.role())
                + "; SĐT=" + safe(item.phone())
                + "; Trạng thái=" + safe(item.status());
    }

    private String categorySnapshot(CategoryItem item) {
        return "Tên=" + safe(item.categoryName())
                + "; Trạng thái=" + safe(item.status())
                + "; Thứ tự=" + item.sortOrder();
    }

    private String required(
            String value,
            String fallback,
            int maxLength) {
        String safeValue = value == null
                ? "" : value.trim();
        if (safeValue.isBlank()) return "";
        return safeValue.length() <= maxLength
                ? safeValue
                : safeValue.substring(0, maxLength);
    }

    private String blankToNull(String value) {
        return value == null || value.trim().isBlank()
                ? null : value.trim();
    }

    private String safe(String value) {
        return value == null || value.isBlank()
                ? "—" : value.trim();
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

    private LocalDateTime toLocal(Timestamp value) {
        return value == null
                ? null : value.toLocalDateTime();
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
