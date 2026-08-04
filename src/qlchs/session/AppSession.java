package qlchs.session;

/**
 * Trạng thái dùng chung cho luồng Khách xem thử -> Đăng nhập/Đăng ký.
 *
 * Ứng dụng là desktop một người dùng nên session tĩnh là đủ cho vòng đời
 * hiện tại. Lớp này không lưu mật khẩu hoặc dữ liệu nhạy cảm.
 */
public final class AppSession {

    private static boolean guestMode;
    private static Integer pendingBookId;
    private static boolean registrationRequested;

    private AppSession() {
    }

    public static void enterGuestMode() {
        guestMode = true;
        pendingBookId = null;
        registrationRequested = false;
    }

    public static boolean isGuestMode() {
        return guestMode;
    }

    /**
     * Ghi nhớ hành động mà khách đang làm trước khi chuyển về màn xác thực.
     */
    public static void requestAuthentication(Integer bookId, boolean openRegistration) {
        guestMode = true;
        if (bookId != null && bookId > 0) {
            pendingBookId = bookId;
        }
        registrationRequested = openRegistration;
    }

    public static boolean consumeRegistrationRequest() {
        boolean requested = registrationRequested;
        registrationRequested = false;
        return requested;
    }

    /**
     * Đánh dấu đã xác thực khách hàng. pendingBookId được giữ lại để E-Library
     * có thể mở lại đúng cuốn sách khách vừa xem.
     */
    public static void completeCustomerLogin() {
        guestMode = false;
        registrationRequested = false;
    }

    public static Integer consumePendingBookId() {
        Integer value = pendingBookId;
        pendingBookId = null;
        return value;
    }

    public static void reset() {
        guestMode = false;
        pendingBookId = null;
        registrationRequested = false;
    }
}
