/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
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
import qlchs.dao.BookDAO;
import qlchs.dao.CustomerDAO;
import qlchs.dao.EmployeeDAO;
import qlchs.dao.OrderDAO;
import qlchs.dao.OrderDetailsDAO;
import qlchs.model.Order;
import qlchs.model.OrderView;
import qlchs.model.OrderDetails;
import qlchs.model.Book;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

public class OrderController {
    
    // ========== TAB 1: BÁN HÀNG ==========
    @FXML private TextField txtOrderId;
    @FXML private ComboBox<String> cbCustomer;
    @FXML private ComboBox<String> cbEmployee;
    @FXML private Label lblOrderDate;
    @FXML private Label lblTotal;
    
    // Chọn sách - THAY ĐỔI: ComboBox hiển thị Book thay vì Integer
    @FXML private ComboBox<Book> cbBookId;
    @FXML private TextField txtQuantity;
    @FXML private Label lblPrice;
    @FXML private Label lblStock;
    @FXML private Label lblItemTotal;
    
    // Giỏ hàng
    @FXML private TableView<CartItem> tblCart;
    @FXML private TableColumn<CartItem, Integer> colBookId;
    @FXML private TableColumn<CartItem, String> colBookName;
    @FXML private TableColumn<CartItem, Integer> colQuantity;
    @FXML private TableColumn<CartItem, BigDecimal> colPrice;
    @FXML private TableColumn<CartItem, BigDecimal> colTotal;
    @FXML private TableColumn<CartItem, Void> colAction;
    
    // ========== TAB 2: QUẢN LÝ HÓA ĐƠN ==========
    @FXML private TextField txtSearchOrder;
    @FXML private TableView<OrderView> tblOrders;
    @FXML private TableColumn<OrderView, Integer> colOrderId;
    @FXML private TableColumn<OrderView, String> colCustomerName;
    @FXML private TableColumn<OrderView, String> colEmployeeName;
    @FXML private TableColumn<OrderView, LocalDateTime> colOrderDate;
    @FXML private TableColumn<OrderView, BigDecimal> colTotalAmount;
    
    // Chi tiết hóa đơn
    @FXML private Label lblDetailOrderId;
    @FXML private Label lblDetailCustomer;
    @FXML private Label lblDetailDate;
    @FXML private TableView<OrderDetails> tblOrderDetails;
    @FXML private TableColumn<OrderDetails, Integer> colDetailBookId;
    @FXML private TableColumn<OrderDetails, String> colDetailBookName;
    @FXML private TableColumn<OrderDetails, Integer> colDetailQuantity;
    @FXML private TableColumn<OrderDetails, BigDecimal> colDetailPrice;
    @FXML private TableColumn<OrderDetails, BigDecimal> colDetailTotal;
    
    // Thống kê
    @FXML private Label lblTotalRevenue;
    
    // DAO
    private OrderDAO orderDAO = new OrderDAO();
    private CustomerDAO customerDAO = new CustomerDAO();
    private EmployeeDAO employeeDAO = new EmployeeDAO();
    private BookDAO bookDAO = new BookDAO();
    private OrderDetailsDAO orderDetailsDAO = new OrderDetailsDAO();
    
    // Giỏ hàng
    private ObservableList<CartItem> cartItems = FXCollections.observableArrayList();
    
    // Model cho giỏ hàng
    public static class CartItem {
        private int bookId;
        private String bookName;
        private int quantity;
        private BigDecimal price;
        private BigDecimal total;
        
        public CartItem(int bookId, String bookName, int quantity, BigDecimal price) {
            this.bookId = bookId;
            this.bookName = bookName;
            this.quantity = quantity;
            this.price = price;
            this.total = price.multiply(BigDecimal.valueOf(quantity));
        }
        
        public int getBookId() { return bookId; }
        public String getBookName() { return bookName; }
        public int getQuantity() { return quantity; }
        public BigDecimal getPrice() { return price; }
        public BigDecimal getTotal() { return total; }
        
        public void setQuantity(int quantity) { 
            this.quantity = quantity; 
            this.total = price.multiply(BigDecimal.valueOf(quantity));
        }
    }
    
    @FXML
    public void initialize() {
        System.out.println("=== OrderController khởi tạo ===");
        
        // Khởi tạo các thành phần
        loadCustomerComboBox();
        loadEmployeeComboBox();
        loadBookComboBox(); // ĐÃ SỬA: load sách dưới dạng Book
        
        generateNewOrderId();
        updateDateTime();
        
        setupCartTable();
        setupOrderTable();
        setupOrderDetailsTable();
        loadOrderList();
        loadTotalRevenue();
        
        txtQuantity.textProperty().addListener((obs, oldVal, newVal) -> calculateItemTotal());
        
        // Lắng nghe chọn sách
        cbBookId.valueProperty().addListener((obs, oldVal, newVal) -> {
            if (newVal != null) {
                loadBookInfo(newVal);
            }
        });
        
        System.out.println("Khởi tạo hoàn tất");
    }
    
    // ========== TỰ ĐỘNG TẠO MÃ HÓA ĐƠN ==========
    private void generateNewOrderId() {
        int maxId = orderDAO.getMaxOrderId();
        txtOrderId.setText(String.valueOf(maxId + 1));
        txtOrderId.setEditable(false);
        txtOrderId.setStyle("-fx-background-color: #f0f0f0; -fx-font-weight: bold;");
    }
    
    private void updateDateTime() {
        DateTimeFormatter formatter = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm:ss");
        lblOrderDate.setText(LocalDateTime.now().format(formatter));
    }
    
    private void loadCustomerComboBox() {
        ObservableList<String> customers = FXCollections.observableArrayList();
        customers.addAll(customerDAO.getAllCustomerName());
        cbCustomer.setItems(customers);
        
        if (!customers.isEmpty()) {
            cbCustomer.setValue(customers.get(0));
        }
    }
    
    private void loadEmployeeComboBox() {
        ObservableList<String> employees = FXCollections.observableArrayList();
        employees.addAll(employeeDAO.getAllEmployeeName());
        cbEmployee.setItems(employees);
        
        if (!employees.isEmpty()) {
            cbEmployee.setValue(employees.get(0));
        }
    }
    
    /**
     * Load danh sách sách vào ComboBox, hiển thị tên sách
     */
    private void loadBookComboBox() {
        ObservableList<Book> books = FXCollections.observableArrayList();
        books.addAll(bookDAO.getAll());
        cbBookId.setItems(books);
        
        // Hiển thị tên sách trong ComboBox
        cbBookId.setCellFactory(param -> new ListCell<Book>() {
            @Override
            protected void updateItem(Book item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null) {
                    setText(null);
                } else {
                    setText(item.getBookId() + " - " + item.getBookName());
                }
            }
        });
        
        // Hiển thị khi đã chọn
        cbBookId.setButtonCell(new ListCell<Book>() {
            @Override
            protected void updateItem(Book item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null) {
                    setText(null);
                } else {
                    setText(item.getBookId() + " - " + item.getBookName());
                }
            }
        });
    }
    
    private void loadBookInfo(Book book) {
        if (book != null) {
            lblPrice.setText(String.format("%,.0fđ", book.getPrice()));
            lblStock.setText(String.valueOf(book.getQuantity()));
            calculateItemTotal();
        }
    }
    
    private void calculateItemTotal() {
        try {
            if (!txtQuantity.getText().isEmpty() && cbBookId.getValue() != null) {
                int quantity = Integer.parseInt(txtQuantity.getText());
                if (quantity > 0) {
                    Book book = cbBookId.getValue();
                    if (book != null) {
                        BigDecimal total = BigDecimal.valueOf(book.getPrice()).multiply(BigDecimal.valueOf(quantity));
                        lblItemTotal.setText(String.format("%,.0fđ", total));
                    }
                } else {
                    lblItemTotal.setText("0đ");
                }
            } else {
                lblItemTotal.setText("0đ");
            }
        } catch (NumberFormatException e) {
            lblItemTotal.setText("0đ");
        }
    }
    
    private void setupCartTable() {
        colBookId.setCellValueFactory(new PropertyValueFactory<>("bookId"));
        colBookName.setCellValueFactory(new PropertyValueFactory<>("bookName"));
        colQuantity.setCellValueFactory(new PropertyValueFactory<>("quantity"));
        colPrice.setCellValueFactory(new PropertyValueFactory<>("price"));
        colTotal.setCellValueFactory(new PropertyValueFactory<>("total"));
        
        colPrice.setCellFactory(column -> new TableCell<CartItem, BigDecimal>() {
            @Override
            protected void updateItem(BigDecimal item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null) {
                    setText(null);
                } else {
                    setText(String.format("%,.0fđ", item));
                }
            }
        });
        
        colTotal.setCellFactory(column -> new TableCell<CartItem, BigDecimal>() {
            @Override
            protected void updateItem(BigDecimal item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null) {
                    setText(null);
                } else {
                    setText(String.format("%,.0fđ", item));
                }
            }
        });
        
        colAction.setCellFactory(param -> new TableCell<>() {
            private final Button deleteButton = new Button("Xóa");
            {
                deleteButton.setStyle("-fx-background-color: #e74c3c; -fx-text-fill: white; -fx-cursor: hand; -fx-background-radius: 5;");
                deleteButton.setOnAction(event -> {
                    CartItem item = getTableView().getItems().get(getIndex());
                    cartItems.remove(item);
                    updateTotalAmount();
                    System.out.println("Đã xóa: " + item.getBookName());
                    tblCart.refresh();
                });
            }
            @Override
            protected void updateItem(Void item, boolean empty) {
                super.updateItem(item, empty);
                if (empty) {
                    setGraphic(null);
                } else {
                    setGraphic(deleteButton);
                }
            }
        });
        
        tblCart.setItems(cartItems);
    }
    
    @FXML
    public void handleAddToCart(ActionEvent event) {
        System.out.println("=== BẮT ĐẦU THÊM VÀO GIỎ ===");
        
        if (cbBookId.getValue() == null) {
            showAlert("Lỗi", "Vui lòng chọn sách", Alert.AlertType.WARNING);
            return;
        }
        
        if (txtQuantity.getText().isEmpty()) {
            showAlert("Lỗi", "Vui lòng nhập số lượng", Alert.AlertType.WARNING);
            return;
        }
        
        try {
            Book book = cbBookId.getValue();
            int quantity = Integer.parseInt(txtQuantity.getText());
            
            if (quantity <= 0) {
                showAlert("Lỗi", "Số lượng phải lớn hơn 0", Alert.AlertType.WARNING);
                return;
            }
            
            if (quantity > book.getQuantity()) {
                showAlert("Lỗi", "Số lượng vượt quá tồn kho (" + book.getQuantity() + ")", Alert.AlertType.WARNING);
                return;
            }
            
            // Kiểm tra sách đã có trong giỏ chưa
            boolean found = false;
            for (CartItem item : cartItems) {
                if (item.getBookId() == book.getBookId()) {
                    int newQuantity = item.getQuantity() + quantity;
                    if (newQuantity > book.getQuantity()) {
                        showAlert("Lỗi", "Tổng số lượng vượt quá tồn kho (" + book.getQuantity() + ")", Alert.AlertType.WARNING);
                        return;
                    }
                    item.setQuantity(newQuantity);
                    found = true;
                    break;
                }
            }
            
            if (!found) {
                CartItem newItem = new CartItem(
                    book.getBookId(),
                    book.getBookName(),
                    quantity,
                    BigDecimal.valueOf(book.getPrice())
                );
                cartItems.add(newItem);
            }
            
            tblCart.refresh();
            
            System.out.println("ĐÃ THÊM VÀO GIỎ: " + book.getBookName() + " - SL: " + quantity);
            System.out.println("Số lượng item trong giỏ: " + cartItems.size());
            
            updateTotalAmount();
            
            cbBookId.setValue(null);
            txtQuantity.clear();
            lblPrice.setText("0đ");
            lblStock.setText("0");
            lblItemTotal.setText("0đ");
            
            showAlert("Thành công", "Đã thêm " + book.getBookName() + " vào giỏ hàng", Alert.AlertType.INFORMATION);
            
        } catch (NumberFormatException e) {
            showAlert("Lỗi", "Số lượng không hợp lệ", Alert.AlertType.ERROR);
        }
    }
    
    private void updateTotalAmount() {
        BigDecimal total = BigDecimal.ZERO;
        for (CartItem item : cartItems) {
            total = total.add(item.getTotal());
        }
        lblTotal.setText(String.format("%,.0fđ", total));
        System.out.println("Tổng tiền: " + total);
    }
    
    @FXML
    public void handleClearCart(ActionEvent event) {
        if (cartItems.isEmpty()) {
            showAlert("Thông báo", "Giỏ hàng đang trống", Alert.AlertType.INFORMATION);
            return;
        }
        
        Alert confirm = new Alert(Alert.AlertType.CONFIRMATION);
        confirm.setTitle("Xác nhận xóa");
        confirm.setHeaderText(null);
        confirm.setContentText("Bạn có chắc muốn xóa toàn bộ giỏ hàng?");
        
        if (confirm.showAndWait().get() == ButtonType.OK) {
            cartItems.clear();
            updateTotalAmount();
            tblCart.refresh();
            System.out.println("Đã xóa giỏ hàng");
        }
    }
    
    @FXML
    public void handleCheckout(ActionEvent event) {
        if (cartItems.isEmpty()) {
            showAlert("Lỗi", "Giỏ hàng trống", Alert.AlertType.WARNING);
            return;
        }
        
        if (cbCustomer.getValue() == null) {
            showAlert("Lỗi", "Vui lòng chọn khách hàng", Alert.AlertType.WARNING);
            return;
        }
        
        if (cbEmployee.getValue() == null) {
            showAlert("Lỗi", "Vui lòng chọn nhân viên", Alert.AlertType.WARNING);
            return;
        }
        
        try {
            int orderId = Integer.parseInt(txtOrderId.getText());
            int customerId = customerDAO.getIDByName(cbCustomer.getValue());
            int employeeId = employeeDAO.getIDByName(cbEmployee.getValue());
            
            BigDecimal total = BigDecimal.ZERO;
            for (CartItem item : cartItems) {
                total = total.add(item.getTotal());
            }
            
            Order order = new Order(orderId, customerId, employeeId, LocalDateTime.now(), total);
            
            if (orderDAO.insert(order)) {
                for (CartItem item : cartItems) {
                    OrderDetails detail = new OrderDetails(
                        0, orderId, item.getBookId(), 
                        item.getQuantity(), item.getPrice(), item.getTotal()
                    );
                    orderDetailsDAO.insert(detail);
                    
                    Book book = bookDAO.findById(item.getBookId());
                    book.setQuantity(book.getQuantity() - item.getQuantity());
                    bookDAO.update(book);
                    
                    System.out.println("Đã cập nhật tồn kho cho sách: " + item.getBookName());
                }
                
                showAlert("Thành công", "Thanh toán thành công!\nMã hóa đơn: " + orderId, Alert.AlertType.INFORMATION);
                
                cartItems.clear();
                updateTotalAmount();
                tblCart.refresh();
                generateNewOrderId();
                updateDateTime();
                loadOrderList();
                loadTotalRevenue();
                loadBookComboBox();
                
                System.out.println("Đã thanh toán xong. Tạo mã mới: " + (orderId + 1));
                
            } else {
                showAlert("Lỗi", "Không thể tạo hóa đơn", Alert.AlertType.ERROR);
            }
            
        } catch (Exception e) {
            e.printStackTrace();
            showAlert("Lỗi", "Có lỗi xảy ra: " + e.getMessage(), Alert.AlertType.ERROR);
        }
    }
    
    @FXML
    public void openAddCustomer(ActionEvent event) {
        try {
            FXMLLoader loader = new FXMLLoader(
                    getClass().getResource("/qlchs/fxml/customer.fxml")
            );
            Scene scene = new Scene(loader.load(), 1000, 700);
            Stage stage = new Stage();
            stage.setTitle("Thêm khách hàng mới");
            stage.setScene(scene);
            stage.showAndWait();
            loadCustomerComboBox();
        } catch (Exception e) {
            e.printStackTrace();
            showAlert("Lỗi", "Không thể mở form thêm khách hàng", Alert.AlertType.ERROR);
        }
    }
    
    // ========== TAB 2: QUẢN LÝ HÓA ĐƠN ==========
    
    private void setupOrderTable() {
        colOrderId.setCellValueFactory(new PropertyValueFactory<>("orderId"));
        colCustomerName.setCellValueFactory(new PropertyValueFactory<>("customerName"));
        colEmployeeName.setCellValueFactory(new PropertyValueFactory<>("employerName"));
        colOrderDate.setCellValueFactory(new PropertyValueFactory<>("orderTime"));
        colTotalAmount.setCellValueFactory(new PropertyValueFactory<>("total"));
        
        colOrderDate.setCellFactory(column -> new TableCell<OrderView, LocalDateTime>() {
            private final DateTimeFormatter formatter = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");
            @Override
            protected void updateItem(LocalDateTime item, boolean empty) {
                super.updateItem(item, empty);
                setText(empty || item == null ? null : formatter.format(item));
            }
        });
        
        colTotalAmount.setCellFactory(column -> new TableCell<OrderView, BigDecimal>() {
            @Override
            protected void updateItem(BigDecimal item, boolean empty) {
                super.updateItem(item, empty);
                setText(empty || item == null ? null : String.format("%,.0fđ", item));
            }
        });
        
        tblOrders.getSelectionModel().selectedItemProperty().addListener(
                (obs, oldSelection, newSelection) -> {
                    if (newSelection != null) {
                        showOrderDetails(newSelection);
                    }
                }
        );
    }
    
    private void setupOrderDetailsTable() {
        colDetailBookId.setCellValueFactory(new PropertyValueFactory<>("bookId"));
        colDetailBookName.setCellValueFactory(cellData -> {
            Book book = bookDAO.findById(cellData.getValue().getBookId());
            return new javafx.beans.property.SimpleStringProperty(
                book != null ? book.getBookName() : "Không xác định"
            );
        });
        colDetailQuantity.setCellValueFactory(new PropertyValueFactory<>("quantity"));
        colDetailPrice.setCellValueFactory(new PropertyValueFactory<>("unitPrice"));
        colDetailTotal.setCellValueFactory(new PropertyValueFactory<>("totalPrice"));
        
        colDetailPrice.setCellFactory(column -> new TableCell<OrderDetails, BigDecimal>() {
            @Override
            protected void updateItem(BigDecimal item, boolean empty) {
                super.updateItem(item, empty);
                setText(empty || item == null ? null : String.format("%,.0fđ", item));
            }
        });
        
        colDetailTotal.setCellFactory(column -> new TableCell<OrderDetails, BigDecimal>() {
            @Override
            protected void updateItem(BigDecimal item, boolean empty) {
                super.updateItem(item, empty);
                setText(empty || item == null ? null : String.format("%,.0fđ", item));
            }
        });
    }
    
    private void loadOrderList() {
        tblOrders.setItems(FXCollections.observableArrayList(orderDAO.getAllOrderViews()));
    }
    
    private void loadTotalRevenue() {
        lblTotalRevenue.setText(String.format("%,.0fđ", orderDAO.getTotalRevenue()));
    }
    
    private void showOrderDetails(OrderView order) {
        lblDetailOrderId.setText(String.valueOf(order.getOrderId()));
        lblDetailCustomer.setText(order.getCustomerName());
        lblDetailDate.setText(order.getOrderTime().format(DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm")));
        tblOrderDetails.setItems(FXCollections.observableArrayList(
            orderDetailsDAO.getByOrderId(order.getOrderId())
        ));
    }
    
    @FXML
    public void handleSearchOrder(ActionEvent event) {
        String searchText = txtSearchOrder.getText().trim();
        if (searchText.isEmpty()) {
            loadOrderList();
            return;
        }
        
        try {
            int id = Integer.parseInt(searchText);
            OrderView order = orderDAO.findOrderViewById(id);
            if (order != null) {
                tblOrders.setItems(FXCollections.observableArrayList(order));
            } else {
                showAlert("Thông báo", "Không tìm thấy hóa đơn", Alert.AlertType.INFORMATION);
            }
        } catch (NumberFormatException e) {
            showAlert("Lỗi", "Mã hóa đơn phải là số", Alert.AlertType.WARNING);
        }
    }
    
    @FXML
    public void handleRefresh(ActionEvent event) {
        loadOrderList();
        txtSearchOrder.clear();
    }
    
    @FXML
    public void handleDeleteOrder(ActionEvent event) {
        OrderView selected = tblOrders.getSelectionModel().getSelectedItem();
        if (selected == null) {
            showAlert("Lỗi", "Vui lòng chọn hóa đơn cần xóa", Alert.AlertType.WARNING);
            return;
        }
        
        Alert confirm = new Alert(Alert.AlertType.CONFIRMATION);
        confirm.setTitle("Xác nhận xóa");
        confirm.setHeaderText(null);
        confirm.setContentText("Bạn có chắc muốn xóa hóa đơn này?\nMã HĐ: " + selected.getOrderId());
        
        if (confirm.showAndWait().get() == ButtonType.OK) {
            if (orderDAO.delete(selected.getOrderId())) {
                showAlert("Thành công", "Xóa hóa đơn thành công", Alert.AlertType.INFORMATION);
                loadOrderList();
                loadTotalRevenue();
                tblOrderDetails.getItems().clear();
                lblDetailOrderId.setText("-");
                lblDetailCustomer.setText("-");
                lblDetailDate.setText("-");
            } else {
                showAlert("Lỗi", "Không thể xóa hóa đơn", Alert.AlertType.ERROR);
            }
        }
    }
    
    @FXML
    public void backToMain(ActionEvent event) {
        try {
            FXMLLoader loader = new FXMLLoader(
                    getClass().getResource("/qlchs.fxml/main.fxml")
            );
            Scene scene = new Scene(loader.load(), 1000, 700);
            Stage stage = (Stage) ((Node) event.getSource()).getScene().getWindow();
            stage.setTitle("Quản lý cửa hàng sách");
            stage.setScene(scene);
            stage.centerOnScreen();
            stage.show();
        } catch (Exception e) {
            e.printStackTrace();
            showAlert("Lỗi", "Không thể quay lại: " + e.getMessage(), Alert.AlertType.ERROR);
        }
    }
    
    private void showAlert(String title, String content, Alert.AlertType type) {
        Alert alert = new Alert(type);
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.setContentText(content);
        alert.showAndWait();
    }
}