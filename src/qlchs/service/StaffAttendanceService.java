package qlchs.service;

import qlchs.dao.DBConnect;

import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.sql.Types;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Nền chấm công dành cho Nhân viên.
 *
 * Mọi thời điểm dùng để ghi nhận và xét đúng/muộn đều lấy từ MySQL theo giờ
 * Việt Nam. Nhân viên không truyền thời gian từ máy cá nhân vào clockIn/clockOut.
 * Manager có thể dùng lại các bảng staff_shift_schedule,
 * attendance_adjustment_request và staff_attendance ở giai đoạn quản lý sau.
 */
public final class StaffAttendanceService {

    private static final String VIETNAM_NOW_SQL =
            "SELECT UTC_TIMESTAMP() + INTERVAL 7 HOUR AS vietnamNow";

    private static final String INTEGRITY_EXPRESSION =
            "SHA2(CONCAT_WS('|', attendanceID, employeeID, "
                    + "COALESCE(shiftID,0), "
                    + "DATE_FORMAT(attendanceDate,'%Y-%m-%d'), "
                    + "COALESCE(DATE_FORMAT(checkInAt,"
                    + "'%Y-%m-%d %H:%i:%s'),''), "
                    + "COALESCE(DATE_FORMAT(checkOutAt,"
                    + "'%Y-%m-%d %H:%i:%s'),''), "
                    + "COALESCE(checkInStatus,''), "
                    + "COALESCE(checkOutStatus,''), "
                    + "COALESCE(workMinutes,0), recordVersion),256)";

    public record Policy(
            boolean requireAssignedShift,
            int allowedEarlyMinutes,
            int defaultGraceMinutes,
            int maxOpenShiftHours) {
    }

    public record ShiftInfo(
            long shiftId,
            String shiftName,
            LocalDate shiftDate,
            LocalDateTime plannedStart,
            LocalDateTime plannedEnd,
            int graceMinutes,
            String status) {
    }

    public record AttendanceEntry(
            long attendanceId,
            Long shiftId,
            LocalDate attendanceDate,
            LocalDateTime checkInAt,
            LocalDateTime checkOutAt,
            String checkInStatus,
            String checkOutStatus,
            int workMinutes,
            boolean integrityValid) {

        public boolean isOpen() {
            return checkInAt != null && checkOutAt == null;
        }
    }

    public record AttendanceSnapshot(
            LocalDateTime serverNow,
            Policy policy,
            ShiftInfo assignedShift,
            AttendanceEntry attendance) {
    }

    public record ScheduleDay(
            LocalDate date,
            ShiftInfo shift,
            AttendanceEntry attendance) {
    }

    public record CorrectionRequest(
            long requestId,
            long attendanceId,
            LocalDateTime requestedCheckIn,
            LocalDateTime requestedCheckOut,
            String reason,
            String status,
            String managerNote,
            LocalDateTime createdAt) {
    }

    public record ActionResult(
            boolean success,
            String message,
            AttendanceEntry attendance) {
    }

    public record StaffDailyStatus(
            int employeeId,
            String employeeName,
            String role,
            String phone,
            String employmentStatus,
            ShiftInfo assignedShift,
            AttendanceEntry attendance,
            int pendingCorrections) {
    }

    public record ManagerAttendanceStats(
            int totalStaff,
            int scheduledToday,
            int workingNow,
            int lateToday,
            int missingToday,
            int pendingCorrections) {
    }

    public record ManagerCorrection(
            long requestId,
            long attendanceId,
            int employeeId,
            String employeeName,
            LocalDateTime originalCheckIn,
            LocalDateTime originalCheckOut,
            LocalDateTime requestedCheckIn,
            LocalDateTime requestedCheckOut,
            String reason,
            String status,
            String managerNote,
            LocalDateTime createdAt) {
    }

    public record ManagerActionResult(
            boolean success,
            String message,
            long targetId) {
    }

    public void ensureSchema() {
        try (Connection connection = DBConnect.getConnection();
             Statement statement = connection.createStatement()) {
            statement.execute("""
                    CREATE TABLE IF NOT EXISTS attendance_policy (
                        policyID INT NOT NULL,
                        requireAssignedShift TINYINT(1) NOT NULL DEFAULT 0,
                        allowedEarlyMinutes INT NOT NULL DEFAULT 30,
                        defaultGraceMinutes INT NOT NULL DEFAULT 10,
                        maxOpenShiftHours INT NOT NULL DEFAULT 16,
                        updatedByManagerID INT NULL,
                        updatedAt DATETIME DEFAULT CURRENT_TIMESTAMP
                            ON UPDATE CURRENT_TIMESTAMP,
                        PRIMARY KEY (policyID)
                    ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
                      COLLATE=utf8mb4_unicode_ci
                    """);

            statement.execute("""
                    CREATE TABLE IF NOT EXISTS staff_shift_schedule (
                        shiftID BIGINT NOT NULL AUTO_INCREMENT,
                        employeeID INT NOT NULL,
                        shiftDate DATE NOT NULL,
                        shiftName VARCHAR(100) NOT NULL DEFAULT 'Ca làm',
                        plannedStart DATETIME NOT NULL,
                        plannedEnd DATETIME NOT NULL,
                        graceMinutes INT NOT NULL DEFAULT 10,
                        status VARCHAR(30) NOT NULL DEFAULT 'Đã phân',
                        assignedByManagerID INT NULL,
                        managerNote VARCHAR(255) NULL,
                        createdAt DATETIME DEFAULT CURRENT_TIMESTAMP,
                        updatedAt DATETIME DEFAULT CURRENT_TIMESTAMP
                            ON UPDATE CURRENT_TIMESTAMP,
                        PRIMARY KEY (shiftID),
                        UNIQUE KEY uk_staff_shift_start
                            (employeeID, plannedStart),
                        KEY idx_staff_shift_employee_date
                            (employeeID, shiftDate),
                        KEY idx_staff_shift_manager
                            (assignedByManagerID)
                    ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
                      COLLATE=utf8mb4_unicode_ci
                    """);

            statement.execute("""
                    CREATE TABLE IF NOT EXISTS staff_attendance (
                        attendanceID BIGINT NOT NULL AUTO_INCREMENT,
                        employeeID INT NOT NULL,
                        shiftID BIGINT NULL,
                        attendanceDate DATE NOT NULL,
                        checkInAt DATETIME NOT NULL,
                        checkOutAt DATETIME NULL,
                        checkInStatus VARCHAR(30)
                            NOT NULL DEFAULT 'Đúng giờ',
                        checkOutStatus VARCHAR(30) NULL,
                        workMinutes INT NOT NULL DEFAULT 0,
                        source VARCHAR(30)
                            NOT NULL DEFAULT 'STAFF_PORTAL',
                        recordVersion INT NOT NULL DEFAULT 1,
                        integrityToken CHAR(64) NULL,
                        createdAt DATETIME DEFAULT CURRENT_TIMESTAMP,
                        updatedAt DATETIME DEFAULT CURRENT_TIMESTAMP
                            ON UPDATE CURRENT_TIMESTAMP,
                        PRIMARY KEY (attendanceID),
                        UNIQUE KEY uk_staff_attendance_shift
                            (employeeID, shiftID),
                        KEY idx_staff_attendance_employee_date
                            (employeeID, attendanceDate),
                        KEY idx_staff_attendance_open
                            (employeeID, checkOutAt)
                    ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
                      COLLATE=utf8mb4_unicode_ci
                    """);

            statement.execute("""
                    CREATE TABLE IF NOT EXISTS
                        attendance_adjustment_request (
                        requestID BIGINT NOT NULL AUTO_INCREMENT,
                        attendanceID BIGINT NOT NULL,
                        employeeID INT NOT NULL,
                        requestedCheckIn DATETIME NULL,
                        requestedCheckOut DATETIME NULL,
                        reason VARCHAR(500) NOT NULL,
                        status VARCHAR(30)
                            NOT NULL DEFAULT 'Chờ Manager duyệt',
                        managerID INT NULL,
                        managerNote VARCHAR(500) NULL,
                        createdAt DATETIME DEFAULT CURRENT_TIMESTAMP,
                        decidedAt DATETIME NULL,
                        PRIMARY KEY (requestID),
                        KEY idx_attendance_adjustment_employee
                            (employeeID, status),
                        KEY idx_attendance_adjustment_manager
                            (managerID, status)
                    ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
                      COLLATE=utf8mb4_unicode_ci
                    """);

            statement.execute("""
                    CREATE TABLE IF NOT EXISTS attendance_audit_log (
                        auditID BIGINT NOT NULL AUTO_INCREMENT,
                        employeeID INT NOT NULL,
                        attendanceID BIGINT NULL,
                        actorRole VARCHAR(30) NOT NULL,
                        actionType VARCHAR(60) NOT NULL,
                        details VARCHAR(500) NULL,
                        serverAt DATETIME NOT NULL,
                        PRIMARY KEY (auditID),
                        KEY idx_attendance_audit_employee
                            (employeeID, serverAt),
                        KEY idx_attendance_audit_record
                            (attendanceID)
                    ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
                      COLLATE=utf8mb4_unicode_ci
                    """);

            statement.executeUpdate("""
                    INSERT IGNORE INTO attendance_policy(
                        policyID, requireAssignedShift,
                        allowedEarlyMinutes, defaultGraceMinutes,
                        maxOpenShiftHours
                    ) VALUES(1, 0, 30, 10, 16)
                    """);
        } catch (SQLException exception) {
            throw new IllegalStateException(
                    "Không thể khởi tạo hệ thống chấm công.",
                    exception);
        }
    }

    public LocalDateTime loadVietnamServerNow() {
        try (Connection connection = DBConnect.getConnection()) {
            return serverNow(connection);
        } catch (SQLException exception) {
            throw new IllegalStateException(
                    "Không lấy được giờ máy chủ.", exception);
        }
    }

    public AttendanceSnapshot loadSnapshot(int employeeId) {
        validateEmployeeId(employeeId);
        try (Connection connection = DBConnect.getConnection()) {
            LocalDateTime now = serverNow(connection);
            Policy policy = loadPolicy(connection);
            List<ShiftInfo> todayShifts = loadShifts(
                    connection, employeeId, now.toLocalDate(),
                    now.toLocalDate());
            ShiftInfo shift = chooseDisplayShift(
                    todayShifts, now, policy.allowedEarlyMinutes());
            AttendanceEntry attendance = loadOpenAttendance(
                    connection, employeeId, false);
            if (attendance == null) {
                attendance = loadTodayAttendance(
                        connection, employeeId,
                        now.toLocalDate(), shift);
            }
            return new AttendanceSnapshot(
                    now, policy, shift, attendance);
        } catch (SQLException exception) {
            throw new IllegalStateException(
                    "Không tải được trạng thái chấm công.",
                    exception);
        }
    }

    public List<ScheduleDay> loadWeek(int employeeId) {
        validateEmployeeId(employeeId);
        try (Connection connection = DBConnect.getConnection()) {
            LocalDateTime now = serverNow(connection);
            LocalDate from = now.toLocalDate();
            LocalDate to = from.plusDays(6);
            List<ShiftInfo> shifts =
                    loadShifts(connection, employeeId, from, to);
            List<AttendanceEntry> attendance =
                    loadAttendance(connection, employeeId, from, to);

            Map<LocalDate, ShiftInfo> shiftByDate = new HashMap<>();
            for (ShiftInfo shift : shifts) {
                shiftByDate.putIfAbsent(shift.shiftDate(), shift);
            }
            Map<LocalDate, AttendanceEntry> attendanceByDate =
                    new HashMap<>();
            for (AttendanceEntry entry : attendance) {
                attendanceByDate.putIfAbsent(
                        entry.attendanceDate(), entry);
            }

            List<ScheduleDay> days = new ArrayList<>();
            for (int index = 0; index < 7; index++) {
                LocalDate date = from.plusDays(index);
                days.add(new ScheduleDay(
                        date,
                        shiftByDate.get(date),
                        attendanceByDate.get(date)));
            }
            return days;
        } catch (SQLException exception) {
            throw new IllegalStateException(
                    "Không tải được lịch làm việc.", exception);
        }
    }

    public List<AttendanceEntry> loadHistory(
            int employeeId,
            int limit) {
        validateEmployeeId(employeeId);
        int safeLimit = Math.max(1, Math.min(limit, 120));
        String sql = attendanceSelect()
                + " WHERE sa.employeeID=? "
                + "ORDER BY sa.attendanceDate DESC, "
                + "sa.checkInAt DESC LIMIT ?";
        try (Connection connection = DBConnect.getConnection();
             PreparedStatement statement =
                     connection.prepareStatement(sql)) {
            statement.setInt(1, employeeId);
            statement.setInt(2, safeLimit);
            try (ResultSet resultSet = statement.executeQuery()) {
                List<AttendanceEntry> result = new ArrayList<>();
                while (resultSet.next()) {
                    result.add(mapAttendance(resultSet));
                }
                return result;
            }
        } catch (SQLException exception) {
            throw new IllegalStateException(
                    "Không tải được lịch sử chấm công.",
                    exception);
        }
    }

    public List<CorrectionRequest> loadCorrectionRequests(
            int employeeId) {
        validateEmployeeId(employeeId);
        String sql = """
                SELECT requestID, attendanceID, requestedCheckIn,
                       requestedCheckOut, reason, status,
                       managerNote, createdAt
                FROM attendance_adjustment_request
                WHERE employeeID=?
                ORDER BY createdAt DESC
                LIMIT 30
                """;
        try (Connection connection = DBConnect.getConnection();
             PreparedStatement statement =
                     connection.prepareStatement(sql)) {
            statement.setInt(1, employeeId);
            try (ResultSet resultSet = statement.executeQuery()) {
                List<CorrectionRequest> result = new ArrayList<>();
                while (resultSet.next()) {
                    result.add(new CorrectionRequest(
                            resultSet.getLong("requestID"),
                            resultSet.getLong("attendanceID"),
                            toLocalDateTime(resultSet.getTimestamp(
                                    "requestedCheckIn")),
                            toLocalDateTime(resultSet.getTimestamp(
                                    "requestedCheckOut")),
                            resultSet.getString("reason"),
                            resultSet.getString("status"),
                            resultSet.getString("managerNote"),
                            toLocalDateTime(resultSet.getTimestamp(
                                    "createdAt"))));
                }
                return result;
            }
        } catch (SQLException exception) {
            throw new IllegalStateException(
                    "Không tải được yêu cầu chỉnh công.",
                    exception);
        }
    }

    public Policy loadManagerPolicy() {
        try (Connection connection = DBConnect.getConnection()) {
            return loadPolicy(connection);
        } catch (SQLException exception) {
            throw new IllegalStateException(
                    "Không tải được chính sách chấm công.",
                    exception);
        }
    }

    public List<StaffDailyStatus> loadStaffDailyStatuses(
            String keyword) {
        String cleanKeyword = keyword == null
                ? "" : keyword.trim().toLowerCase();
        try (Connection connection = DBConnect.getConnection()) {
            LocalDateTime now = serverNow(connection);
            Policy policy = loadPolicy(connection);
            Map<Integer, Integer> pendingByEmployee =
                    loadPendingCorrectionCountByEmployee(connection);

            String sql = """
                    SELECT employeeID, employeeName, role,
                           phone, status
                    FROM employee
                    WHERE LOWER(COALESCE(role,'')) NOT LIKE '%admin%'
                      AND LOWER(COALESCE(role,'')) NOT LIKE '%manager%'
                      AND LOWER(COALESCE(role,'')) NOT LIKE '%quản lý%'
                      AND LOWER(COALESCE(role,'')) NOT LIKE '%quan ly%'
                      AND LOWER(COALESCE(role,'')) NOT LIKE '%quản trị%'
                      AND LOWER(COALESCE(role,'')) NOT LIKE '%quan tri%'
                      AND (
                          ?=''
                          OR LOWER(COALESCE(employeeName,'')) LIKE ?
                          OR LOWER(COALESCE(phone,'')) LIKE ?
                          OR LOWER(COALESCE(role,'')) LIKE ?
                      )
                    ORDER BY
                      CASE COALESCE(status,'Đang làm việc')
                        WHEN 'Đang làm việc' THEN 0 ELSE 1 END,
                      employeeName
                    """;
            try (PreparedStatement statement =
                         connection.prepareStatement(sql)) {
                String like = "%" + cleanKeyword + "%";
                statement.setString(1, cleanKeyword);
                statement.setString(2, like);
                statement.setString(3, like);
                statement.setString(4, like);
                try (ResultSet resultSet =
                             statement.executeQuery()) {
                    List<StaffDailyStatus> result =
                            new ArrayList<>();
                    while (resultSet.next()) {
                        int employeeId =
                                resultSet.getInt("employeeID");
                        List<ShiftInfo> shifts = loadShifts(
                                connection, employeeId,
                                now.toLocalDate(),
                                now.toLocalDate());
                        ShiftInfo shift = chooseDisplayShift(
                                shifts, now,
                                policy.allowedEarlyMinutes());
                        AttendanceEntry attendance =
                                loadOpenAttendance(
                                connection, employeeId, false);
                        if (attendance == null) {
                            attendance = loadTodayAttendance(
                                    connection, employeeId,
                                    now.toLocalDate(), shift);
                        }
                        result.add(new StaffDailyStatus(
                                employeeId,
                                resultSet.getString("employeeName"),
                                resultSet.getString("role"),
                                resultSet.getString("phone"),
                                resultSet.getString("status"),
                                shift,
                                attendance,
                                pendingByEmployee.getOrDefault(
                                        employeeId, 0)));
                    }
                    return result;
                }
            }
        } catch (SQLException exception) {
            throw new IllegalStateException(
                    "Không tải được trạng thái Nhân viên.",
                    exception);
        }
    }

    public ManagerAttendanceStats loadManagerStats() {
        List<StaffDailyStatus> staff =
                loadStaffDailyStatuses("");
        LocalDateTime now = loadVietnamServerNow();
        int scheduled = 0;
        int working = 0;
        int late = 0;
        int missing = 0;
        int pending = 0;

        for (StaffDailyStatus item : staff) {
            if (item.assignedShift() != null) {
                scheduled++;
            }
            if (item.attendance() != null
                    && item.attendance().isOpen()) {
                working++;
            }
            if (item.attendance() != null
                    && "Đi muộn".equalsIgnoreCase(
                    item.attendance().checkInStatus())) {
                late++;
            }
            if (item.assignedShift() != null
                    && item.attendance() == null
                    && now.isAfter(
                    item.assignedShift().plannedStart()
                            .plusMinutes(
                                    item.assignedShift()
                                            .graceMinutes()))) {
                missing++;
            }
            pending += item.pendingCorrections();
        }
        return new ManagerAttendanceStats(
                staff.size(), scheduled, working,
                late, missing, pending);
    }

    public List<ScheduleDay> loadEmployeeWeekForManager(
            int employeeId,
            LocalDate weekStart) {
        validateEmployeeId(employeeId);
        LocalDate start = weekStart == null
                ? LocalDate.now() : weekStart;
        LocalDate end = start.plusDays(6);
        try (Connection connection = DBConnect.getConnection()) {
            List<ShiftInfo> shifts = loadShifts(
                    connection, employeeId, start, end);
            List<AttendanceEntry> attendance = loadAttendance(
                    connection, employeeId, start, end);
            Map<LocalDate, ShiftInfo> shiftByDate =
                    new HashMap<>();
            for (ShiftInfo shift : shifts) {
                shiftByDate.putIfAbsent(
                        shift.shiftDate(), shift);
            }
            Map<LocalDate, AttendanceEntry> attendanceByDate =
                    new HashMap<>();
            for (AttendanceEntry entry : attendance) {
                attendanceByDate.putIfAbsent(
                        entry.attendanceDate(), entry);
            }

            List<ScheduleDay> days = new ArrayList<>();
            for (int index = 0; index < 7; index++) {
                LocalDate date = start.plusDays(index);
                days.add(new ScheduleDay(
                        date,
                        shiftByDate.get(date),
                        attendanceByDate.get(date)));
            }
            return days;
        } catch (SQLException exception) {
            throw new IllegalStateException(
                    "Không tải được lịch Nhân viên.",
                    exception);
        }
    }

    public ManagerActionResult saveShift(
            int managerId,
            long shiftId,
            int employeeId,
            String shiftName,
            LocalDateTime plannedStart,
            LocalDateTime plannedEnd,
            int graceMinutes,
            String managerNote) {
        validateManagerId(managerId);
        validateEmployeeId(employeeId);
        String cleanName = shiftName == null
                || shiftName.trim().isBlank()
                ? "Ca làm" : shiftName.trim();
        String cleanNote = managerNote == null
                ? "" : managerNote.trim();
        int safeGrace = Math.max(0, Math.min(
                graceMinutes, 120));

        if (plannedStart == null || plannedEnd == null) {
            return new ManagerActionResult(
                    false,
                    "Phải nhập đủ ngày, giờ bắt đầu và giờ kết thúc.",
                    shiftId);
        }
        if (!plannedEnd.isAfter(plannedStart)) {
            return new ManagerActionResult(
                    false,
                    "Giờ kết thúc phải sau giờ bắt đầu.",
                    shiftId);
        }
        if (Duration.between(
                plannedStart, plannedEnd).toHours() > 24) {
            return new ManagerActionResult(
                    false,
                    "Một ca làm không được dài quá 24 giờ.",
                    shiftId);
        }

        try (Connection connection = DBConnect.getConnection()) {
            connection.setAutoCommit(false);
            try {
                ensureManagerRole(connection, managerId);
                lockEmployee(connection, employeeId);
                ensureStaffRole(connection, employeeId);
                LocalDateTime serverAt = serverNow(connection);
                if (hasOverlappingShift(
                        connection, employeeId, shiftId,
                        plannedStart, plannedEnd)) {
                    connection.rollback();
                    return new ManagerActionResult(
                            false,
                            "Nhân viên đã có ca trùng khoảng thời gian này.",
                            shiftId);
                }

                long savedId = shiftId;
                if (shiftId > 0) {
                    try (PreparedStatement statement =
                                 connection.prepareStatement("""
                                         UPDATE staff_shift_schedule
                                         SET shiftDate=?,
                                             shiftName=?,
                                             plannedStart=?,
                                             plannedEnd=?,
                                             graceMinutes=?,
                                             status='Đã phân',
                                             assignedByManagerID=?,
                                             managerNote=?
                                         WHERE shiftID=?
                                           AND employeeID=?
                                           AND NOT EXISTS(
                                             SELECT 1
                                             FROM staff_attendance sa
                                             WHERE sa.shiftID=
                                               staff_shift_schedule.shiftID
                                           )
                                         """)) {
                        statement.setDate(
                                1,
                                Date.valueOf(
                                        plannedStart.toLocalDate()));
                        statement.setString(2, cleanName);
                        statement.setTimestamp(
                                3, Timestamp.valueOf(plannedStart));
                        statement.setTimestamp(
                                4, Timestamp.valueOf(plannedEnd));
                        statement.setInt(5, safeGrace);
                        statement.setInt(6, managerId);
                        statement.setString(7, cleanNote);
                        statement.setLong(8, shiftId);
                        statement.setInt(9, employeeId);
                        if (statement.executeUpdate() != 1) {
                            connection.rollback();
                            return new ManagerActionResult(
                                    false,
                                    "Không thể sửa ca đã có chấm công "
                                            + "hoặc không thuộc Nhân viên này.",
                                    shiftId);
                        }
                    }
                } else {
                    try (PreparedStatement statement =
                                 connection.prepareStatement("""
                                         INSERT INTO
                                           staff_shift_schedule(
                                             employeeID, shiftDate,
                                             shiftName, plannedStart,
                                             plannedEnd, graceMinutes,
                                             status,
                                             assignedByManagerID,
                                             managerNote
                                           ) VALUES(
                                             ?, ?, ?, ?, ?, ?,
                                             'Đã phân', ?, ?
                                           )
                                         ON DUPLICATE KEY UPDATE
                                           shiftID=LAST_INSERT_ID(
                                             shiftID),
                                           shiftDate=VALUES(shiftDate),
                                           shiftName=VALUES(shiftName),
                                           plannedEnd=VALUES(plannedEnd),
                                           graceMinutes=
                                             VALUES(graceMinutes),
                                           status='Đã phân',
                                           assignedByManagerID=
                                             VALUES(
                                               assignedByManagerID),
                                           managerNote=
                                             VALUES(managerNote)
                                         """,
                                         Statement.RETURN_GENERATED_KEYS)) {
                        statement.setInt(1, employeeId);
                        statement.setDate(
                                2,
                                Date.valueOf(
                                        plannedStart.toLocalDate()));
                        statement.setString(3, cleanName);
                        statement.setTimestamp(
                                4, Timestamp.valueOf(plannedStart));
                        statement.setTimestamp(
                                5, Timestamp.valueOf(plannedEnd));
                        statement.setInt(6, safeGrace);
                        statement.setInt(7, managerId);
                        statement.setString(8, cleanNote);
                        statement.executeUpdate();
                        try (ResultSet keys =
                                     statement.getGeneratedKeys()) {
                            if (!keys.next()) {
                                throw new SQLException(
                                        "Không lấy được mã ca.");
                            }
                            savedId = keys.getLong(1);
                        }
                    }
                }

                insertAudit(
                        connection, employeeId, null,
                        "MANAGER",
                        shiftId > 0
                                ? "UPDATE_SHIFT"
                                : "ASSIGN_SHIFT",
                        "Manager #" + managerId
                                + " • " + cleanName
                                + " • " + plannedStart
                                + " → " + plannedEnd,
                        serverAt);
                connection.commit();
                return new ManagerActionResult(
                        true,
                        shiftId > 0
                                ? "Đã cập nhật ca làm."
                                : "Đã phân ca mới.",
                        savedId);
            } catch (Exception exception) {
                connection.rollback();
                throw exception;
            } finally {
                connection.setAutoCommit(true);
            }
        } catch (Exception exception) {
            throw new IllegalStateException(
                    "Không thể lưu ca làm.", exception);
        }
    }

    public ManagerActionResult cancelShift(
            int managerId,
            int employeeId,
            long shiftId,
            String managerNote) {
        validateManagerId(managerId);
        validateEmployeeId(employeeId);
        if (shiftId <= 0) {
            return new ManagerActionResult(
                    false, "Ca làm không hợp lệ.", shiftId);
        }
        String note = managerNote == null
                || managerNote.trim().isBlank()
                ? "Manager hủy ca" : managerNote.trim();
        try (Connection connection = DBConnect.getConnection()) {
            connection.setAutoCommit(false);
            try {
                ensureManagerRole(connection, managerId);
                lockEmployee(connection, employeeId);
                LocalDateTime serverAt = serverNow(connection);
                try (PreparedStatement statement =
                             connection.prepareStatement("""
                                     UPDATE staff_shift_schedule
                                     SET status='Đã hủy',
                                         managerNote=?,
                                         assignedByManagerID=?
                                     WHERE shiftID=?
                                       AND employeeID=?
                                       AND NOT EXISTS(
                                         SELECT 1
                                         FROM staff_attendance sa
                                         WHERE sa.shiftID=
                                           staff_shift_schedule.shiftID
                                       )
                                     """)) {
                    statement.setString(1, note);
                    statement.setInt(2, managerId);
                    statement.setLong(3, shiftId);
                    statement.setInt(4, employeeId);
                    if (statement.executeUpdate() != 1) {
                        connection.rollback();
                        return new ManagerActionResult(
                                false,
                                "Không thể hủy ca đã có chấm công.",
                                shiftId);
                    }
                }
                insertAudit(
                        connection, employeeId, null,
                        "MANAGER", "CANCEL_SHIFT",
                        "Manager #" + managerId
                                + " hủy ca #" + shiftId
                                + " • " + note,
                        serverAt);
                connection.commit();
                return new ManagerActionResult(
                        true, "Đã hủy ca làm.", shiftId);
            } catch (Exception exception) {
                connection.rollback();
                throw exception;
            } finally {
                connection.setAutoCommit(true);
            }
        } catch (Exception exception) {
            throw new IllegalStateException(
                    "Không thể hủy ca.", exception);
        }
    }

    public ManagerActionResult updatePolicy(
            int managerId,
            boolean requireAssignedShift,
            int allowedEarlyMinutes,
            int defaultGraceMinutes) {
        validateManagerId(managerId);
        int safeEarly = Math.max(
                0, Math.min(allowedEarlyMinutes, 180));
        int safeGrace = Math.max(
                0, Math.min(defaultGraceMinutes, 120));
        try (Connection connection = DBConnect.getConnection();
             PreparedStatement statement =
                     connection.prepareStatement("""
                             UPDATE attendance_policy
                             SET requireAssignedShift=?,
                                 allowedEarlyMinutes=?,
                                 defaultGraceMinutes=?,
                                 updatedByManagerID=?
                             WHERE policyID=1
                             """)) {
            ensureManagerRole(connection, managerId);
            statement.setBoolean(1, requireAssignedShift);
            statement.setInt(2, safeEarly);
            statement.setInt(3, safeGrace);
            statement.setInt(4, managerId);
            statement.executeUpdate();
            return new ManagerActionResult(
                    true,
                    requireAssignedShift
                            ? "Đã bật bắt buộc chấm công theo ca."
                            : "Đã cho phép ca linh hoạt.",
                    1);
        } catch (SQLException exception) {
            throw new IllegalStateException(
                    "Không cập nhật được chính sách.",
                    exception);
        }
    }

    public List<ManagerCorrection> loadManagerCorrections(
            String statusFilter,
            int limit) {
        String status = statusFilter == null
                ? "" : statusFilter.trim();
        int safeLimit = Math.max(1, Math.min(limit, 100));
        String sql = """
                SELECT ar.requestID, ar.attendanceID,
                       ar.employeeID, e.employeeName,
                       sa.checkInAt originalCheckIn,
                       sa.checkOutAt originalCheckOut,
                       ar.requestedCheckIn,
                       ar.requestedCheckOut,
                       ar.reason, ar.status,
                       ar.managerNote, ar.createdAt
                FROM attendance_adjustment_request ar
                JOIN employee e
                  ON e.employeeID=ar.employeeID
                JOIN staff_attendance sa
                  ON sa.attendanceID=ar.attendanceID
                 AND sa.employeeID=ar.employeeID
                WHERE (?='' OR ar.status=?)
                ORDER BY
                  CASE ar.status
                    WHEN 'Chờ Manager duyệt' THEN 0
                    ELSE 1
                  END,
                  ar.createdAt DESC
                LIMIT ?
                """;
        try (Connection connection = DBConnect.getConnection();
             PreparedStatement statement =
                     connection.prepareStatement(sql)) {
            statement.setString(1, status);
            statement.setString(2, status);
            statement.setInt(3, safeLimit);
            try (ResultSet resultSet =
                         statement.executeQuery()) {
                List<ManagerCorrection> result =
                        new ArrayList<>();
                while (resultSet.next()) {
                    result.add(new ManagerCorrection(
                            resultSet.getLong("requestID"),
                            resultSet.getLong("attendanceID"),
                            resultSet.getInt("employeeID"),
                            resultSet.getString("employeeName"),
                            toLocalDateTime(resultSet.getTimestamp(
                                    "originalCheckIn")),
                            toLocalDateTime(resultSet.getTimestamp(
                                    "originalCheckOut")),
                            toLocalDateTime(resultSet.getTimestamp(
                                    "requestedCheckIn")),
                            toLocalDateTime(resultSet.getTimestamp(
                                    "requestedCheckOut")),
                            resultSet.getString("reason"),
                            resultSet.getString("status"),
                            resultSet.getString("managerNote"),
                            toLocalDateTime(resultSet.getTimestamp(
                                    "createdAt"))));
                }
                return result;
            }
        } catch (SQLException exception) {
            throw new IllegalStateException(
                    "Không tải được yêu cầu chỉnh công.",
                    exception);
        }
    }

    public ManagerActionResult decideCorrection(
            int managerId,
            long requestId,
            boolean approve,
            String managerNote) {
        validateManagerId(managerId);
        String note = managerNote == null
                ? "" : managerNote.trim();
        if (requestId <= 0) {
            return new ManagerActionResult(
                    false, "Yêu cầu không hợp lệ.", requestId);
        }
        if (note.length() < 5) {
            return new ManagerActionResult(
                    false,
                    "Manager phải nhập ghi chú tối thiểu 5 ký tự.",
                    requestId);
        }

        try (Connection connection = DBConnect.getConnection()) {
            connection.setAutoCommit(false);
            try {
                ensureManagerRole(connection, managerId);
                LocalDateTime serverAt = serverNow(connection);
                ManagerCorrection request =
                        loadCorrectionForUpdate(
                                connection, requestId);
                if (request == null) {
                    connection.rollback();
                    return new ManagerActionResult(
                            false,
                            "Không tìm thấy yêu cầu chỉnh công.",
                            requestId);
                }
                if (!"Chờ Manager duyệt".equalsIgnoreCase(
                        request.status())) {
                    connection.rollback();
                    return new ManagerActionResult(
                            false,
                            "Yêu cầu này đã được xử lý trước đó.",
                            requestId);
                }

                if (approve) {
                    LocalDateTime newCheckIn =
                            request.requestedCheckIn() == null
                            ? request.originalCheckIn()
                            : request.requestedCheckIn();
                    LocalDateTime newCheckOut =
                            request.requestedCheckOut() == null
                            ? request.originalCheckOut()
                            : request.requestedCheckOut();
                    if (newCheckIn == null) {
                        connection.rollback();
                        return new ManagerActionResult(
                                false,
                                "Giờ vào sau điều chỉnh không hợp lệ.",
                                requestId);
                    }
                    if (newCheckOut != null
                            && newCheckOut.isBefore(newCheckIn)) {
                        connection.rollback();
                        return new ManagerActionResult(
                                false,
                                "Giờ ra không thể trước giờ vào.",
                                requestId);
                    }
                    int workMinutes = newCheckOut == null
                            ? 0
                            : Math.max(
                                    0,
                                    (int) Duration.between(
                                            newCheckIn,
                                            newCheckOut).toMinutes());
                    try (PreparedStatement statement =
                                 connection.prepareStatement("""
                                         UPDATE staff_attendance
                                         SET attendanceDate=?,
                                             checkInAt=?,
                                             checkOutAt=?,
                                             checkInStatus=
                                               'Manager điều chỉnh',
                                             checkOutStatus=?,
                                             workMinutes=?,
                                             recordVersion=
                                               recordVersion+1
                                         WHERE attendanceID=?
                                           AND employeeID=?
                                         """)) {
                        statement.setDate(
                                1,
                                Date.valueOf(
                                        newCheckIn.toLocalDate()));
                        statement.setTimestamp(
                                2, Timestamp.valueOf(newCheckIn));
                        setNullableTimestamp(
                                statement, 3, newCheckOut);
                        statement.setString(
                                4,
                                newCheckOut == null
                                        ? null
                                        : "Manager điều chỉnh");
                        statement.setInt(5, workMinutes);
                        statement.setLong(
                                6, request.attendanceId());
                        statement.setInt(
                                7, request.employeeId());
                        if (statement.executeUpdate() != 1) {
                            throw new SQLException(
                                    "Không cập nhật được bản ghi công.");
                        }
                    }
                    refreshIntegrityToken(
                            connection,
                            request.attendanceId());
                }

                String finalStatus = approve
                        ? "Đã duyệt" : "Từ chối";
                try (PreparedStatement statement =
                             connection.prepareStatement("""
                                     UPDATE
                                       attendance_adjustment_request
                                     SET status=?, managerID=?,
                                         managerNote=?,
                                         decidedAt=?
                                     WHERE requestID=?
                                       AND status=
                                         'Chờ Manager duyệt'
                                     """)) {
                    statement.setString(1, finalStatus);
                    statement.setInt(2, managerId);
                    statement.setString(3, note);
                    statement.setTimestamp(
                            4, Timestamp.valueOf(serverAt));
                    statement.setLong(5, requestId);
                    if (statement.executeUpdate() != 1) {
                        throw new SQLException(
                                "Yêu cầu đã được xử lý ở phiên khác.");
                    }
                }
                insertAudit(
                        connection,
                        request.employeeId(),
                        request.attendanceId(),
                        "MANAGER",
                        approve
                                ? "APPROVE_CORRECTION"
                                : "REJECT_CORRECTION",
                        "Manager #" + managerId
                                + " xử lý yêu cầu #"
                                + requestId + " • " + note,
                        serverAt);
                connection.commit();
                return new ManagerActionResult(
                        true,
                        approve
                                ? "Đã duyệt và cập nhật bản ghi công."
                                : "Đã từ chối yêu cầu chỉnh công.",
                        requestId);
            } catch (Exception exception) {
                connection.rollback();
                throw exception;
            } finally {
                connection.setAutoCommit(true);
            }
        } catch (Exception exception) {
            throw new IllegalStateException(
                    "Không thể xử lý yêu cầu chỉnh công.",
                    exception);
        }
    }

    public ActionResult clockIn(
            int employeeId,
            String employeeName) {
        validateEmployeeId(employeeId);
        try (Connection connection = DBConnect.getConnection()) {
            connection.setAutoCommit(false);
            try {
                lockEmployee(connection, employeeId);
                LocalDateTime now = serverNow(connection);
                Policy policy = loadPolicy(connection);

                AttendanceEntry open = loadOpenAttendance(
                        connection, employeeId, true);
                if (open != null) {
                    connection.rollback();
                    return new ActionResult(
                            false,
                            "Anh đã bắt đầu một ca lúc "
                                    + formatTime(open.checkInAt())
                                    + ". Hãy kết thúc ca đó trước.",
                            open);
                }

                List<ShiftInfo> todayShifts = loadShifts(
                        connection, employeeId,
                        now.toLocalDate(), now.toLocalDate());
                ShiftInfo shift = chooseEligibleShift(
                        todayShifts, now,
                        policy.allowedEarlyMinutes());
                if (shift == null
                        && policy.requireAssignedShift()) {
                    connection.rollback();
                    return new ActionResult(
                            false,
                            "Hôm nay Manager chưa phân ca phù hợp "
                                    + "hoặc chưa tới giờ được chấm công.",
                            null);
                }

                if (alreadyClockedForTarget(
                        connection, employeeId,
                        now.toLocalDate(), shift)) {
                    connection.rollback();
                    return new ActionResult(
                            false,
                            shift == null
                                    ? "Hôm nay anh đã chấm công rồi."
                                    : "Ca này đã được chấm công trước đó.",
                            null);
                }

                int grace = shift == null
                        ? policy.defaultGraceMinutes()
                        : shift.graceMinutes();
                String checkInStatus = calculateCheckInStatus(
                        now, shift, grace);
                long attendanceId = insertAttendance(
                        connection, employeeId, shift,
                        now, checkInStatus);
                refreshIntegrityToken(connection, attendanceId);
                insertAudit(
                        connection, employeeId, attendanceId,
                        "EMPLOYEE", "CLOCK_IN",
                        "Bắt đầu "
                                + (shift == null
                                ? "ca linh hoạt"
                                : shift.shiftName())
                                + " bằng giờ máy chủ; trạng thái "
                                + checkInStatus,
                        now);
                connection.commit();
                return new ActionResult(
                        true,
                        "Đã bắt đầu ca bằng giờ máy chủ lúc "
                                + formatTime(now) + ".",
                        loadAttendanceById(
                                connection, employeeId,
                                attendanceId));
            } catch (Exception exception) {
                connection.rollback();
                throw exception;
            } finally {
                connection.setAutoCommit(true);
            }
        } catch (Exception exception) {
            throw new IllegalStateException(
                    "Không thể bắt đầu ca.", exception);
        }
    }

    public ActionResult clockOut(
            int employeeId,
            String employeeName) {
        validateEmployeeId(employeeId);
        try (Connection connection = DBConnect.getConnection()) {
            connection.setAutoCommit(false);
            try {
                lockEmployee(connection, employeeId);
                LocalDateTime now = serverNow(connection);
                AttendanceEntry open = loadOpenAttendance(
                        connection, employeeId, true);
                if (open == null) {
                    connection.rollback();
                    return new ActionResult(
                            false,
                            "Không có ca đang mở để kết thúc.",
                            null);
                }

                ShiftInfo shift = open.shiftId() == null
                        ? null : loadShiftById(
                                connection, employeeId,
                                open.shiftId());
                int workMinutes = Math.max(
                        0,
                        (int) Duration.between(
                                open.checkInAt(), now).toMinutes());
                String checkOutStatus =
                        calculateCheckOutStatus(now, shift);

                try (PreparedStatement statement =
                             connection.prepareStatement("""
                                     UPDATE staff_attendance
                                     SET checkOutAt=?,
                                         checkOutStatus=?,
                                         workMinutes=?,
                                         recordVersion=recordVersion+1
                                     WHERE attendanceID=?
                                       AND employeeID=?
                                       AND checkOutAt IS NULL
                                     """)) {
                    statement.setTimestamp(
                            1, Timestamp.valueOf(now));
                    statement.setString(2, checkOutStatus);
                    statement.setInt(3, workMinutes);
                    statement.setLong(
                            4, open.attendanceId());
                    statement.setInt(5, employeeId);
                    if (statement.executeUpdate() != 1) {
                        throw new SQLException(
                                "Ca đã được kết thúc ở phiên khác.");
                    }
                }
                refreshIntegrityToken(
                        connection, open.attendanceId());
                insertAudit(
                        connection, employeeId,
                        open.attendanceId(),
                        "EMPLOYEE", "CLOCK_OUT",
                        "Kết thúc ca bằng giờ máy chủ; "
                                + workMinutes + " phút; trạng thái "
                                + checkOutStatus,
                        now);
                connection.commit();
                return new ActionResult(
                        true,
                        "Đã kết thúc ca lúc " + formatTime(now)
                                + " • " + formatMinutes(workMinutes) + ".",
                        loadAttendanceById(
                                connection, employeeId,
                                open.attendanceId()));
            } catch (Exception exception) {
                connection.rollback();
                throw exception;
            } finally {
                connection.setAutoCommit(true);
            }
        } catch (Exception exception) {
            throw new IllegalStateException(
                    "Không thể kết thúc ca.", exception);
        }
    }

    public ActionResult requestCorrection(
            int employeeId,
            long attendanceId,
            LocalDateTime requestedCheckIn,
            LocalDateTime requestedCheckOut,
            String reason) {
        validateEmployeeId(employeeId);
        String cleanReason = reason == null ? "" : reason.trim();
        if (attendanceId <= 0) {
            return new ActionResult(
                    false, "Chưa chọn bản ghi cần chỉnh.", null);
        }
        if (cleanReason.length() < 10) {
            return new ActionResult(
                    false,
                    "Lý do cần ít nhất 10 ký tự để Manager kiểm tra.",
                    null);
        }
        if (requestedCheckIn != null
                && requestedCheckOut != null
                && requestedCheckOut.isBefore(requestedCheckIn)) {
            return new ActionResult(
                    false,
                    "Giờ ra đề nghị không thể trước giờ vào.",
                    null);
        }

        try (Connection connection = DBConnect.getConnection()) {
            connection.setAutoCommit(false);
            try {
                lockEmployee(connection, employeeId);
                LocalDateTime now = serverNow(connection);
                AttendanceEntry entry = loadAttendanceById(
                        connection, employeeId, attendanceId);
                if (entry == null) {
                    connection.rollback();
                    return new ActionResult(
                            false,
                            "Bản ghi không thuộc tài khoản đang đăng nhập.",
                            null);
                }
                if (hasPendingCorrection(
                        connection, employeeId, attendanceId)) {
                    connection.rollback();
                    return new ActionResult(
                            false,
                            "Bản ghi này đã có yêu cầu đang chờ Manager.",
                            entry);
                }

                long requestId;
                try (PreparedStatement statement =
                             connection.prepareStatement("""
                                     INSERT INTO
                                         attendance_adjustment_request(
                                         attendanceID, employeeID,
                                         requestedCheckIn,
                                         requestedCheckOut,
                                         reason, status
                                     ) VALUES(?, ?, ?, ?, ?,
                                         'Chờ Manager duyệt')
                                     """,
                                     Statement.RETURN_GENERATED_KEYS)) {
                    statement.setLong(1, attendanceId);
                    statement.setInt(2, employeeId);
                    setNullableTimestamp(
                            statement, 3, requestedCheckIn);
                    setNullableTimestamp(
                            statement, 4, requestedCheckOut);
                    statement.setString(5, cleanReason);
                    statement.executeUpdate();
                    try (ResultSet keys =
                                 statement.getGeneratedKeys()) {
                        if (!keys.next()) {
                            throw new SQLException(
                                    "Không lấy được mã yêu cầu.");
                        }
                        requestId = keys.getLong(1);
                    }
                }
                insertAudit(
                        connection, employeeId, attendanceId,
                        "EMPLOYEE", "REQUEST_CORRECTION",
                        "Gửi yêu cầu #" + requestId
                                + "; không sửa trực tiếp bản ghi.",
                        now);
                connection.commit();
                return new ActionResult(
                        true,
                        "Đã gửi yêu cầu chỉnh công #"
                                + requestId
                                + " cho Manager.",
                        entry);
            } catch (Exception exception) {
                connection.rollback();
                throw exception;
            } finally {
                connection.setAutoCommit(true);
            }
        } catch (Exception exception) {
            throw new IllegalStateException(
                    "Không thể gửi yêu cầu chỉnh công.",
                    exception);
        }
    }

    private Map<Integer, Integer>
            loadPendingCorrectionCountByEmployee(
            Connection connection) throws SQLException {
        Map<Integer, Integer> result = new HashMap<>();
        try (PreparedStatement statement =
                     connection.prepareStatement("""
                             SELECT employeeID, COUNT(*) amount
                             FROM attendance_adjustment_request
                             WHERE status='Chờ Manager duyệt'
                             GROUP BY employeeID
                             """);
             ResultSet resultSet = statement.executeQuery()) {
            while (resultSet.next()) {
                result.put(
                        resultSet.getInt("employeeID"),
                        resultSet.getInt("amount"));
            }
        }
        return result;
    }

    private void ensureStaffRole(
            Connection connection,
            int employeeId) throws SQLException {
        try (PreparedStatement statement =
                     connection.prepareStatement("""
                             SELECT role,
                                    COALESCE(
                                      status,
                                      'Đang làm việc') AS status
                             FROM employee
                             WHERE employeeID=?
                             """)) {
            statement.setInt(1, employeeId);
            try (ResultSet resultSet =
                         statement.executeQuery()) {
                if (!resultSet.next()) {
                    throw new SQLException(
                            "Không tìm thấy Nhân viên.");
                }
                String role = resultSet.getString("role");
                String normalized = role == null
                        ? "" : role.toLowerCase();
                if (normalized.contains("admin")
                        || normalized.contains("manager")
                        || normalized.contains("quản lý")
                        || normalized.contains("quan ly")
                        || normalized.contains("quản trị")
                        || normalized.contains("quan tri")) {
                    throw new SQLException(
                            "Chỉ được phân ca cho tài khoản Nhân viên.");
                }
                if (!"Đang làm việc".equalsIgnoreCase(
                        resultSet.getString("status"))) {
                    throw new SQLException(
                            "Không thể phân ca cho Nhân viên "
                                    + "đã ngừng làm việc.");
                }
            }
        }
    }

    private void ensureManagerRole(
            Connection connection,
            int managerId) throws SQLException {
        try (PreparedStatement statement =
                     connection.prepareStatement("""
                             SELECT role,
                                    COALESCE(
                                      status,
                                      'Đang làm việc') AS status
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
                            "Chỉ tài khoản Manager mới được "
                                    + "quản lý chấm công.");
                }
                if (!"Đang làm việc".equalsIgnoreCase(
                        resultSet.getString("status"))) {
                    throw new SQLException(
                            "Tài khoản Manager đã ngừng hoạt động.");
                }
            }
        }
    }

    private boolean hasOverlappingShift(
            Connection connection,
            int employeeId,
            long ignoredShiftId,
            LocalDateTime plannedStart,
            LocalDateTime plannedEnd) throws SQLException {
        try (PreparedStatement statement =
                     connection.prepareStatement("""
                             SELECT 1
                             FROM staff_shift_schedule
                             WHERE employeeID=?
                               AND shiftID<>?
                               AND COALESCE(status,'Đã phân')
                                 NOT IN (
                                   'Đã hủy','Hủy','Cancelled'
                                 )
                               AND plannedStart<?
                               AND plannedEnd>?
                             LIMIT 1
                             FOR UPDATE
                             """)) {
            statement.setInt(1, employeeId);
            statement.setLong(2, Math.max(0, ignoredShiftId));
            statement.setTimestamp(
                    3, Timestamp.valueOf(plannedEnd));
            statement.setTimestamp(
                    4, Timestamp.valueOf(plannedStart));
            try (ResultSet resultSet =
                         statement.executeQuery()) {
                return resultSet.next();
            }
        }
    }

    private ManagerCorrection loadCorrectionForUpdate(
            Connection connection,
            long requestId) throws SQLException {
        try (PreparedStatement statement =
                     connection.prepareStatement("""
                             SELECT ar.requestID,
                                    ar.attendanceID,
                                    ar.employeeID,
                                    e.employeeName,
                                    sa.checkInAt originalCheckIn,
                                    sa.checkOutAt originalCheckOut,
                                    ar.requestedCheckIn,
                                    ar.requestedCheckOut,
                                    ar.reason, ar.status,
                                    ar.managerNote,
                                    ar.createdAt
                             FROM
                               attendance_adjustment_request ar
                             JOIN employee e
                               ON e.employeeID=ar.employeeID
                             JOIN staff_attendance sa
                               ON sa.attendanceID=
                                 ar.attendanceID
                              AND sa.employeeID=
                                 ar.employeeID
                             WHERE ar.requestID=?
                             FOR UPDATE
                             """)) {
            statement.setLong(1, requestId);
            try (ResultSet resultSet =
                         statement.executeQuery()) {
                if (!resultSet.next()) return null;
                return new ManagerCorrection(
                        resultSet.getLong("requestID"),
                        resultSet.getLong("attendanceID"),
                        resultSet.getInt("employeeID"),
                        resultSet.getString("employeeName"),
                        toLocalDateTime(resultSet.getTimestamp(
                                "originalCheckIn")),
                        toLocalDateTime(resultSet.getTimestamp(
                                "originalCheckOut")),
                        toLocalDateTime(resultSet.getTimestamp(
                                "requestedCheckIn")),
                        toLocalDateTime(resultSet.getTimestamp(
                                "requestedCheckOut")),
                        resultSet.getString("reason"),
                        resultSet.getString("status"),
                        resultSet.getString("managerNote"),
                        toLocalDateTime(resultSet.getTimestamp(
                                "createdAt")));
            }
        }
    }

    private Policy loadPolicy(Connection connection)
            throws SQLException {
        try (PreparedStatement statement =
                     connection.prepareStatement("""
                             SELECT requireAssignedShift,
                                    allowedEarlyMinutes,
                                    defaultGraceMinutes,
                                    maxOpenShiftHours
                             FROM attendance_policy
                             WHERE policyID=1
                             """);
             ResultSet resultSet = statement.executeQuery()) {
            if (resultSet.next()) {
                return new Policy(
                        resultSet.getBoolean(
                                "requireAssignedShift"),
                        resultSet.getInt(
                                "allowedEarlyMinutes"),
                        resultSet.getInt(
                                "defaultGraceMinutes"),
                        resultSet.getInt(
                                "maxOpenShiftHours"));
            }
        }
        return new Policy(false, 30, 10, 16);
    }

    private LocalDateTime serverNow(Connection connection)
            throws SQLException {
        try (PreparedStatement statement =
                     connection.prepareStatement(VIETNAM_NOW_SQL);
             ResultSet resultSet = statement.executeQuery()) {
            if (!resultSet.next()) {
                throw new SQLException(
                        "MySQL không trả về thời gian máy chủ.");
            }
            Timestamp timestamp =
                    resultSet.getTimestamp("vietnamNow");
            if (timestamp == null) {
                throw new SQLException(
                        "Thời gian máy chủ không hợp lệ.");
            }
            return timestamp.toLocalDateTime();
        }
    }

    private void lockEmployee(
            Connection connection,
            int employeeId) throws SQLException {
        try (PreparedStatement statement =
                     connection.prepareStatement("""
                             SELECT employeeID
                             FROM employee
                             WHERE employeeID=?
                             FOR UPDATE
                             """)) {
            statement.setInt(1, employeeId);
            try (ResultSet resultSet = statement.executeQuery()) {
                if (!resultSet.next()) {
                    throw new SQLException(
                            "Không tìm thấy tài khoản Nhân viên.");
                }
            }
        }
    }

    private List<ShiftInfo> loadShifts(
            Connection connection,
            int employeeId,
            LocalDate from,
            LocalDate to) throws SQLException {
        String sql = """
                SELECT shiftID, shiftName, shiftDate,
                       plannedStart, plannedEnd,
                       graceMinutes, status
                FROM staff_shift_schedule
                WHERE employeeID=?
                  AND shiftDate BETWEEN ? AND ?
                  AND COALESCE(status,'Đã phân')
                      NOT IN ('Đã hủy','Hủy','Cancelled')
                ORDER BY plannedStart ASC
                """;
        try (PreparedStatement statement =
                     connection.prepareStatement(sql)) {
            statement.setInt(1, employeeId);
            statement.setDate(2, Date.valueOf(from));
            statement.setDate(3, Date.valueOf(to));
            try (ResultSet resultSet = statement.executeQuery()) {
                List<ShiftInfo> result = new ArrayList<>();
                while (resultSet.next()) {
                    result.add(mapShift(resultSet));
                }
                return result;
            }
        }
    }

    private ShiftInfo loadShiftById(
            Connection connection,
            int employeeId,
            long shiftId) throws SQLException {
        try (PreparedStatement statement =
                     connection.prepareStatement("""
                             SELECT shiftID, shiftName, shiftDate,
                                    plannedStart, plannedEnd,
                                    graceMinutes, status
                             FROM staff_shift_schedule
                             WHERE shiftID=? AND employeeID=?
                             """)) {
            statement.setLong(1, shiftId);
            statement.setInt(2, employeeId);
            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next()
                        ? mapShift(resultSet) : null;
            }
        }
    }

    private ShiftInfo mapShift(ResultSet resultSet)
            throws SQLException {
        return new ShiftInfo(
                resultSet.getLong("shiftID"),
                resultSet.getString("shiftName"),
                resultSet.getDate("shiftDate").toLocalDate(),
                resultSet.getTimestamp(
                        "plannedStart").toLocalDateTime(),
                resultSet.getTimestamp(
                        "plannedEnd").toLocalDateTime(),
                resultSet.getInt("graceMinutes"),
                resultSet.getString("status"));
    }

    private ShiftInfo chooseEligibleShift(
            List<ShiftInfo> shifts,
            LocalDateTime now,
            int allowedEarlyMinutes) {
        ShiftInfo best = null;
        long bestDistance = Long.MAX_VALUE;
        for (ShiftInfo shift : shifts) {
            LocalDateTime earliest =
                    shift.plannedStart()
                            .minusMinutes(allowedEarlyMinutes);
            LocalDateTime latest =
                    shift.plannedEnd().plusHours(4);
            if (now.isBefore(earliest)
                    || now.isAfter(latest)) {
                continue;
            }
            long distance = Math.abs(
                    Duration.between(
                            shift.plannedStart(), now).toMinutes());
            if (distance < bestDistance) {
                best = shift;
                bestDistance = distance;
            }
        }
        return best;
    }

    private ShiftInfo chooseDisplayShift(
            List<ShiftInfo> shifts,
            LocalDateTime now,
            int allowedEarlyMinutes) {
        ShiftInfo eligible = chooseEligibleShift(
                shifts, now, allowedEarlyMinutes);
        if (eligible != null) return eligible;
        for (ShiftInfo shift : shifts) {
            if (!shift.plannedEnd().isBefore(now)) {
                return shift;
            }
        }
        return shifts.isEmpty() ? null
                : shifts.get(shifts.size() - 1);
    }

    private boolean alreadyClockedForTarget(
            Connection connection,
            int employeeId,
            LocalDate date,
            ShiftInfo shift) throws SQLException {
        String sql = shift == null
                ? """
                  SELECT 1 FROM staff_attendance
                  WHERE employeeID=? AND attendanceDate=?
                    AND shiftID IS NULL
                  LIMIT 1
                  """
                : """
                  SELECT 1 FROM staff_attendance
                  WHERE employeeID=? AND shiftID=?
                  LIMIT 1
                  """;
        try (PreparedStatement statement =
                     connection.prepareStatement(sql)) {
            statement.setInt(1, employeeId);
            if (shift == null) {
                statement.setDate(2, Date.valueOf(date));
            } else {
                statement.setLong(2, shift.shiftId());
            }
            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next();
            }
        }
    }

    private long insertAttendance(
            Connection connection,
            int employeeId,
            ShiftInfo shift,
            LocalDateTime now,
            String checkInStatus) throws SQLException {
        String sql = """
                INSERT INTO staff_attendance(
                    employeeID, shiftID, attendanceDate,
                    checkInAt, checkInStatus, source,
                    recordVersion
                ) VALUES(?, ?, ?, ?, ?, 'STAFF_PORTAL', 1)
                """;
        try (PreparedStatement statement =
                     connection.prepareStatement(
                             sql, Statement.RETURN_GENERATED_KEYS)) {
            statement.setInt(1, employeeId);
            if (shift == null) {
                statement.setNull(2, Types.BIGINT);
            } else {
                statement.setLong(2, shift.shiftId());
            }
            statement.setDate(
                    3, Date.valueOf(now.toLocalDate()));
            statement.setTimestamp(
                    4, Timestamp.valueOf(now));
            statement.setString(5, checkInStatus);
            statement.executeUpdate();
            try (ResultSet keys = statement.getGeneratedKeys()) {
                if (!keys.next()) {
                    throw new SQLException(
                            "Không lấy được mã chấm công.");
                }
                return keys.getLong(1);
            }
        }
    }

    private AttendanceEntry loadOpenAttendance(
            Connection connection,
            int employeeId,
            boolean forUpdate) throws SQLException {
        String sql = attendanceSelect()
                + " WHERE sa.employeeID=? "
                + "AND sa.checkOutAt IS NULL "
                + "ORDER BY sa.checkInAt DESC LIMIT 1"
                + (forUpdate ? " FOR UPDATE" : "");
        try (PreparedStatement statement =
                     connection.prepareStatement(sql)) {
            statement.setInt(1, employeeId);
            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next()
                        ? mapAttendance(resultSet) : null;
            }
        }
    }

    private AttendanceEntry loadTodayAttendance(
            Connection connection,
            int employeeId,
            LocalDate date,
            ShiftInfo shift) throws SQLException {
        String sql;
        if (shift != null) {
            sql = attendanceSelect()
                    + " WHERE sa.employeeID=? AND sa.shiftID=? "
                    + "ORDER BY sa.checkInAt DESC LIMIT 1";
        } else {
            sql = attendanceSelect()
                    + " WHERE sa.employeeID=? "
                    + "AND sa.attendanceDate=? "
                    + "ORDER BY sa.checkInAt DESC LIMIT 1";
        }
        try (PreparedStatement statement =
                     connection.prepareStatement(sql)) {
            statement.setInt(1, employeeId);
            if (shift != null) {
                statement.setLong(2, shift.shiftId());
            } else {
                statement.setDate(2, Date.valueOf(date));
            }
            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next()
                        ? mapAttendance(resultSet) : null;
            }
        }
    }

    private List<AttendanceEntry> loadAttendance(
            Connection connection,
            int employeeId,
            LocalDate from,
            LocalDate to) throws SQLException {
        String sql = attendanceSelect()
                + " WHERE sa.employeeID=? "
                + "AND sa.attendanceDate BETWEEN ? AND ? "
                + "ORDER BY sa.attendanceDate ASC, "
                + "sa.checkInAt ASC";
        try (PreparedStatement statement =
                     connection.prepareStatement(sql)) {
            statement.setInt(1, employeeId);
            statement.setDate(2, Date.valueOf(from));
            statement.setDate(3, Date.valueOf(to));
            try (ResultSet resultSet = statement.executeQuery()) {
                List<AttendanceEntry> result = new ArrayList<>();
                while (resultSet.next()) {
                    result.add(mapAttendance(resultSet));
                }
                return result;
            }
        }
    }

    private AttendanceEntry loadAttendanceById(
            Connection connection,
            int employeeId,
            long attendanceId) throws SQLException {
        String sql = attendanceSelect()
                + " WHERE sa.attendanceID=? "
                + "AND sa.employeeID=?";
        try (PreparedStatement statement =
                     connection.prepareStatement(sql)) {
            statement.setLong(1, attendanceId);
            statement.setInt(2, employeeId);
            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next()
                        ? mapAttendance(resultSet) : null;
            }
        }
    }

    private String attendanceSelect() {
        return "SELECT sa.*, (sa.integrityToken="
                + INTEGRITY_EXPRESSION
                + ") integrityValid FROM staff_attendance sa";
    }

    private AttendanceEntry mapAttendance(ResultSet resultSet)
            throws SQLException {
        Object rawShiftId = resultSet.getObject("shiftID");
        return new AttendanceEntry(
                resultSet.getLong("attendanceID"),
                rawShiftId == null
                        ? null : resultSet.getLong("shiftID"),
                resultSet.getDate(
                        "attendanceDate").toLocalDate(),
                toLocalDateTime(
                        resultSet.getTimestamp("checkInAt")),
                toLocalDateTime(
                        resultSet.getTimestamp("checkOutAt")),
                resultSet.getString("checkInStatus"),
                resultSet.getString("checkOutStatus"),
                resultSet.getInt("workMinutes"),
                resultSet.getBoolean("integrityValid"));
    }

    private void refreshIntegrityToken(
            Connection connection,
            long attendanceId) throws SQLException {
        String sql = "UPDATE staff_attendance "
                + "SET integrityToken=" + INTEGRITY_EXPRESSION
                + " WHERE attendanceID=?";
        try (PreparedStatement statement =
                     connection.prepareStatement(sql)) {
            statement.setLong(1, attendanceId);
            statement.executeUpdate();
        }
    }

    private void insertAudit(
            Connection connection,
            int employeeId,
            Long attendanceId,
            String actorRole,
            String actionType,
            String details,
            LocalDateTime serverAt) throws SQLException {
        try (PreparedStatement statement =
                     connection.prepareStatement("""
                             INSERT INTO attendance_audit_log(
                                 employeeID, attendanceID,
                                 actorRole, actionType,
                                 details, serverAt
                             ) VALUES(?, ?, ?, ?, ?, ?)
                             """)) {
            statement.setInt(1, employeeId);
            if (attendanceId == null || attendanceId <= 0) {
                statement.setNull(2, Types.BIGINT);
            } else {
                statement.setLong(2, attendanceId);
            }
            statement.setString(3, actorRole);
            statement.setString(4, actionType);
            statement.setString(5, details);
            statement.setTimestamp(
                    6, Timestamp.valueOf(serverAt));
            statement.executeUpdate();
        }
    }

    private boolean hasPendingCorrection(
            Connection connection,
            int employeeId,
            long attendanceId) throws SQLException {
        try (PreparedStatement statement =
                     connection.prepareStatement("""
                             SELECT 1
                             FROM attendance_adjustment_request
                             WHERE employeeID=?
                               AND attendanceID=?
                               AND status='Chờ Manager duyệt'
                             LIMIT 1
                             """)) {
            statement.setInt(1, employeeId);
            statement.setLong(2, attendanceId);
            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next();
            }
        }
    }

    private String calculateCheckInStatus(
            LocalDateTime now,
            ShiftInfo shift,
            int graceMinutes) {
        if (shift == null) return "Ca linh hoạt";
        LocalDateTime onTimeUntil =
                shift.plannedStart().plusMinutes(graceMinutes);
        if (now.isAfter(onTimeUntil)) return "Đi muộn";
        if (now.isBefore(shift.plannedStart())) return "Đến sớm";
        return "Đúng giờ";
    }

    private String calculateCheckOutStatus(
            LocalDateTime now,
            ShiftInfo shift) {
        if (shift == null) return "Đã kết thúc";
        if (now.isBefore(shift.plannedEnd().minusMinutes(5))) {
            return "Về sớm";
        }
        return "Đúng giờ";
    }

    private void validateEmployeeId(int employeeId) {
        if (employeeId <= 0) {
            throw new IllegalArgumentException(
                    "Phiên đăng nhập Nhân viên không hợp lệ.");
        }
    }

    private void validateManagerId(int managerId) {
        if (managerId <= 0) {
            throw new IllegalArgumentException(
                    "Phiên đăng nhập Manager không hợp lệ.");
        }
    }

    private void setNullableTimestamp(
            PreparedStatement statement,
            int index,
            LocalDateTime value) throws SQLException {
        if (value == null) {
            statement.setNull(index, Types.TIMESTAMP);
        } else {
            statement.setTimestamp(
                    index, Timestamp.valueOf(value));
        }
    }

    private LocalDateTime toLocalDateTime(Timestamp value) {
        return value == null ? null : value.toLocalDateTime();
    }

    private String formatTime(LocalDateTime value) {
        if (value == null) return "—";
        return String.format(
                "%02d:%02d:%02d",
                value.getHour(),
                value.getMinute(),
                value.getSecond());
    }

    private String formatMinutes(int minutes) {
        int safe = Math.max(0, minutes);
        int hours = safe / 60;
        int remaining = safe % 60;
        if (hours <= 0) return remaining + " phút";
        return hours + " giờ " + remaining + " phút";
    }
}
