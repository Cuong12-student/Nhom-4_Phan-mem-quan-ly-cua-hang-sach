package qlchs.controller;

import java.sql.Timestamp;
import java.text.SimpleDateFormat;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import javafx.scene.control.cell.PropertyValueFactory;
import qlchs.dao.CustomerDAO;
import qlchs.model.Customer;

public class CustomerController {
    
    @FXML private TextField txtCustomerName;
    @FXML private TextField txtCustomerPhone;
    @FXML private TextField txtUsername;
    @FXML private TextField txtPassword;
    @FXML private ComboBox<String> cbCustomerRank;
    @FXML private TextField txtRewardPoints; 
    
    @FXML private TableView<Customer> tableCustomer;
    @FXML private TableColumn<Customer, Integer> colCustomerId;
    @FXML private TableColumn<Customer, String> colCustomerName;
    @FXML private TableColumn<Customer, String> colCustomerPhone;
    @FXML private TableColumn<Customer, String> colUsername;
    @FXML private TableColumn<Customer, String> colCustomerRank;
    @FXML private TableColumn<Customer, Integer> colCustomerPoints;
    @FXML private TableColumn<Customer, Timestamp> colCreatedAt;
    
    private CustomerDAO dao = new CustomerDAO();
    private ObservableList<Customer> customerList = FXCollections.observableArrayList();
    private Customer selectedCustomer = null;
    
    @FXML
    public void initialize() {
        cbCustomerRank.setItems(FXCollections.observableArrayList("Đồng", "Bạc", "Vàng", "Bạch Kim", "Kim Cương"));
        cbCustomerRank.setValue("Đồng");

        // AUTO-SYNC: KHI ADMIN CHỌN HẠNG, HỆ THỐNG TỰ ĐIỀN ĐIỂM
        cbCustomerRank.setOnAction(e -> autoSyncPoints());

        colCustomerId.setCellValueFactory(new PropertyValueFactory<>("id"));
        colCustomerName.setCellValueFactory(new PropertyValueFactory<>("name"));
        colCustomerPhone.setCellValueFactory(new PropertyValueFactory<>("phone"));
        colUsername.setCellValueFactory(new PropertyValueFactory<>("username"));
        colCustomerPoints.setCellValueFactory(new PropertyValueFactory<>("rewardPoints"));
        
        colCreatedAt.setCellValueFactory(new PropertyValueFactory<>("createdAt"));
        colCreatedAt.setCellFactory(column -> {
            return new TableCell<Customer, Timestamp>() {
                private SimpleDateFormat format = new SimpleDateFormat("dd/MM/yyyy HH:mm");
                @Override
                protected void updateItem(Timestamp item, boolean empty) {
                    super.updateItem(item, empty);
                    if (empty || item == null) {
                        setText(null);
                    } else {
                        setText(format.format(item));
                    }
                }
            };
        });

        colCustomerRank.setCellValueFactory(new PropertyValueFactory<>("customerRank"));
        colCustomerRank.setCellFactory(column -> {
            return new TableCell<Customer, String>() {
                @Override
                protected void updateItem(String item, boolean empty) {
                    super.updateItem(item, empty);
                    if (empty || item == null) {
                        setText(null);
                        setStyle("");
                    } else {
                        String iconText = "";
                        String colorStyle = "-fx-font-weight: bold; ";
                        switch(item) {
                            case "Đồng": iconText = "🥉 Đồng"; colorStyle += "-fx-text-fill: #bf8970;"; break;
                            case "Bạc": iconText = "🥈 Bạc"; colorStyle += "-fx-text-fill: #95a5a6;"; break;
                            case "Vàng": iconText = "🥇 Vàng"; colorStyle += "-fx-text-fill: #f1c40f;"; break;
                            case "Bạch Kim": iconText = "💎 Bạch Kim"; colorStyle += "-fx-text-fill: #3498db;"; break;
                            case "Kim Cương": iconText = "👑 Kim Cương"; colorStyle += "-fx-text-fill: #9b59b6;"; break;
                            default: iconText = item; colorStyle += "-fx-text-fill: #34495e;"; break;
                        }
                        setText(iconText);
                        setStyle(colorStyle);
                    }
                }
            };
        });

        tableCustomer.getSelectionModel().selectedItemProperty().addListener((obs, oldSelection, newSelection) -> {
            if (newSelection != null) {
                selectedCustomer = newSelection;
                txtCustomerName.setText(selectedCustomer.getName());
                txtCustomerPhone.setText(selectedCustomer.getPhone());
                txtUsername.setText(selectedCustomer.getUsername());
                txtPassword.setText(selectedCustomer.getPassword());
                
                // Tắt tạm Event listener để đổ dữ liệu cũ vào không bị đè
                cbCustomerRank.setOnAction(null);
                cbCustomerRank.setValue(selectedCustomer.getCustomerRank()); 
                txtRewardPoints.setText(String.valueOf(selectedCustomer.getRewardPoints()));
                // Bật lại listener
                cbCustomerRank.setOnAction(e -> autoSyncPoints());
            }
        });

        loadTableData();
    }
    
    // HÀM MAPPER TỰ ĐỘNG QUY ĐỔI RANK RA ĐIỂM DÀNH CHO ADMIN
    private void autoSyncPoints() {
        if (cbCustomerRank.getValue() != null) {
            String rank = cbCustomerRank.getValue();
            int points = 0;
            switch (rank) {
                case "Đồng": points = 0; break;
                case "Bạc": points = 500; break;
                case "Vàng": points = 2000; break;
                case "Bạch Kim": points = 5000; break;
                case "Kim Cương": points = 10000; break;
            }
            txtRewardPoints.setText(String.valueOf(points));
        }
    }
    
    private void loadTableData() {
        customerList.clear();
        customerList.addAll(dao.getAll());
        tableCustomer.setItems(customerList);
    }
    
    @FXML
    public void handleAddCustomer(ActionEvent event) {
        String name = txtCustomerName.getText().trim();
        String phone = txtCustomerPhone.getText().trim();
        String username = txtUsername.getText().trim();
        
        if (name.isEmpty() || phone.isEmpty()) {
            showAlert("Cảnh báo", "Vui lòng nhập Tên và Số điện thoại!", Alert.AlertType.WARNING);
            return;
        }
        
        if (username.isEmpty()) {
            username = phone;
        }
        
        Customer newCus = new Customer();
        newCus.setName(name);
        newCus.setPhone(phone);
        newCus.setUsername(username);
        newCus.setPassword(phone); 
        newCus.setRewardPoints(0); // Mặc định khách mới 0 điểm, class Customer sẽ tự set về Hạng Đồng
        
        if (dao.insert(newCus)) {
            showAlert("Thành công", "Đã tạo tài khoản E-Library cho: " + name, Alert.AlertType.INFORMATION);
            handleClear(null);
            loadTableData(); 
        } else {
            showAlert("Thất bại", "Lỗi lưu dữ liệu hoặc Tên đăng nhập bị trùng!", Alert.AlertType.ERROR);
        }
    }
    
    @FXML
    public void handleUpdateCustomer(ActionEvent event) {
        if (selectedCustomer == null) {
            showAlert("Cảnh báo", "Vui lòng chọn 1 khách hàng từ danh sách bên dưới để sửa!", Alert.AlertType.WARNING);
            return;
        }
        
        try {
            int newPoints = Integer.parseInt(txtRewardPoints.getText().trim());
            // Gọi hàm setRewardPoints để Model tự động tính lại Rank một lần nữa cho chắc
            selectedCustomer.setRewardPoints(newPoints); 
        } catch (Exception e) {
            showAlert("Cảnh báo", "Điểm tích lũy phải là số nguyên!", Alert.AlertType.WARNING);
            return;
        }

        selectedCustomer.setName(txtCustomerName.getText().trim());
        selectedCustomer.setPhone(txtCustomerPhone.getText().trim());
        selectedCustomer.setUsername(txtUsername.getText().trim());
        selectedCustomer.setPassword(txtPassword.getText().trim());
        selectedCustomer.setCustomerRank(cbCustomerRank.getValue()); 
        
        if (dao.update(selectedCustomer)) {
            showAlert("Thành công", "Đã đồng bộ Rank và Điểm tích lũy thành công!", Alert.AlertType.INFORMATION);
            loadTableData();
            handleClear(null);
        } else {
            showAlert("Thất bại", "Lỗi khi cập nhật dữ liệu!", Alert.AlertType.ERROR);
        }
    }
    
    @FXML
    public void handleClear(ActionEvent event) {
        txtCustomerName.clear();
        txtCustomerPhone.clear();
        txtUsername.clear();
        txtPassword.clear();
        txtRewardPoints.clear();
        cbCustomerRank.setOnAction(null);
        cbCustomerRank.setValue("Đồng");
        cbCustomerRank.setOnAction(e -> autoSyncPoints());
        selectedCustomer = null;
        tableCustomer.getSelectionModel().clearSelection();
    }
    
    private void showAlert(String title, String content, Alert.AlertType type) {
        Alert alert = new Alert(type);
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.setContentText(content);
        alert.showAndWait();
    }
}