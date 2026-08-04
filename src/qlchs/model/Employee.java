package qlchs.model;

public class Employee {
    private int employeeId;
    private String employeeName;
    private String role;
    private String phone;
    private String address;
    private String status; // Thêm trạng thái Đang làm việc / Đã nghỉ việc
    
    // Thêm 2 trường này để lấy tài khoản đăng nhập từ bảng Admin ghép vào
    private String username;
    private String password;
    
    private Admin admin;
    
    public Employee() {
    }
    
    public Employee(int employeeId, String employeeName, String role, String phone, String address, String status, String username, String password) {
        this.employeeId = employeeId;
        this.employeeName = employeeName;
        this.role = role;
        this.phone = phone;
        this.address = address;
        this.status = status;
        this.username = username;
        this.password = password;
    }

    public int getEmployeeId() { return employeeId; }
    public void setEmployeeId(int employeeId) { this.employeeId = employeeId; }

    public String getEmployeeName() { return employeeName; }
    public void setEmployeeName(String employeeName) { this.employeeName = employeeName; }

    public String getRole() { return role; }
    public void setRole(String role) { this.role = role; }

    public String getPhone() { return phone; }
    public void setPhone(String phone) { this.phone = phone; }

    public String getAddress() { return address; }
    public void setAddress(String address) { this.address = address; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public String getUsername() { return username; }
    public void setUsername(String username) { this.username = username; }

    public String getPassword() { return password; }
    public void setPassword(String password) { this.password = password; }

    public Admin getAdmin() { return admin; }
    public void setAdmin(Admin admin) { this.admin = admin; }

    @Override
    public String toString() {
        return employeeId + " - " + employeeName;
    }
}