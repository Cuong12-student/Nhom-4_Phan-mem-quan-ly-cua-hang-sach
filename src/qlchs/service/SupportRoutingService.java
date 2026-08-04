package qlchs.service;

import qlchs.dao.DBConnect;

import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;

/**
 * Nguồn quy tắc duy nhất cho luồng chăm sóc khách hàng.
 *
 * AI trả lời ngay trên máy khách, Nhân viên xử lý ticket nghiệp vụ và Manager
 * xử lý ticket quản lý/escalation. Admin chỉ phụ trách hệ thống nên không còn
 * là một kênh chăm sóc khách hàng.
 */
public final class SupportRoutingService {

    public static final String ROLE_EMPLOYEE = "EMPLOYEE";
    public static final String ROLE_MANAGER = "MANAGER";

    private volatile boolean schemaReady;

    public synchronized void ensureSchema() {
        if (schemaReady) return;

        try (Connection connection = DBConnect.getConnection();
             Statement statement = connection.createStatement()) {
            statement.execute("""
                    CREATE TABLE IF NOT EXISTS supportrequest (
                        id INT NOT NULL AUTO_INCREMENT,
                        customerID INT NOT NULL,
                        relatedTransactionID INT NULL,
                        issueType VARCHAR(100) NULL,
                        title VARCHAR(200) NULL,
                        details TEXT NULL,
                        status VARCHAR(30) NOT NULL DEFAULT 'Mới',
                        priority VARCHAR(30) NOT NULL DEFAULT 'Bình thường',
                        channel VARCHAR(30) NOT NULL DEFAULT 'ELIBRARY',
                        assignedEmployeeID INT NULL,
                        handledByName VARCHAR(100) NULL,
                        lastReplyAt DATETIME NULL,
                        resolvedAt DATETIME NULL,
                        closedAt DATETIME NULL,
                        escalatedToManager TINYINT(1) NOT NULL DEFAULT 0,
                        escalationReason TEXT NULL,
                        targetRole VARCHAR(20) NOT NULL DEFAULT 'EMPLOYEE',
                        routedAt DATETIME NULL,
                        createdAt DATETIME NOT NULL
                            DEFAULT CURRENT_TIMESTAMP,
                        PRIMARY KEY (id)
                    ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
                      COLLATE=utf8mb4_unicode_ci
                    """);
            statement.execute("""
                    CREATE TABLE IF NOT EXISTS supportmessage (
                        messageID INT NOT NULL AUTO_INCREMENT,
                        requestID INT NOT NULL,
                        customerID INT NULL,
                        employeeID INT NULL,
                        senderType ENUM(
                            'CUSTOMER','EMPLOYEE','MANAGER','ADMIN'
                        ) NOT NULL,
                        senderName VARCHAR(100) NULL,
                        message TEXT NOT NULL,
                        isRead TINYINT(1) NOT NULL DEFAULT 0,
                        readAt DATETIME NULL,
                        createdAt DATETIME NOT NULL
                            DEFAULT CURRENT_TIMESTAMP,
                        PRIMARY KEY (messageID),
                        KEY idx_support_message_request (
                            requestID, createdAt
                        )
                    ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
                      COLLATE=utf8mb4_unicode_ci
                    """);

            tryExecute(statement, """
                    ALTER TABLE supportrequest
                    ADD COLUMN targetRole VARCHAR(20)
                    NOT NULL DEFAULT 'EMPLOYEE'
                    """);
            tryExecute(statement, """
                    ALTER TABLE supportrequest
                    ADD COLUMN routedAt DATETIME NULL
                    """);
            tryExecute(statement, """
                    ALTER TABLE supportrequest
                    ADD COLUMN escalatedToManager TINYINT(1)
                    NOT NULL DEFAULT 0
                    """);
            tryExecute(statement, """
                    ALTER TABLE supportrequest
                    ADD COLUMN escalationReason TEXT NULL
                    """);

            /*
             * Giữ ADMIN trong ENUM để lịch sử cũ vẫn đọc được, nhưng code mới
             * chỉ ghi EMPLOYEE hoặc MANAGER.
             */
            tryExecute(statement, """
                    ALTER TABLE supportmessage
                    MODIFY COLUMN senderType
                    ENUM('CUSTOMER','EMPLOYEE','MANAGER','ADMIN')
                    NOT NULL
                    """);

            tryExecute(statement, """
                    UPDATE supportrequest
                    SET targetRole = 'MANAGER',
                        routedAt = COALESCE(routedAt, createdAt)
                    WHERE issueType IN (
                        'Chat với Admin',
                        'Chat với Manager'
                    )
                       OR COALESCE(escalatedToManager, 0) = 1
                    """);
            tryExecute(statement, """
                    UPDATE supportrequest
                    SET issueType = 'Chat với Manager',
                        title = REPLACE(
                            COALESCE(title, 'Khách cần trao đổi với Manager'),
                            'Admin',
                            'Manager'
                        )
                    WHERE issueType = 'Chat với Admin'
                    """);
            tryExecute(statement, """
                    UPDATE supportrequest
                    SET issueType = 'Chat với Nhân viên',
                        targetRole = 'EMPLOYEE'
                    WHERE issueType = 'Chat trực tiếp'
                    """);
            tryExecute(statement, """
                    UPDATE supportrequest
                    SET targetRole = 'EMPLOYEE'
                    WHERE targetRole IS NULL
                       OR TRIM(targetRole) = ''
                    """);

            tryExecute(statement, """
                    CREATE INDEX idx_support_target_status
                    ON supportrequest(targetRole, status, createdAt)
                    """);
            schemaReady = true;
        } catch (SQLException exception) {
            throw new IllegalStateException(
                    "Không thể khởi tạo tuyến hỗ trợ khách hàng.",
                    exception
            );
        }
    }

    public static String targetRoleForMode(String mode) {
        return "Manager".equalsIgnoreCase(mode)
                ? ROLE_MANAGER : ROLE_EMPLOYEE;
    }

    public static String issueTypeForMode(String mode) {
        return ROLE_MANAGER.equals(targetRoleForMode(mode))
                ? "Chat với Manager"
                : "Chat với Nhân viên";
    }

    public static String titleForMode(String mode) {
        return ROLE_MANAGER.equals(targetRoleForMode(mode))
                ? "Khách cần trao đổi với Manager"
                : "Khách cần chat với Nhân viên";
    }

    public static String channelForMode(String mode) {
        return ROLE_MANAGER.equals(targetRoleForMode(mode))
                ? "ELIBRARY_MANAGER"
                : "ELIBRARY_EMPLOYEE";
    }

    /**
     * Hạng cao không nhận thêm lượt chat gian lận; ticket chỉ được nâng độ ưu
     * tiên để quyền lợi thành viên có ý nghĩa nhưng không chặn khách hạng thấp.
     */
    public static String priorityForRank(
            String customerRank,
            String targetRole
    ) {
        int rankIndex = RankService.rankIndex(customerRank);
        if (ROLE_MANAGER.equals(targetRole)) {
            if (rankIndex >= RankService.rankIndex(
                    RankService.DIAMOND)) {
                return "Khẩn cấp";
            }
            if (rankIndex >= RankService.rankIndex(
                    RankService.PLATINUM)) {
                return "Cao";
            }
            return "Bình thường";
        }
        return rankIndex >= RankService.rankIndex(
                RankService.PLATINUM)
                ? "Cao" : "Bình thường";
    }

    private void tryExecute(Statement statement, String sql) {
        try {
            statement.execute(sql);
        } catch (SQLException ignored) {
            /*
             * Các lệnh ALTER/INDEX là idempotent theo ý nghĩa: lỗi "đã tồn
             * tại" được bỏ qua để chạy tốt trên cả database cũ và mới.
             */
        }
    }
}
