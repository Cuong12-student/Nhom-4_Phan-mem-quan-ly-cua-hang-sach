package qlchs.controller;

import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.control.cell.PropertyValueFactory;
import javafx.stage.Stage;
import qlchs.dao.EmployeeDAO;
import qlchs.dao.AdminDAO;
import qlchs.model.Employee;

public class EmployeeController {
    
    @FXML private TextField txtEmployeeId, txtEmployeeName, txtPhone, txtAddress, txtSearch, txtUsername, txtPassword;
    @FXML private ComboBox<String> cbRole, cbStatus;
    @FXML private TableView<Employee> tblEmployees;
    @FXML private TableColumn<Employee, Integer> colEmployeeId;
    @FXML private TableColumn<Employee, String> colEmployeeName, colRole, colPhone, colUsername, colStatus;
    @FXML private Label lblStatus;
    
    private EmployeeDAO dao = new EmployeeDAO();
    private AdminDAO adminDAO = new AdminDAO();
    private ObservableList<Employee> employeeList = FXCollections.observableArrayList();
    private Employee selectedEmployee = null;
    
    @FXML
    public void initialize() {
        // LỚP GIÁP 1: MẶC ĐỊNH CHỈ CHO TẠO MANAGER VÀ STAFF
        cbRole.setItems(FXCollections.observableArrayList("manager", "staff"));
        cbRole.setValue("staff");
        cbStatus.setItems(FXCollections.observableArrayList("Đang làm việc", "Đã nghỉ việc"));
        cbStatus.setValue("Đang làm việc");

        colEmployeeId.setCellValueFactory(new PropertyValueFactory<>("employeeId"));
        colEmployeeName.setCellValueFactory(new PropertyValueFactory<>("employeeName"));
        colRole.setCellValueFactory(new PropertyValueFactory<>("role"));
        colPhone.setCellValueFactory(new PropertyValueFactory<>("phone"));
        colUsername.setCellValueFactory(new PropertyValueFactory<>("username"));
        colStatus.setCellValueFactory(new PropertyValueFactory<>("status"));
        
        colStatus.setCellFactory(column -> new TableCell<Employee, String>() {
            @Override
            protected void updateItem(String item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null) { setText(null); setStyle(""); } else {
                    setText(item);
                    if (item.equals("Đã nghỉ việc")) setStyle("-fx-text-fill: #e74c3c; -fx-font-weight: bold;");
                    else setStyle("-fx-text-fill: #2ecc71; -fx-font-weight: bold;");
                }
            }
        });

        tblEmployees.getSelectionModel().selectedItemProperty().addListener((obs, oldSelection, newSelection) -> {
            if (newSelection != null) {
                selectedEmployee = newSelection;
                txtEmployeeId.setText(String.valueOf(selectedEmployee.getEmployeeId()));
                txtEmployeeName.setText(selectedEmployee.getEmployeeName());
                txtPhone.setText(selectedEmployee.getPhone());
                txtAddress.setText(selectedEmployee.getAddress());
                txtUsername.setText(selectedEmployee.getUsername());
                txtUsername.setEditable(false); 
                
                txtPassword.setText("Bảo mật (Không hiển thị)");
                txtPassword.setEditable(true); 
                
                // LỚP GIÁP 2: BẢO VỆ SẾP TỔNG KHỎI BỊ GIÁNG CHỨC VÀ ĐUỔI VIỆC
                if (selectedEmployee.getRole().equalsIgnoreCase("admin")) {
                    cbRole.setItems(FXCollections.observableArrayList("admin"));
                    cbRole.setValue("admin");
                    cbRole.setDisable(true); // Đóng băng ô phân quyền
                    cbStatus.setValue(selectedEmployee.getStatus());
                    cbStatus.setDisable(true); // Đóng băng ô trạng thái
                } else {
                    cbRole.setItems(FXCollections.observableArrayList("manager", "staff"));
                    cbRole.setValue(selectedEmployee.getRole());
                    cbRole.setDisable(false); // Mở khóa cho nhân viên thường
                    cbStatus.setValue(selectedEmployee.getStatus());
                    cbStatus.setDisable(false);
                }
            }
        });

        loadTableData();
        generateNewEmployeeId();
    }
    
    private void generateNewEmployeeId() {
        int maxId = dao.getMaxEmployeeId();
        txtEmployeeId.setText(String.valueOf(maxId + 1));
        txtEmployeeId.setEditable(false);
        txtEmployeeId.setStyle("-fx-background-color: #f0f0f0; -fx-font-weight: bold;");
    }
    
    private void loadTableData() {
        employeeList.clear(); employeeList.addAll(dao.getAll());
        tblEmployees.setItems(employeeList);
    }
    
    @FXML
    public void handleAdd(ActionEvent event) {
        String name = txtEmployeeName.getText().trim();
        String phone = txtPhone.getText().trim();
        String username = txtUsername.getText().trim();
        String pass = txtPassword.getText().trim();
        
        if (name.isEmpty() || username.isEmpty() || pass.isEmpty()) {
            showAlert("Cảnh báo", "Vui lòng nhập Tên NV, Tài khoản và Mật khẩu!", Alert.AlertType.WARNING); return;
        }
        
        Employee emp = new Employee();
        emp.setEmployeeName(name); emp.setPhone(phone);
        emp.setAddress(txtAddress.getText().trim()); 
        emp.setRole(cbRole.getValue()); // Chỗ này sếp chỉ chọn được manager/staff thôi
        emp.setUsername(username); emp.setPassword(pass);
        
        if (dao.insert(emp)) {
            showAlert("Thành công", "Đã cấp tài khoản và tạo hồ sơ cho: " + name, Alert.AlertType.INFORMATION);
            handleClear(null); loadTableData();
        } else {
            showAlert("Thất bại", "Tài khoản đăng nhập có thể đã bị trùng!", Alert.AlertType.ERROR);
        }
    }
    
    @FXML
    public void handleUpdate(ActionEvent event) {
        if (selectedEmployee == null) {
            showAlert("Cảnh báo", "Vui lòng chọn nhân viên!", Alert.AlertType.WARNING); return;
        }
        
        selectedEmployee.setEmployeeName(txtEmployeeName.getText().trim());
        selectedEmployee.setRole(cbRole.getValue());
        selectedEmployee.setPhone(txtPhone.getText().trim());
        selectedEmployee.setAddress(txtAddress.getText().trim());
        selectedEmployee.setStatus(cbStatus.getValue());
        
        selectedEmployee.setPassword(txtPassword.getText().trim());
        
        if (dao.update(selectedEmployee)) {
            showAlert("Thành công", "Đã cập nhật hồ sơ thành công!", Alert.AlertType.INFORMATION);
            loadTableData(); handleClear(null);
        } else {
            showAlert("Thất bại", "Lỗi cập nhật!", Alert.AlertType.ERROR);
        }
    }
    
    @FXML
    public void handleDelete(ActionEvent event) {
        if (selectedEmployee == null) return;
        
        // LỚP GIÁP 3: CHỐNG ẤN NHẦM ĐUỔI VIỆC SẾP
        if (selectedEmployee.getRole().equalsIgnoreCase("admin")) {
            showAlert("Cảnh báo", "Lỗi Hệ Thống: Không thể vô hiệu hóa tài khoản của Sếp Tổng!", Alert.AlertType.ERROR);
            return;
        }
        
        Alert confirm = new Alert(Alert.AlertType.CONFIRMATION);
        confirm.setTitle("Chuyển trạng thái");
        confirm.setContentText("Xác nhận cho nhân viên " + selectedEmployee.getEmployeeName() + " nghỉ việc?");
        if (confirm.showAndWait().get() == ButtonType.OK) {
            if (dao.delete(selectedEmployee.getEmployeeId())) {
                showAlert("Thành công", "Đã chuyển trạng thái Nghỉ việc!", Alert.AlertType.INFORMATION);
                loadTableData(); handleClear(null);
            }
        }
    }
    
    @FXML
    public void handleClear(ActionEvent event) {
        generateNewEmployeeId();
        txtEmployeeName.clear(); txtPhone.clear(); txtAddress.clear();
        txtUsername.clear(); txtUsername.setEditable(true);
        txtPassword.clear(); txtPassword.setEditable(true);
        
        // Mở khóa lại ComboBox khi reset form
        cbRole.setItems(FXCollections.observableArrayList("manager", "staff"));
        cbRole.setValue("staff");
        cbRole.setDisable(false);
        cbStatus.setValue("Đang làm việc");
        cbStatus.setDisable(false);
        
        selectedEmployee = null; tblEmployees.getSelectionModel().clearSelection();
    }
    
    @FXML
    public void backToMain(ActionEvent event) {
        try {
            FXMLLoader loader = new FXMLLoader(getClass().getResource("/qlchs.fxml/main.fxml"));
            Scene scene = new Scene(loader.load(), 1000, 700);
            Stage stage = (Stage) ((Node) event.getSource()).getScene().getWindow();
            stage.setTitle("Quản lý cửa hàng sách"); stage.setScene(scene);
            stage.centerOnScreen(); stage.show();
        } catch (Exception e) { e.printStackTrace(); }
    }
    
    private void showAlert(String title, String content, Alert.AlertType type) {
        Alert alert = new Alert(type); alert.setTitle(title);
        alert.setHeaderText(null); alert.setContentText(content); alert.showAndWait();
    }
}