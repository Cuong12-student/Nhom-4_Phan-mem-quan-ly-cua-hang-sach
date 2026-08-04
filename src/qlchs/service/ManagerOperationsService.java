package qlchs.service;

import qlchs.dao.DBConnect;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.Date;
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

/**
 * Nghiệp vụ Manager cho trung tâm duyệt, Manager Care và kho tổng.
 *
 * Các thao tác thay đổi trạng thái đều khóa bản ghi và chạy trong transaction.
 * Manager không thể duyệt hai lần, cấp vượt tồn kho tổng hoặc bỏ qua lịch sử
 * truy vết. Nhân viên chỉ nhận được lô có trạng thái ĐÃ CẤP.
 */
public final class ManagerOperationsService {

    private static final String VIETNAM_NOW_SQL =
            "SELECT UTC_TIMESTAMP() + INTERVAL 7 HOUR AS vietnamNow";
    private static final String PENDING_APPROVAL = "Chờ duyệt";
    private static final String PENDING_INVENTORY =
            "Chờ Manager duyệt";

    public record ActionResult(
            boolean success,
            String message,
            int targetId) {
    }

    public record ApprovalItem(
            int approvalId,
            String requestType,
            String sourceTable,
            Integer sourceId,
            Integer customerId,
            String customerName,
            Integer employeeId,
            String employeeName,
            String title,
            String details,
            BigDecimal amount,
            String status,
            String managerNote,
            LocalDateTime createdAt,
            LocalDateTime decidedAt) {
    }

    public record ApprovalStats(
            int pending,
            int approvedToday,
            int rejectedToday) {
    }

    public record InventoryStats(
            long centralUnits,
            int pendingRequests,
            int lowStockItems,
            int activeSuppliers) {
    }

    public record StockItem(
            int bookId,
            String bookName,
            String author,
            int centralQuantity,
            int staffQuantity,
            int storeQuantity,
            int webQuantity,
            int pendingRequestQuantity,
            int pendingReceiveQuantity,
            String linkStatus,
            String staffNote) {
    }

    public record InventoryRequestItem(
            int requestId,
            int bookId,
            String bookName,
            int employeeId,
            String employeeName,
            int requestQuantity,
            String note,
            String status,
            String managerNote,
            LocalDateTime createdAt,
            LocalDateTime decidedAt) {
    }

    public record SupplierItem(
            int supplierId,
            String supplierName,
            String phone,
            String email,
            String address,
            String status,
            int receiptCount,
            LocalDateTime updatedAt) {

        @Override
        public String toString() {
            return supplierName + " • #" + supplierId;
        }
    }

    public record BookOption(
            int bookId,
            String bookName,
            String author) {

        @Override
        public String toString() {
            return bookName + " • " + author;
        }
    }

    public record ReceiptItem(
            int receiptId,
            String receiptCode,
            String supplierName,
            String bookName,
            int quantity,
            BigDecimal unitCost,
            BigDecimal totalAmount,
            String managerName,
            LocalDateTime receivedAt) {
    }

    public void ensureSchema() {
        try (Connection connection = DBConnect.getConnection();
             Statement statement = connection.createStatement()) {
            statement.execute("""
                    CREATE TABLE IF NOT EXISTS manager_approval (
                        approvalID INT NOT NULL AUTO_INCREMENT,
                        requestType VARCHAR(100) NOT NULL,
                        sourceTable VARCHAR(100) NULL,
                        sourceID INT NULL,
                        customerID INT NULL,
                        employeeID INT NULL,
                        title VARCHAR(255) NULL,
                        details TEXT NULL,
                        amount DECIMAL(18,2) DEFAULT 0,
                        status VARCHAR(30) DEFAULT 'Chờ duyệt',
                        managerID INT NULL,
                        managerNote TEXT NULL,
                        createdAt DATETIME DEFAULT CURRENT_TIMESTAMP,
                        decidedAt DATETIME NULL,
                        PRIMARY KEY (approvalID),
                        KEY idx_manager_approval_status(
                            status, createdAt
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
                        PRIMARY KEY (logID),
                        KEY idx_manager_action(
                            managerID, createdAt
                        )
                    ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
                      COLLATE=utf8mb4_unicode_ci
                    """);

            statement.execute("""
                    CREATE TABLE IF NOT EXISTS inventory_balance (
                        bookID INT NOT NULL,
                        locationCode VARCHAR(20) NOT NULL,
                        quantity INT NOT NULL DEFAULT 0,
                        updatedAt DATETIME DEFAULT CURRENT_TIMESTAMP
                            ON UPDATE CURRENT_TIMESTAMP,
                        PRIMARY KEY(bookID, locationCode),
                        KEY idx_inventory_location(locationCode)
                    ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
                      COLLATE=utf8mb4_unicode_ci
                    """);

            statement.execute("""
                    CREATE TABLE IF NOT EXISTS inventory_request (
                        requestID INT NOT NULL AUTO_INCREMENT,
                        bookID INT NOT NULL,
                        employeeID INT NOT NULL,
                        requestQuantity INT NOT NULL,
                        note VARCHAR(255) NULL,
                        status VARCHAR(30)
                            DEFAULT 'Chờ Manager duyệt',
                        createdAt DATETIME DEFAULT CURRENT_TIMESTAMP,
                        decidedAt DATETIME NULL,
                        managerID INT NULL,
                        managerNote VARCHAR(500) NULL,
                        PRIMARY KEY(requestID),
                        KEY idx_inventory_request_employee(employeeID),
                        KEY idx_inventory_request_status(status)
                    ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
                      COLLATE=utf8mb4_unicode_ci
                    """);

            statement.execute("""
                    CREATE TABLE IF NOT EXISTS inventory_transfer (
                        transferID INT NOT NULL AUTO_INCREMENT,
                        bookID INT NOT NULL,
                        fromLocation VARCHAR(20) NOT NULL,
                        toLocation VARCHAR(20) NOT NULL,
                        quantity INT NOT NULL,
                        status VARCHAR(30) DEFAULT 'Chờ duyệt',
                        requestedByEmployeeID INT NULL,
                        approvedByManagerID INT NULL,
                        receivedByEmployeeID INT NULL,
                        note VARCHAR(255) NULL,
                        createdAt DATETIME DEFAULT CURRENT_TIMESTAMP,
                        approvedAt DATETIME NULL,
                        receivedAt DATETIME NULL,
                        PRIMARY KEY(transferID),
                        KEY idx_transfer_destination(
                            toLocation, status
                        )
                    ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
                      COLLATE=utf8mb4_unicode_ci
                    """);

            statement.execute("""
                    CREATE TABLE IF NOT EXISTS inventory_audit (
                        auditID INT NOT NULL AUTO_INCREMENT,
                        bookID INT NOT NULL,
                        employeeID INT NULL,
                        actionType VARCHAR(60) NOT NULL,
                        fromLocation VARCHAR(20) NULL,
                        toLocation VARCHAR(20) NULL,
                        quantity INT NOT NULL DEFAULT 0,
                        referenceType VARCHAR(40) NULL,
                        referenceID INT NULL,
                        note VARCHAR(255) NULL,
                        createdAt DATETIME DEFAULT CURRENT_TIMESTAMP,
                        PRIMARY KEY(auditID),
                        KEY idx_inventory_audit_book(
                            bookID, createdAt
                        )
                    ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
                      COLLATE=utf8mb4_unicode_ci
                    """);

            statement.execute("""
                    CREATE TABLE IF NOT EXISTS book_supplier (
                        supplierID INT NOT NULL AUTO_INCREMENT,
                        supplierName VARCHAR(160) NOT NULL,
                        phone VARCHAR(30) NULL,
                        email VARCHAR(160) NULL,
                        address VARCHAR(255) NULL,
                        status VARCHAR(30) NOT NULL
                            DEFAULT 'Đang hợp tác',
                        createdByManagerID INT NULL,
                        createdAt DATETIME DEFAULT CURRENT_TIMESTAMP,
                        updatedAt DATETIME DEFAULT CURRENT_TIMESTAMP
                            ON UPDATE CURRENT_TIMESTAMP,
                        PRIMARY KEY(supplierID),
                        UNIQUE KEY uk_book_supplier_name(supplierName)
                    ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
                      COLLATE=utf8mb4_unicode_ci
                    """);

            statement.execute("""
                    CREATE TABLE IF NOT EXISTS inventory_receipt (
                        receiptID INT NOT NULL AUTO_INCREMENT,
                        receiptCode VARCHAR(80) NOT NULL,
                        supplierID INT NOT NULL,
                        managerID INT NOT NULL,
                        totalQuantity INT NOT NULL DEFAULT 0,
                        totalAmount DECIMAL(18,2) NOT NULL DEFAULT 0,
                        status VARCHAR(30) NOT NULL DEFAULT 'Đã nhập',
                        note VARCHAR(500) NULL,
                        receivedAt DATETIME NOT NULL,
                        createdAt DATETIME DEFAULT CURRENT_TIMESTAMP,
                        PRIMARY KEY(receiptID),
                        UNIQUE KEY uk_inventory_receipt_code(
                            receiptCode
                        ),
                        KEY idx_inventory_receipt_supplier(
                            supplierID, receivedAt
                        )
                    ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
                      COLLATE=utf8mb4_unicode_ci
                    """);

            statement.execute("""
                    CREATE TABLE IF NOT EXISTS inventory_receipt_item (
                        receiptItemID INT NOT NULL AUTO_INCREMENT,
                        receiptID INT NOT NULL,
                        bookID INT NOT NULL,
                        quantity INT NOT NULL,
                        unitCost DECIMAL(18,2) NOT NULL DEFAULT 0,
                        lineTotal DECIMAL(18,2) NOT NULL DEFAULT 0,
                        PRIMARY KEY(receiptItemID),
                        KEY idx_receipt_item_receipt(receiptID),
                        KEY idx_receipt_item_book(bookID)
                    ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
                      COLLATE=utf8mb4_unicode_ci
                    """);

            tryAlter(statement, """
                    ALTER TABLE inventory_request
                    ADD COLUMN managerNote VARCHAR(500) NULL
                    """);
            tryAlter(statement, """
                    ALTER TABLE supportrequest
                    ADD COLUMN managerAcceptedAt DATETIME NULL
                    """);
            tryAlter(statement, """
                    ALTER TABLE supportrequest
                    ADD COLUMN slaDueAt DATETIME NULL
                    """);
            tryAlter(statement, """
                    ALTER TABLE supportrequest
                    ADD COLUMN resolutionNote VARCHAR(500) NULL
                    """);

            statement.executeUpdate("""
                    INSERT IGNORE INTO inventory_balance(
                        bookID, locationCode, quantity
                    )
                    SELECT bookID, 'CENTRAL', 0 FROM book
                    """);
            statement.executeUpdate("""
                    INSERT IGNORE INTO inventory_balance(
                        bookID, locationCode, quantity
                    )
                    SELECT bookID, 'STAFF', 0 FROM book
                    """);
            statement.executeUpdate("""
                    INSERT IGNORE INTO inventory_balance(
                        bookID, locationCode, quantity
                    )
                    SELECT bookID, 'STORE',
                           GREATEST(COALESCE(quantity,0),0)
                    FROM book
                    """);
            statement.executeUpdate("""
                    INSERT IGNORE INTO inventory_balance(
                        bookID, locationCode, quantity
                    )
                    SELECT bookID, 'WEB',
                           GREATEST(COALESCE(quantity,0),0)
                    FROM book
                    """);
        } catch (SQLException exception) {
            throw new IllegalStateException(
                    "Không thể khởi tạo nghiệp vụ Manager.",
                    exception);
        }
    }

    public List<ApprovalItem> loadApprovals(
            String statusFilter,
            String keyword) {
        String status = statusFilter == null
                || "Tất cả".equalsIgnoreCase(statusFilter)
                ? "" : statusFilter.trim();
        String cleanKeyword = keyword == null
                ? "" : keyword.trim().toLowerCase();
        String sql = """
                SELECT ma.*, c.customerName, e.employeeName
                FROM manager_approval ma
                LEFT JOIN customer c
                  ON c.customerID=ma.customerID
                LEFT JOIN employee e
                  ON e.employeeID=ma.employeeID
                WHERE (?='' OR ma.status=?)
                  AND (
                    ?=''
                    OR LOWER(COALESCE(ma.requestType,'')) LIKE ?
                    OR LOWER(COALESCE(ma.title,'')) LIKE ?
                    OR LOWER(COALESCE(ma.details,'')) LIKE ?
                    OR LOWER(COALESCE(c.customerName,'')) LIKE ?
                    OR LOWER(COALESCE(e.employeeName,'')) LIKE ?
                  )
                ORDER BY
                  CASE ma.status
                    WHEN 'Chờ duyệt' THEN 0 ELSE 1
                  END,
                  ma.createdAt DESC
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
            statement.setString(7, like);
            statement.setString(8, like);
            try (ResultSet resultSet = statement.executeQuery()) {
                List<ApprovalItem> result = new ArrayList<>();
                while (resultSet.next()) {
                    result.add(mapApproval(resultSet));
                }
                return result;
            }
        } catch (SQLException exception) {
            throw new IllegalStateException(
                    "Không tải được trung tâm duyệt.",
                    exception);
        }
    }

    public ApprovalStats loadApprovalStats() {
        String sql = """
                SELECT
                  SUM(status='Chờ duyệt') pending,
                  SUM(status='Đã duyệt'
                      AND DATE(decidedAt)=DATE(
                        UTC_TIMESTAMP()+INTERVAL 7 HOUR
                      )) approvedToday,
                  SUM(status='Từ chối'
                      AND DATE(decidedAt)=DATE(
                        UTC_TIMESTAMP()+INTERVAL 7 HOUR
                      )) rejectedToday
                FROM manager_approval
                """;
        try (Connection connection = DBConnect.getConnection();
             PreparedStatement statement =
                     connection.prepareStatement(sql);
             ResultSet resultSet = statement.executeQuery()) {
            if (!resultSet.next()) {
                return new ApprovalStats(0, 0, 0);
            }
            return new ApprovalStats(
                    resultSet.getInt("pending"),
                    resultSet.getInt("approvedToday"),
                    resultSet.getInt("rejectedToday"));
        } catch (SQLException exception) {
            throw new IllegalStateException(
                    "Không tải được thống kê duyệt.",
                    exception);
        }
    }

    public ActionResult decideApproval(
            int managerId,
            int approvalId,
            boolean approve,
            String managerName,
            String managerNote) {
        String note = cleanNote(managerNote);
        if (approvalId <= 0) {
            return new ActionResult(
                    false, "Yêu cầu duyệt không hợp lệ.", approvalId);
        }
        if (note.length() < 5) {
            return new ActionResult(
                    false,
                    "Manager phải nhập căn cứ tối thiểu 5 ký tự.",
                    approvalId);
        }
        try (Connection connection = DBConnect.getConnection()) {
            connection.setAutoCommit(false);
            try {
                ensureManagerRole(connection, managerId);
                LocalDateTime serverAt = serverNow(connection);
                ApprovalItem approval =
                        loadApprovalForUpdate(
                                connection, approvalId);
                if (approval == null) {
                    connection.rollback();
                    return new ActionResult(
                            false,
                            "Không tìm thấy yêu cầu duyệt.",
                            approvalId);
                }
                if (!PENDING_APPROVAL.equalsIgnoreCase(
                        approval.status())) {
                    connection.rollback();
                    return new ActionResult(
                            false,
                            "Yêu cầu đã được xử lý ở phiên khác.",
                            approvalId);
                }

                if ("supportrequest".equalsIgnoreCase(
                        approval.sourceTable())
                        && approval.sourceId() != null) {
                    applySupportApprovalDecision(
                            connection,
                            approval,
                            approve,
                            managerId,
                            safeManagerName(managerName),
                            note,
                            serverAt);
                }

                String finalStatus =
                        approve ? "Đã duyệt" : "Từ chối";
                try (PreparedStatement statement =
                             connection.prepareStatement("""
                                     UPDATE manager_approval
                                     SET status=?, managerID=?,
                                         managerNote=?, decidedAt=?
                                     WHERE approvalID=?
                                       AND status='Chờ duyệt'
                                     """)) {
                    statement.setString(1, finalStatus);
                    statement.setInt(2, managerId);
                    statement.setString(3, note);
                    statement.setTimestamp(
                            4, Timestamp.valueOf(serverAt));
                    statement.setInt(5, approvalId);
                    if (statement.executeUpdate() != 1) {
                        throw new SQLException(
                                "Yêu cầu vừa được xử lý ở phiên khác.");
                    }
                }
                insertManagerLog(
                        connection,
                        managerId,
                        approve
                                ? "DUYET_YEU_CAU"
                                : "TU_CHOI_YEU_CAU",
                        "manager_approval",
                        approvalId,
                        note,
                        serverAt);
                connection.commit();
                return new ActionResult(
                        true,
                        approve
                                ? "Đã duyệt yêu cầu và mở luồng xử lý."
                                : "Đã từ chối và trả về đúng bộ phận.",
                        approvalId);
            } catch (Exception exception) {
                connection.rollback();
                throw exception;
            } finally {
                connection.setAutoCommit(true);
            }
        } catch (Exception exception) {
            throw new IllegalStateException(
                    "Không thể xử lý yêu cầu duyệt.",
                    exception);
        }
    }

    public ActionResult claimSupportTicket(
            int managerId,
            int requestId,
            String managerName) {
        if (requestId <= 0) {
            return new ActionResult(
                    false, "Ticket không hợp lệ.", requestId);
        }
        try (Connection connection = DBConnect.getConnection()) {
            connection.setAutoCommit(false);
            try {
                ensureManagerRole(connection, managerId);
                LocalDateTime serverAt = serverNow(connection);
                SupportLock support =
                        loadSupportForUpdate(connection, requestId);
                if (support == null
                        || !"MANAGER".equalsIgnoreCase(
                        support.targetRole())
                        || support.closed()) {
                    connection.rollback();
                    return new ActionResult(
                            false,
                            "Ticket không còn ở Manager Care.",
                            requestId);
                }
                if (hasPendingSupportApproval(
                        connection, requestId)) {
                    connection.rollback();
                    return new ActionResult(
                            false,
                            "Ticket phải được duyệt trước khi nhận xử lý.",
                            requestId);
                }
                LocalDateTime dueAt =
                        support.slaDueAt() == null
                        ? serverAt.plusHours(
                                slaHours(support.priority()))
                        : support.slaDueAt();
                try (PreparedStatement statement =
                             connection.prepareStatement("""
                                     UPDATE supportrequest
                                     SET status='Đang xử lý',
                                         assignedEmployeeID=?,
                                         handledByName=?,
                                         managerAcceptedAt=COALESCE(
                                           managerAcceptedAt, ?),
                                         slaDueAt=COALESCE(slaDueAt, ?)
                                     WHERE id=?
                                       AND targetRole='MANAGER'
                                     """)) {
                    statement.setInt(1, managerId);
                    statement.setString(
                            2, safeManagerName(managerName));
                    statement.setTimestamp(
                            3, Timestamp.valueOf(serverAt));
                    statement.setTimestamp(
                            4, Timestamp.valueOf(dueAt));
                    statement.setInt(5, requestId);
                    statement.executeUpdate();
                }
                insertManagerLog(
                        connection, managerId,
                        "NHAN_TICKET_MANAGER",
                        "supportrequest", requestId,
                        "Manager nhận xử lý ticket.",
                        serverAt);
                connection.commit();
                return new ActionResult(
                        true,
                        "Đã nhận ticket • SLA đến "
                                + dueAt.format(
                                DateTimeFormatter.ofPattern(
                                        "dd/MM HH:mm")),
                        requestId);
            } catch (Exception exception) {
                connection.rollback();
                throw exception;
            } finally {
                connection.setAutoCommit(true);
            }
        } catch (Exception exception) {
            throw new IllegalStateException(
                    "Không thể nhận ticket.", exception);
        }
    }

    public ActionResult replySupportTicket(
            int managerId,
            int requestId,
            int customerId,
            String managerName,
            String message) {
        String cleanMessage = message == null
                ? "" : message.trim();
        if (cleanMessage.length() < 3) {
            return new ActionResult(
                    false,
                    "Nội dung phản hồi quá ngắn.",
                    requestId);
        }
        try (Connection connection = DBConnect.getConnection()) {
            connection.setAutoCommit(false);
            try {
                ensureManagerRole(connection, managerId);
                LocalDateTime serverAt = serverNow(connection);
                SupportLock support =
                        loadSupportForUpdate(connection, requestId);
                if (support == null
                        || !"MANAGER".equalsIgnoreCase(
                        support.targetRole())
                        || support.closed()) {
                    connection.rollback();
                    return new ActionResult(
                            false,
                            "Ticket không còn ở Manager Care.",
                            requestId);
                }
                if (hasPendingSupportApproval(
                        connection, requestId)) {
                    connection.rollback();
                    return new ActionResult(
                            false,
                            "Ticket chưa được duyệt tiếp nhận.",
                            requestId);
                }
                insertSupportMessage(
                        connection,
                        requestId,
                        customerId,
                        managerId,
                        "Manager • "
                                + safeManagerName(managerName),
                        cleanMessage,
                        serverAt);
                LocalDateTime dueAt =
                        support.slaDueAt() == null
                        ? serverAt.plusHours(
                                slaHours(support.priority()))
                        : support.slaDueAt();
                try (PreparedStatement statement =
                             connection.prepareStatement("""
                                     UPDATE supportrequest
                                     SET status='Đã phản hồi',
                                         assignedEmployeeID=?,
                                         handledByName=?,
                                         lastReplyAt=?,
                                         managerAcceptedAt=COALESCE(
                                           managerAcceptedAt, ?),
                                         slaDueAt=COALESCE(slaDueAt, ?)
                                     WHERE id=?
                                       AND targetRole='MANAGER'
                                     """)) {
                    statement.setInt(1, managerId);
                    statement.setString(
                            2, safeManagerName(managerName));
                    statement.setTimestamp(
                            3, Timestamp.valueOf(serverAt));
                    statement.setTimestamp(
                            4, Timestamp.valueOf(serverAt));
                    statement.setTimestamp(
                            5, Timestamp.valueOf(dueAt));
                    statement.setInt(6, requestId);
                    statement.executeUpdate();
                }
                insertManagerLog(
                        connection, managerId,
                        "PHAN_HOI_TICKET",
                        "supportrequest", requestId,
                        cleanMessage, serverAt);
                connection.commit();
                return new ActionResult(
                        true,
                        "Đã gửi phản hồi cho Khách hàng.",
                        requestId);
            } catch (Exception exception) {
                connection.rollback();
                throw exception;
            } finally {
                connection.setAutoCommit(true);
            }
        } catch (Exception exception) {
            throw new IllegalStateException(
                    "Không thể phản hồi ticket.",
                    exception);
        }
    }

    public ActionResult resolveSupportTicket(
            int managerId,
            int requestId,
            int customerId,
            String managerName,
            String resolutionNote) {
        String note = cleanNote(resolutionNote);
        try (Connection connection = DBConnect.getConnection()) {
            connection.setAutoCommit(false);
            try {
                ensureManagerRole(connection, managerId);
                LocalDateTime serverAt = serverNow(connection);
                SupportLock support =
                        loadSupportForUpdate(connection, requestId);
                if (support == null
                        || !"MANAGER".equalsIgnoreCase(
                        support.targetRole())
                        || support.closed()) {
                    connection.rollback();
                    return new ActionResult(
                            false,
                            "Ticket không còn ở Manager Care.",
                            requestId);
                }
                if (hasPendingSupportApproval(
                        connection, requestId)) {
                    connection.rollback();
                    return new ActionResult(
                            false,
                            "Ticket chưa được duyệt tiếp nhận.",
                            requestId);
                }
                if (note.length() >= 5) {
                    insertSupportMessage(
                            connection,
                            requestId,
                            customerId,
                            managerId,
                            "Manager • "
                                    + safeManagerName(managerName),
                            note,
                            serverAt);
                } else if (!hasManagerReply(
                        connection, requestId)) {
                    connection.rollback();
                    return new ActionResult(
                            false,
                            "Hãy phản hồi giải pháp cho Khách hàng "
                                    + "trước khi hoàn thành ticket.",
                            requestId);
                } else {
                    note =
                            "Đã xử lý theo phản hồi gần nhất "
                                    + "của Manager.";
                }
                try (PreparedStatement statement =
                             connection.prepareStatement("""
                                     UPDATE supportrequest
                                     SET status='Đã hoàn thành',
                                         resolvedAt=?,
                                         closedAt=?,
                                         handledByName=?,
                                         resolutionNote=?
                                     WHERE id=?
                                       AND targetRole='MANAGER'
                                     """)) {
                    statement.setTimestamp(
                            1, Timestamp.valueOf(serverAt));
                    statement.setTimestamp(
                            2, Timestamp.valueOf(serverAt));
                    statement.setString(
                            3, safeManagerName(managerName));
                    statement.setString(4, note);
                    statement.setInt(5, requestId);
                    statement.executeUpdate();
                }
                insertManagerLog(
                        connection, managerId,
                        "HOAN_THANH_TICKET",
                        "supportrequest", requestId,
                        note, serverAt);
                connection.commit();
                return new ActionResult(
                        true,
                        "Đã hoàn thành ticket và lưu giải pháp.",
                        requestId);
            } catch (Exception exception) {
                connection.rollback();
                throw exception;
            } finally {
                connection.setAutoCommit(true);
            }
        } catch (Exception exception) {
            throw new IllegalStateException(
                    "Không thể hoàn thành ticket.",
                    exception);
        }
    }

    public InventoryStats loadInventoryStats() {
        String sql = """
                SELECT
                  COALESCE((
                    SELECT SUM(quantity)
                    FROM inventory_balance
                    WHERE locationCode='CENTRAL'
                  ),0) centralUnits,
                  COALESCE((
                    SELECT COUNT(*)
                    FROM inventory_request
                    WHERE status='Chờ Manager duyệt'
                  ),0) pendingRequests,
                  COALESCE((
                    SELECT COUNT(*)
                    FROM book b
                    LEFT JOIN inventory_balance s
                      ON s.bookID=b.bookID
                     AND s.locationCode='STORE'
                    LEFT JOIN inventory_balance w
                      ON w.bookID=b.bookID
                     AND w.locationCode='WEB'
                    WHERE COALESCE(s.quantity,b.quantity)<10
                       OR COALESCE(w.quantity,b.quantity)<10
                  ),0) lowStockItems,
                  COALESCE((
                    SELECT COUNT(*)
                    FROM book_supplier
                    WHERE status='Đang hợp tác'
                  ),0) activeSuppliers
                """;
        try (Connection connection = DBConnect.getConnection();
             PreparedStatement statement =
                     connection.prepareStatement(sql);
             ResultSet resultSet = statement.executeQuery()) {
            if (!resultSet.next()) {
                return new InventoryStats(0, 0, 0, 0);
            }
            return new InventoryStats(
                    resultSet.getLong("centralUnits"),
                    resultSet.getInt("pendingRequests"),
                    resultSet.getInt("lowStockItems"),
                    resultSet.getInt("activeSuppliers"));
        } catch (SQLException exception) {
            throw new IllegalStateException(
                    "Không tải được thống kê kho.",
                    exception);
        }
    }

    public List<StockItem> loadStockItems(
            String keyword,
            String filter) {
        String cleanKeyword = keyword == null
                ? "" : keyword.trim().toLowerCase();
        String cleanFilter = filter == null
                ? "Tất cả" : filter.trim();
        String sql = """
                SELECT b.bookID, b.bookName, b.author,
                       b.linkStatus, b.staffNote,
                       COALESCE(c.quantity,0) centralQuantity,
                       COALESCE(st.quantity,0) staffQuantity,
                       COALESCE(s.quantity,b.quantity)
                         storeQuantity,
                       COALESCE(w.quantity,b.quantity)
                         webQuantity,
                       COALESCE((
                         SELECT SUM(r.requestQuantity)
                         FROM inventory_request r
                         WHERE r.bookID=b.bookID
                           AND r.status='Chờ Manager duyệt'
                       ),0) pendingRequestQuantity,
                       COALESCE((
                         SELECT SUM(t.quantity)
                         FROM inventory_transfer t
                         WHERE t.bookID=b.bookID
                           AND t.toLocation='STAFF'
                           AND t.status='ĐÃ CẤP'
                       ),0) pendingReceiveQuantity
                FROM book b
                LEFT JOIN inventory_balance c
                  ON c.bookID=b.bookID
                 AND c.locationCode='CENTRAL'
                LEFT JOIN inventory_balance st
                  ON st.bookID=b.bookID
                 AND st.locationCode='STAFF'
                LEFT JOIN inventory_balance s
                  ON s.bookID=b.bookID
                 AND s.locationCode='STORE'
                LEFT JOIN inventory_balance w
                  ON w.bookID=b.bookID
                 AND w.locationCode='WEB'
                WHERE (
                  ?=''
                  OR LOWER(COALESCE(b.bookName,'')) LIKE ?
                  OR LOWER(COALESCE(b.author,'')) LIKE ?
                  OR LOWER(COALESCE(b.linkStatus,'')) LIKE ?
                )
                  AND (
                    ?='Tất cả'
                    OR (?='Cần bổ sung'
                        AND (
                          COALESCE(s.quantity,b.quantity)<10
                          OR COALESCE(w.quantity,b.quantity)<10
                        ))
                    OR (?='Kho tổng trống'
                        AND COALESCE(c.quantity,0)=0)
                    OR (?='Link lỗi'
                        AND COALESCE(b.linkStatus,'OK')<>'OK')
                  )
                ORDER BY
                  CASE
                    WHEN COALESCE((
                      SELECT SUM(r.requestQuantity)
                      FROM inventory_request r
                      WHERE r.bookID=b.bookID
                        AND r.status='Chờ Manager duyệt'
                    ),0)>0 THEN 0
                    WHEN COALESCE(s.quantity,b.quantity)<10
                      OR COALESCE(w.quantity,b.quantity)<10
                      THEN 1
                    ELSE 2
                  END,
                  b.bookID DESC
                LIMIT 200
                """;
        try (Connection connection = DBConnect.getConnection();
             PreparedStatement statement =
                     connection.prepareStatement(sql)) {
            String like = "%" + cleanKeyword + "%";
            statement.setString(1, cleanKeyword);
            statement.setString(2, like);
            statement.setString(3, like);
            statement.setString(4, like);
            statement.setString(5, cleanFilter);
            statement.setString(6, cleanFilter);
            statement.setString(7, cleanFilter);
            statement.setString(8, cleanFilter);
            try (ResultSet resultSet = statement.executeQuery()) {
                List<StockItem> result = new ArrayList<>();
                while (resultSet.next()) {
                    result.add(new StockItem(
                            resultSet.getInt("bookID"),
                            resultSet.getString("bookName"),
                            resultSet.getString("author"),
                            resultSet.getInt("centralQuantity"),
                            resultSet.getInt("staffQuantity"),
                            resultSet.getInt("storeQuantity"),
                            resultSet.getInt("webQuantity"),
                            resultSet.getInt(
                                    "pendingRequestQuantity"),
                            resultSet.getInt(
                                    "pendingReceiveQuantity"),
                            resultSet.getString("linkStatus"),
                            resultSet.getString("staffNote")));
                }
                return result;
            }
        } catch (SQLException exception) {
            throw new IllegalStateException(
                    "Không tải được kho tổng.",
                    exception);
        }
    }

    public List<InventoryRequestItem> loadInventoryRequests(
            String statusFilter) {
        String status = statusFilter == null
                || "Tất cả".equalsIgnoreCase(statusFilter)
                ? "" : statusFilter.trim();
        String sql = """
                SELECT r.*, b.bookName, e.employeeName
                FROM inventory_request r
                JOIN book b ON b.bookID=r.bookID
                JOIN employee e ON e.employeeID=r.employeeID
                WHERE (?='' OR r.status=?)
                ORDER BY
                  CASE r.status
                    WHEN 'Chờ Manager duyệt' THEN 0 ELSE 1
                  END,
                  r.createdAt DESC
                LIMIT 100
                """;
        try (Connection connection = DBConnect.getConnection();
             PreparedStatement statement =
                     connection.prepareStatement(sql)) {
            statement.setString(1, status);
            statement.setString(2, status);
            try (ResultSet resultSet = statement.executeQuery()) {
                List<InventoryRequestItem> result =
                        new ArrayList<>();
                while (resultSet.next()) {
                    result.add(new InventoryRequestItem(
                            resultSet.getInt("requestID"),
                            resultSet.getInt("bookID"),
                            resultSet.getString("bookName"),
                            resultSet.getInt("employeeID"),
                            resultSet.getString("employeeName"),
                            resultSet.getInt("requestQuantity"),
                            resultSet.getString("note"),
                            resultSet.getString("status"),
                            resultSet.getString("managerNote"),
                            toLocalDateTime(
                                    resultSet.getTimestamp(
                                            "createdAt")),
                            toLocalDateTime(
                                    resultSet.getTimestamp(
                                            "decidedAt"))));
                }
                return result;
            }
        } catch (SQLException exception) {
            throw new IllegalStateException(
                    "Không tải được yêu cầu cấp hàng.",
                    exception);
        }
    }

    public ActionResult decideInventoryRequest(
            int managerId,
            int requestId,
            boolean approve,
            String managerNote) {
        String note = cleanNote(managerNote);
        if (requestId <= 0) {
            return new ActionResult(
                    false, "Yêu cầu cấp hàng không hợp lệ.", requestId);
        }
        if (note.length() < 5) {
            return new ActionResult(
                    false,
                    "Manager phải nhập ghi chú tối thiểu 5 ký tự.",
                    requestId);
        }
        try (Connection connection = DBConnect.getConnection()) {
            connection.setAutoCommit(false);
            try {
                ensureManagerRole(connection, managerId);
                LocalDateTime serverAt = serverNow(connection);
                InventoryRequestLock request =
                        loadInventoryRequestForUpdate(
                                connection, requestId);
                if (request == null) {
                    connection.rollback();
                    return new ActionResult(
                            false,
                            "Không tìm thấy yêu cầu cấp hàng.",
                            requestId);
                }
                if (!PENDING_INVENTORY.equalsIgnoreCase(
                        request.status())) {
                    connection.rollback();
                    return new ActionResult(
                            false,
                            "Yêu cầu đã được xử lý ở phiên khác.",
                            requestId);
                }

                if (approve) {
                    ensureBalanceRow(
                            connection,
                            request.bookId(),
                            "CENTRAL");
                    int available = lockInventoryQuantity(
                            connection,
                            request.bookId(),
                            "CENTRAL");
                    if (available < request.quantity()) {
                        connection.rollback();
                        return new ActionResult(
                                false,
                                "Kho tổng chỉ còn " + available
                                        + " cuốn; không đủ cấp "
                                        + request.quantity() + " cuốn.",
                                requestId);
                    }
                    try (PreparedStatement statement =
                                 connection.prepareStatement("""
                                         UPDATE inventory_balance
                                         SET quantity=quantity-?
                                         WHERE bookID=?
                                           AND locationCode='CENTRAL'
                                           AND quantity>=?
                                         """)) {
                        statement.setInt(1, request.quantity());
                        statement.setInt(2, request.bookId());
                        statement.setInt(3, request.quantity());
                        if (statement.executeUpdate() != 1) {
                            throw new SQLException(
                                    "Tồn kho vừa thay đổi, "
                                            + "vui lòng tải lại.");
                        }
                    }
                    int transferId;
                    try (PreparedStatement statement =
                                 connection.prepareStatement("""
                                         INSERT INTO inventory_transfer(
                                           bookID, fromLocation,
                                           toLocation, quantity,
                                           status,
                                           requestedByEmployeeID,
                                           approvedByManagerID,
                                           note, createdAt, approvedAt
                                         ) VALUES(
                                           ?, 'CENTRAL', 'STAFF', ?,
                                           'ĐÃ CẤP', ?, ?, ?, ?, ?
                                         )
                                         """,
                                         Statement.RETURN_GENERATED_KEYS)) {
                        statement.setInt(1, request.bookId());
                        statement.setInt(2, request.quantity());
                        statement.setInt(
                                3, request.employeeId());
                        statement.setInt(4, managerId);
                        statement.setString(5, note);
                        statement.setTimestamp(
                                6, Timestamp.valueOf(serverAt));
                        statement.setTimestamp(
                                7, Timestamp.valueOf(serverAt));
                        statement.executeUpdate();
                        try (ResultSet keys =
                                     statement.getGeneratedKeys()) {
                            if (!keys.next()) {
                                throw new SQLException(
                                        "Không tạo được mã lô cấp.");
                            }
                            transferId = keys.getInt(1);
                        }
                    }
                    insertInventoryAudit(
                            connection,
                            request.bookId(),
                            managerId,
                            "MANAGER CẤP HÀNG",
                            "CENTRAL",
                            "STAFF",
                            request.quantity(),
                            "TRANSFER",
                            transferId,
                            note,
                            serverAt);
                }

                String finalStatus =
                        approve ? "Đã duyệt" : "Từ chối";
                try (PreparedStatement statement =
                             connection.prepareStatement("""
                                     UPDATE inventory_request
                                     SET status=?, managerID=?,
                                         managerNote=?, decidedAt=?
                                     WHERE requestID=?
                                       AND status=
                                         'Chờ Manager duyệt'
                                     """)) {
                    statement.setString(1, finalStatus);
                    statement.setInt(2, managerId);
                    statement.setString(3, note);
                    statement.setTimestamp(
                            4, Timestamp.valueOf(serverAt));
                    statement.setInt(5, requestId);
                    if (statement.executeUpdate() != 1) {
                        throw new SQLException(
                                "Yêu cầu vừa được xử lý ở phiên khác.");
                    }
                }
                insertManagerLog(
                        connection,
                        managerId,
                        approve
                                ? "DUYET_CAP_HANG"
                                : "TU_CHOI_CAP_HANG",
                        "inventory_request",
                        requestId,
                        note,
                        serverAt);
                connection.commit();
                return new ActionResult(
                        true,
                        approve
                                ? "Đã trừ kho tổng và tạo lô chờ "
                                + "Nhân viên xác nhận nhận."
                                : "Đã từ chối yêu cầu cấp hàng.",
                        requestId);
            } catch (Exception exception) {
                connection.rollback();
                throw exception;
            } finally {
                connection.setAutoCommit(true);
            }
        } catch (Exception exception) {
            throw new IllegalStateException(
                    "Không thể xử lý yêu cầu cấp hàng.",
                    exception);
        }
    }

    public List<SupplierItem> loadSuppliers() {
        String sql = """
                SELECT s.*,
                       COUNT(r.receiptID) receiptCount
                FROM book_supplier s
                LEFT JOIN inventory_receipt r
                  ON r.supplierID=s.supplierID
                GROUP BY s.supplierID, s.supplierName,
                         s.phone, s.email, s.address,
                         s.status, s.createdByManagerID,
                         s.createdAt, s.updatedAt
                ORDER BY
                  CASE s.status
                    WHEN 'Đang hợp tác' THEN 0 ELSE 1
                  END,
                  s.supplierName
                """;
        try (Connection connection = DBConnect.getConnection();
             PreparedStatement statement =
                     connection.prepareStatement(sql);
             ResultSet resultSet = statement.executeQuery()) {
            List<SupplierItem> result = new ArrayList<>();
            while (resultSet.next()) {
                result.add(new SupplierItem(
                        resultSet.getInt("supplierID"),
                        resultSet.getString("supplierName"),
                        resultSet.getString("phone"),
                        resultSet.getString("email"),
                        resultSet.getString("address"),
                        resultSet.getString("status"),
                        resultSet.getInt("receiptCount"),
                        toLocalDateTime(
                                resultSet.getTimestamp(
                                        "updatedAt"))));
            }
            return result;
        } catch (SQLException exception) {
            throw new IllegalStateException(
                    "Không tải được nhà cung cấp.",
                    exception);
        }
    }

    public ActionResult saveSupplier(
            int managerId,
            int supplierId,
            String supplierName,
            String phone,
            String email,
            String address) {
        String name = supplierName == null
                ? "" : supplierName.trim();
        if (name.length() < 2) {
            return new ActionResult(
                    false,
                    "Tên nhà cung cấp phải có ít nhất 2 ký tự.",
                    supplierId);
        }
        try (Connection connection = DBConnect.getConnection()) {
            ensureManagerRole(connection, managerId);
            LocalDateTime serverAt = serverNow(connection);
            int savedId = supplierId;
            if (supplierId > 0) {
                try (PreparedStatement statement =
                             connection.prepareStatement("""
                                     UPDATE book_supplier
                                     SET supplierName=?, phone=?,
                                         email=?, address=?
                                     WHERE supplierID=?
                                     """)) {
                    statement.setString(1, name);
                    statement.setString(2, trimToNull(phone));
                    statement.setString(3, trimToNull(email));
                    statement.setString(4, trimToNull(address));
                    statement.setInt(5, supplierId);
                    if (statement.executeUpdate() != 1) {
                        return new ActionResult(
                                false,
                                "Không tìm thấy nhà cung cấp.",
                                supplierId);
                    }
                }
            } else {
                try (PreparedStatement statement =
                             connection.prepareStatement("""
                                     INSERT INTO book_supplier(
                                       supplierName, phone, email,
                                       address, createdByManagerID
                                     ) VALUES(?, ?, ?, ?, ?)
                                     """,
                                     Statement.RETURN_GENERATED_KEYS)) {
                    statement.setString(1, name);
                    statement.setString(2, trimToNull(phone));
                    statement.setString(3, trimToNull(email));
                    statement.setString(4, trimToNull(address));
                    statement.setInt(5, managerId);
                    statement.executeUpdate();
                    try (ResultSet keys =
                                 statement.getGeneratedKeys()) {
                        if (!keys.next()) {
                            throw new SQLException(
                                    "Không tạo được mã nhà cung cấp.");
                        }
                        savedId = keys.getInt(1);
                    }
                }
            }
            insertManagerLog(
                    connection,
                    managerId,
                    supplierId > 0
                            ? "CAP_NHAT_NHA_CUNG_CAP"
                            : "TAO_NHA_CUNG_CAP",
                    "book_supplier",
                    savedId,
                    name,
                    serverAt);
            return new ActionResult(
                    true,
                    supplierId > 0
                            ? "Đã cập nhật nhà cung cấp."
                            : "Đã thêm nhà cung cấp.",
                    savedId);
        } catch (SQLException exception) {
            String message =
                    exception.getMessage() != null
                            && exception.getMessage()
                            .toLowerCase().contains("duplicate")
                    ? "Tên nhà cung cấp đã tồn tại."
                    : "Không thể lưu nhà cung cấp.";
            throw new IllegalStateException(message, exception);
        }
    }

    public ActionResult toggleSupplierStatus(
            int managerId,
            int supplierId,
            String status) {
        String finalStatus =
                "Ngừng hợp tác".equalsIgnoreCase(status)
                ? "Ngừng hợp tác" : "Đang hợp tác";
        try (Connection connection = DBConnect.getConnection()) {
            ensureManagerRole(connection, managerId);
            LocalDateTime serverAt = serverNow(connection);
            try (PreparedStatement statement =
                         connection.prepareStatement("""
                                 UPDATE book_supplier
                                 SET status=?
                                 WHERE supplierID=?
                                 """)) {
                statement.setString(1, finalStatus);
                statement.setInt(2, supplierId);
                if (statement.executeUpdate() != 1) {
                    return new ActionResult(
                            false,
                            "Không tìm thấy nhà cung cấp.",
                            supplierId);
                }
            }
            insertManagerLog(
                    connection, managerId,
                    "CAP_NHAT_TRANG_THAI_NCC",
                    "book_supplier", supplierId,
                    finalStatus, serverAt);
            return new ActionResult(
                    true,
                    "Đã chuyển trạng thái thành "
                            + finalStatus + ".",
                    supplierId);
        } catch (SQLException exception) {
            throw new IllegalStateException(
                    "Không thể cập nhật nhà cung cấp.",
                    exception);
        }
    }

    public List<BookOption> loadBookOptions() {
        String sql = """
                SELECT bookID, bookName, author
                FROM book
                ORDER BY bookName
                """;
        try (Connection connection = DBConnect.getConnection();
             PreparedStatement statement =
                     connection.prepareStatement(sql);
             ResultSet resultSet = statement.executeQuery()) {
            List<BookOption> result = new ArrayList<>();
            while (resultSet.next()) {
                result.add(new BookOption(
                        resultSet.getInt("bookID"),
                        resultSet.getString("bookName"),
                        resultSet.getString("author")));
            }
            return result;
        } catch (SQLException exception) {
            throw new IllegalStateException(
                    "Không tải được danh sách sách.",
                    exception);
        }
    }

    public ActionResult receiveStock(
            int managerId,
            int supplierId,
            int bookId,
            int quantity,
            BigDecimal unitCost,
            String receiptCode,
            String note) {
        BigDecimal safeUnitCost =
                unitCost == null ? BigDecimal.ZERO : unitCost;
        if (supplierId <= 0 || bookId <= 0) {
            return new ActionResult(
                    false,
                    "Phải chọn nhà cung cấp và sách.",
                    0);
        }
        if (quantity <= 0 || quantity > 100_000) {
            return new ActionResult(
                    false,
                    "Số lượng nhập phải từ 1 đến 100.000.",
                    0);
        }
        if (safeUnitCost.signum() < 0) {
            return new ActionResult(
                    false,
                    "Đơn giá nhập không được âm.",
                    0);
        }
        try (Connection connection = DBConnect.getConnection()) {
            connection.setAutoCommit(false);
            try {
                ensureManagerRole(connection, managerId);
                ensureActiveSupplier(connection, supplierId);
                ensureBook(connection, bookId);
                LocalDateTime serverAt = serverNow(connection);
                ensureBalanceRow(
                        connection, bookId, "CENTRAL");
                lockInventoryQuantity(
                        connection, bookId, "CENTRAL");
                String code = receiptCode == null
                        || receiptCode.trim().isBlank()
                        ? "PN-"
                        + serverAt.format(
                        DateTimeFormatter.ofPattern(
                                "yyyyMMddHHmmss"))
                        + "-M" + managerId
                        : receiptCode.trim();
                BigDecimal total = safeUnitCost.multiply(
                        BigDecimal.valueOf(quantity));

                int receiptId;
                try (PreparedStatement statement =
                             connection.prepareStatement("""
                                     INSERT INTO inventory_receipt(
                                       receiptCode, supplierID,
                                       managerID, totalQuantity,
                                       totalAmount, status, note,
                                       receivedAt
                                     ) VALUES(
                                       ?, ?, ?, ?, ?, 'Đã nhập', ?, ?
                                     )
                                     """,
                                     Statement.RETURN_GENERATED_KEYS)) {
                    statement.setString(1, code);
                    statement.setInt(2, supplierId);
                    statement.setInt(3, managerId);
                    statement.setInt(4, quantity);
                    statement.setBigDecimal(5, total);
                    statement.setString(
                            6, trimToNull(note));
                    statement.setTimestamp(
                            7, Timestamp.valueOf(serverAt));
                    statement.executeUpdate();
                    try (ResultSet keys =
                                 statement.getGeneratedKeys()) {
                        if (!keys.next()) {
                            throw new SQLException(
                                    "Không tạo được mã phiếu nhập.");
                        }
                        receiptId = keys.getInt(1);
                    }
                }
                try (PreparedStatement statement =
                             connection.prepareStatement("""
                                     INSERT INTO
                                       inventory_receipt_item(
                                         receiptID, bookID,
                                         quantity, unitCost,
                                         lineTotal
                                       ) VALUES(?, ?, ?, ?, ?)
                                     """)) {
                    statement.setInt(1, receiptId);
                    statement.setInt(2, bookId);
                    statement.setInt(3, quantity);
                    statement.setBigDecimal(4, safeUnitCost);
                    statement.setBigDecimal(5, total);
                    statement.executeUpdate();
                }
                try (PreparedStatement statement =
                             connection.prepareStatement("""
                                     UPDATE inventory_balance
                                     SET quantity=quantity+?
                                     WHERE bookID=?
                                       AND locationCode='CENTRAL'
                                     """)) {
                    statement.setInt(1, quantity);
                    statement.setInt(2, bookId);
                    statement.executeUpdate();
                }
                insertInventoryAudit(
                        connection, bookId, managerId,
                        "NHẬP KHO TỔNG",
                        "SUPPLIER", "CENTRAL",
                        quantity, "RECEIPT", receiptId,
                        code + " • "
                                + cleanNote(note),
                        serverAt);
                insertManagerLog(
                        connection, managerId,
                        "NHAP_KHO_TONG",
                        "inventory_receipt",
                        receiptId,
                        code + " • " + quantity
                                + " cuốn",
                        serverAt);
                connection.commit();
                return new ActionResult(
                        true,
                        "Đã nhập " + quantity
                                + " cuốn vào kho tổng.",
                        receiptId);
            } catch (Exception exception) {
                connection.rollback();
                throw exception;
            } finally {
                connection.setAutoCommit(true);
            }
        } catch (Exception exception) {
            String message =
                    exception.getMessage() != null
                            && exception.getMessage()
                            .toLowerCase().contains("duplicate")
                    ? "Mã phiếu nhập đã tồn tại."
                    : "Không thể nhập kho tổng.";
            throw new IllegalStateException(message, exception);
        }
    }

    public List<ReceiptItem> loadRecentReceipts(int limit) {
        int safeLimit = Math.max(1, Math.min(limit, 50));
        String sql = """
                SELECT r.receiptID, r.receiptCode,
                       s.supplierName, b.bookName,
                       i.quantity, i.unitCost,
                       i.lineTotal totalAmount,
                       e.employeeName managerName,
                       r.receivedAt
                FROM inventory_receipt r
                JOIN inventory_receipt_item i
                  ON i.receiptID=r.receiptID
                JOIN book_supplier s
                  ON s.supplierID=r.supplierID
                JOIN book b ON b.bookID=i.bookID
                LEFT JOIN employee e
                  ON e.employeeID=r.managerID
                ORDER BY r.receivedAt DESC
                LIMIT ?
                """;
        try (Connection connection = DBConnect.getConnection();
             PreparedStatement statement =
                     connection.prepareStatement(sql)) {
            statement.setInt(1, safeLimit);
            try (ResultSet resultSet = statement.executeQuery()) {
                List<ReceiptItem> result = new ArrayList<>();
                while (resultSet.next()) {
                    result.add(new ReceiptItem(
                            resultSet.getInt("receiptID"),
                            resultSet.getString("receiptCode"),
                            resultSet.getString("supplierName"),
                            resultSet.getString("bookName"),
                            resultSet.getInt("quantity"),
                            resultSet.getBigDecimal("unitCost"),
                            resultSet.getBigDecimal("totalAmount"),
                            resultSet.getString("managerName"),
                            toLocalDateTime(
                                    resultSet.getTimestamp(
                                            "receivedAt"))));
                }
                return result;
            }
        } catch (SQLException exception) {
            throw new IllegalStateException(
                    "Không tải được phiếu nhập gần đây.",
                    exception);
        }
    }

    public ActionResult updateBookLink(
            int managerId,
            int bookId,
            String linkStatus,
            String note) {
        String status = "OK".equalsIgnoreCase(linkStatus)
                ? "OK" : "BROKEN";
        try (Connection connection = DBConnect.getConnection()) {
            ensureManagerRole(connection, managerId);
            LocalDateTime serverAt = serverNow(connection);
            try (PreparedStatement statement =
                         connection.prepareStatement("""
                                 UPDATE book
                                 SET linkStatus=?,
                                     staffNote=?,
                                     lastLinkCheckAt=?
                                 WHERE bookID=?
                                 """)) {
                statement.setString(1, status);
                statement.setString(
                        2, trimToNull(note));
                statement.setTimestamp(
                        3, Timestamp.valueOf(serverAt));
                statement.setInt(4, bookId);
                if (statement.executeUpdate() != 1) {
                    return new ActionResult(
                            false,
                            "Không tìm thấy sách.",
                            bookId);
                }
            }
            insertManagerLog(
                    connection, managerId,
                    "KIEM_TRA_LINK_SACH",
                    "book", bookId,
                    status + " • " + cleanNote(note),
                    serverAt);
            return new ActionResult(
                    true,
                    "Đã cập nhật trạng thái link.",
                    bookId);
        } catch (SQLException exception) {
            throw new IllegalStateException(
                    "Không thể cập nhật link sách.",
                    exception);
        }
    }

    private void applySupportApprovalDecision(
            Connection connection,
            ApprovalItem approval,
            boolean approve,
            int managerId,
            String managerName,
            String note,
            LocalDateTime serverAt) throws SQLException {
        int requestId = approval.sourceId();
        SupportLock support =
                loadSupportForUpdate(connection, requestId);
        if (support == null || support.closed()) {
            throw new SQLException(
                    "Ticket nguồn không còn tồn tại hoặc đã đóng.");
        }
        if (approve) {
            LocalDateTime dueAt = serverAt.plusHours(
                    slaHours(support.priority()));
            try (PreparedStatement statement =
                         connection.prepareStatement("""
                                 UPDATE supportrequest
                                 SET targetRole='MANAGER',
                                     escalatedToManager=1,
                                     status='Đang xử lý',
                                     assignedEmployeeID=?,
                                     handledByName=?,
                                     managerAcceptedAt=?,
                                     slaDueAt=?,
                                     routedAt=COALESCE(routedAt, ?)
                                 WHERE id=?
                                 """)) {
                statement.setInt(1, managerId);
                statement.setString(2, managerName);
                statement.setTimestamp(
                        3, Timestamp.valueOf(serverAt));
                statement.setTimestamp(
                        4, Timestamp.valueOf(dueAt));
                statement.setTimestamp(
                        5, Timestamp.valueOf(serverAt));
                statement.setInt(6, requestId);
                statement.executeUpdate();
            }
            insertSupportMessage(
                    connection,
                    requestId,
                    valueOrZero(approval.customerId()),
                    managerId,
                    "Manager • " + managerName,
                    "Manager đã duyệt tiếp nhận ticket. "
                            + "Căn cứ: " + note,
                    serverAt);
        } else {
            try (PreparedStatement statement =
                         connection.prepareStatement("""
                                 UPDATE supportrequest
                                 SET targetRole='EMPLOYEE',
                                     escalatedToManager=0,
                                     status='Đang xử lý',
                                     assignedEmployeeID=?,
                                     handledByName=?,
                                     escalationReason=?,
                                     routedAt=?
                                 WHERE id=?
                                 """)) {
                if (approval.employeeId() == null
                        || approval.employeeId() <= 0) {
                    statement.setNull(1, Types.INTEGER);
                    statement.setString(
                            2, "Chờ Nhân viên tiếp nhận");
                } else {
                    statement.setInt(
                            1, approval.employeeId());
                    statement.setString(
                            2,
                            approval.employeeName() == null
                            ? "Nhân viên #"
                            + approval.employeeId()
                            : approval.employeeName());
                }
                statement.setString(
                        3, "Manager từ chối: " + note);
                statement.setTimestamp(
                        4, Timestamp.valueOf(serverAt));
                statement.setInt(5, requestId);
                statement.executeUpdate();
            }
            insertSupportMessage(
                    connection,
                    requestId,
                    valueOrZero(approval.customerId()),
                    managerId,
                    "Manager • " + managerName,
                    "Manager đã xem xét và chuyển ticket "
                            + "về Nhân viên xử lý tiếp. Lý do: "
                            + note,
                    serverAt);
        }
    }

    private ApprovalItem loadApprovalForUpdate(
            Connection connection,
            int approvalId) throws SQLException {
        String sql = """
                SELECT ma.*, c.customerName, e.employeeName
                FROM manager_approval ma
                LEFT JOIN customer c
                  ON c.customerID=ma.customerID
                LEFT JOIN employee e
                  ON e.employeeID=ma.employeeID
                WHERE ma.approvalID=?
                FOR UPDATE
                """;
        try (PreparedStatement statement =
                     connection.prepareStatement(sql)) {
            statement.setInt(1, approvalId);
            try (ResultSet resultSet =
                         statement.executeQuery()) {
                return resultSet.next()
                        ? mapApproval(resultSet) : null;
            }
        }
    }

    private ApprovalItem mapApproval(
            ResultSet resultSet) throws SQLException {
        return new ApprovalItem(
                resultSet.getInt("approvalID"),
                resultSet.getString("requestType"),
                resultSet.getString("sourceTable"),
                nullableInt(resultSet, "sourceID"),
                nullableInt(resultSet, "customerID"),
                resultSet.getString("customerName"),
                nullableInt(resultSet, "employeeID"),
                resultSet.getString("employeeName"),
                resultSet.getString("title"),
                resultSet.getString("details"),
                resultSet.getBigDecimal("amount"),
                resultSet.getString("status"),
                resultSet.getString("managerNote"),
                toLocalDateTime(
                        resultSet.getTimestamp("createdAt")),
                toLocalDateTime(
                        resultSet.getTimestamp("decidedAt")));
    }

    private InventoryRequestLock loadInventoryRequestForUpdate(
            Connection connection,
            int requestId) throws SQLException {
        try (PreparedStatement statement =
                     connection.prepareStatement("""
                             SELECT requestID, bookID,
                                    employeeID,
                                    requestQuantity, status
                             FROM inventory_request
                             WHERE requestID=?
                             FOR UPDATE
                             """)) {
            statement.setInt(1, requestId);
            try (ResultSet resultSet =
                         statement.executeQuery()) {
                if (!resultSet.next()) {
                    return null;
                }
                return new InventoryRequestLock(
                        resultSet.getInt("requestID"),
                        resultSet.getInt("bookID"),
                        resultSet.getInt("employeeID"),
                        resultSet.getInt("requestQuantity"),
                        resultSet.getString("status"));
            }
        }
    }

    private SupportLock loadSupportForUpdate(
            Connection connection,
            int requestId) throws SQLException {
        try (PreparedStatement statement =
                     connection.prepareStatement("""
                             SELECT id, targetRole, status,
                                    priority, slaDueAt
                             FROM supportrequest
                             WHERE id=?
                             FOR UPDATE
                             """)) {
            statement.setInt(1, requestId);
            try (ResultSet resultSet =
                         statement.executeQuery()) {
                if (!resultSet.next()) {
                    return null;
                }
                String status = resultSet.getString("status");
                return new SupportLock(
                        resultSet.getInt("id"),
                        resultSet.getString("targetRole"),
                        status,
                        resultSet.getString("priority"),
                        toLocalDateTime(
                                resultSet.getTimestamp(
                                        "slaDueAt")),
                        "Đã hoàn thành".equalsIgnoreCase(status)
                                || "Đã đóng".equalsIgnoreCase(status)
                                || "Closed".equalsIgnoreCase(status));
            }
        }
    }

    private boolean hasPendingSupportApproval(
            Connection connection,
            int requestId) throws SQLException {
        try (PreparedStatement statement =
                     connection.prepareStatement("""
                             SELECT 1
                             FROM manager_approval
                             WHERE sourceTable='supportrequest'
                               AND sourceID=?
                               AND status='Chờ duyệt'
                             LIMIT 1
                             """)) {
            statement.setInt(1, requestId);
            try (ResultSet resultSet =
                         statement.executeQuery()) {
                return resultSet.next();
            }
        }
    }

    private boolean hasManagerReply(
            Connection connection,
            int requestId) throws SQLException {
        try (PreparedStatement statement =
                     connection.prepareStatement("""
                             SELECT 1
                             FROM supportmessage
                             WHERE requestID=?
                               AND senderType='MANAGER'
                             LIMIT 1
                             """)) {
            statement.setInt(1, requestId);
            try (ResultSet resultSet =
                         statement.executeQuery()) {
                return resultSet.next();
            }
        }
    }

    private void insertSupportMessage(
            Connection connection,
            int requestId,
            int customerId,
            int managerId,
            String senderName,
            String message,
            LocalDateTime serverAt) throws SQLException {
        try (PreparedStatement statement =
                     connection.prepareStatement("""
                             INSERT INTO supportmessage(
                               requestID, customerID, employeeID,
                               senderType, senderName, message,
                               isRead, createdAt
                             ) VALUES(
                               ?, ?, ?, 'MANAGER', ?, ?, 0, ?
                             )
                             """)) {
            statement.setInt(1, requestId);
            if (customerId <= 0) {
                statement.setNull(2, Types.INTEGER);
            } else {
                statement.setInt(2, customerId);
            }
            statement.setInt(3, managerId);
            statement.setString(4, senderName);
            statement.setString(5, message);
            statement.setTimestamp(
                    6, Timestamp.valueOf(serverAt));
            statement.executeUpdate();
        }
    }

    private void ensureManagerRole(
            Connection connection,
            int managerId) throws SQLException {
        if (managerId <= 0) {
            throw new SQLException(
                    "Phiên đăng nhập Manager không hợp lệ.");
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
                        ? "" : role.trim().toLowerCase();
                boolean isAdmin =
                        normalized.contains("admin")
                        || normalized.contains("quản trị")
                        || normalized.contains("quan tri");
                boolean isManager =
                        normalized.contains("manager")
                        || normalized.contains("quản lý")
                        || normalized.contains("quan ly");
                if (isAdmin || !isManager) {
                    throw new SQLException(
                            "Chỉ Manager được thực hiện thao tác này.");
                }
                if (!"Đang làm việc".equalsIgnoreCase(
                        resultSet.getString("status"))) {
                    throw new SQLException(
                            "Tài khoản Manager đã ngừng hoạt động.");
                }
            }
        }
    }

    private void ensureActiveSupplier(
            Connection connection,
            int supplierId) throws SQLException {
        try (PreparedStatement statement =
                     connection.prepareStatement("""
                             SELECT 1
                             FROM book_supplier
                             WHERE supplierID=?
                               AND status='Đang hợp tác'
                             """)) {
            statement.setInt(1, supplierId);
            try (ResultSet resultSet =
                         statement.executeQuery()) {
                if (!resultSet.next()) {
                    throw new SQLException(
                            "Nhà cung cấp không còn hoạt động.");
                }
            }
        }
    }

    private void ensureBook(
            Connection connection,
            int bookId) throws SQLException {
        try (PreparedStatement statement =
                     connection.prepareStatement("""
                             SELECT 1 FROM book WHERE bookID=?
                             """)) {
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

    private void ensureBalanceRow(
            Connection connection,
            int bookId,
            String location) throws SQLException {
        try (PreparedStatement statement =
                     connection.prepareStatement("""
                             INSERT IGNORE INTO inventory_balance(
                               bookID, locationCode, quantity
                             ) VALUES(?, ?, 0)
                             """)) {
            statement.setInt(1, bookId);
            statement.setString(2, location);
            statement.executeUpdate();
        }
    }

    private int lockInventoryQuantity(
            Connection connection,
            int bookId,
            String location) throws SQLException {
        try (PreparedStatement statement =
                     connection.prepareStatement("""
                             SELECT quantity
                             FROM inventory_balance
                             WHERE bookID=?
                               AND locationCode=?
                             FOR UPDATE
                             """)) {
            statement.setInt(1, bookId);
            statement.setString(2, location);
            try (ResultSet resultSet =
                         statement.executeQuery()) {
                return resultSet.next()
                        ? resultSet.getInt("quantity") : 0;
            }
        }
    }

    private void insertInventoryAudit(
            Connection connection,
            int bookId,
            int actorId,
            String action,
            String fromLocation,
            String toLocation,
            int quantity,
            String referenceType,
            Integer referenceId,
            String note,
            LocalDateTime serverAt) throws SQLException {
        try (PreparedStatement statement =
                     connection.prepareStatement("""
                             INSERT INTO inventory_audit(
                               bookID, employeeID, actionType,
                               fromLocation, toLocation, quantity,
                               referenceType, referenceID,
                               note, createdAt
                             ) VALUES(?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                             """)) {
            statement.setInt(1, bookId);
            statement.setInt(2, actorId);
            statement.setString(3, action);
            statement.setString(4, fromLocation);
            statement.setString(5, toLocation);
            statement.setInt(6, quantity);
            statement.setString(7, referenceType);
            if (referenceId == null || referenceId <= 0) {
                statement.setNull(8, Types.INTEGER);
            } else {
                statement.setInt(8, referenceId);
            }
            statement.setString(9, trimToNull(note));
            statement.setTimestamp(
                    10, Timestamp.valueOf(serverAt));
            statement.executeUpdate();
        }
    }

    private void insertManagerLog(
            Connection connection,
            int managerId,
            String actionType,
            String targetTable,
            int targetId,
            String description,
            LocalDateTime serverAt) throws SQLException {
        try (PreparedStatement statement =
                     connection.prepareStatement("""
                             INSERT INTO manager_action_log(
                               managerID, actionType,
                               targetTable, targetID,
                               description, createdAt
                             ) VALUES(?, ?, ?, ?, ?, ?)
                             """)) {
            statement.setInt(1, managerId);
            statement.setString(2, actionType);
            statement.setString(3, targetTable);
            statement.setInt(4, targetId);
            statement.setString(
                    5, trimToNull(description));
            statement.setTimestamp(
                    6, Timestamp.valueOf(serverAt));
            statement.executeUpdate();
        }
    }

    private LocalDateTime serverNow(
            Connection connection) throws SQLException {
        try (PreparedStatement statement =
                     connection.prepareStatement(VIETNAM_NOW_SQL);
             ResultSet resultSet = statement.executeQuery()) {
            if (!resultSet.next()) {
                throw new SQLException(
                        "Không lấy được giờ máy chủ.");
            }
            Timestamp value =
                    resultSet.getTimestamp("vietnamNow");
            if (value == null) {
                throw new SQLException(
                        "Giờ máy chủ không hợp lệ.");
            }
            return value.toLocalDateTime();
        }
    }

    private long slaHours(String priority) {
        if ("Khẩn cấp".equalsIgnoreCase(priority)) {
            return 2;
        }
        if ("Cao".equalsIgnoreCase(priority)) {
            return 6;
        }
        return 24;
    }

    private Integer nullableInt(
            ResultSet resultSet,
            String column) throws SQLException {
        Object value = resultSet.getObject(column);
        return value == null
                ? null : resultSet.getInt(column);
    }

    private int valueOrZero(Integer value) {
        return value == null ? 0 : value;
    }

    private String safeManagerName(String name) {
        return name == null || name.trim().isBlank()
                ? "Manager" : name.trim();
    }

    private String cleanNote(String note) {
        return note == null ? "" : note.trim();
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

    private void tryAlter(
            Statement statement,
            String sql) {
        try {
            statement.execute(sql);
        } catch (SQLException ignored) {
        }
    }

    private record InventoryRequestLock(
            int requestId,
            int bookId,
            int employeeId,
            int quantity,
            String status) {
    }

    private record SupportLock(
            int requestId,
            String targetRole,
            String status,
            String priority,
            LocalDateTime slaDueAt,
            boolean closed) {
    }
}
