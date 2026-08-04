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
import qlchs.model.Book;

public class BookController {
    
    @FXML private TextField IDSField;
    @FXML private TextField TSField;
    @FXML private TextField TGField;
    @FXML private TextField GiaField;
    @FXML private TextField SLField;
    @FXML private TextField SearchT;
    @FXML private TableView<Book> KHTable;
    @FXML private TableColumn<Book, Integer> MaSColumn;
    @FXML private TableColumn<Book, String> TenSColumn;
    @FXML private TableColumn<Book, String> TacGiaColumn;
    @FXML private TableColumn<Book, Double> GiaColumn;
    @FXML private TableColumn<Book, Integer> SLColumn;
    
    private BookDAO dao = new BookDAO();
    private ObservableList<Book> bookList = FXCollections.observableArrayList();
    
    @FXML
    public void initialize() {
        MaSColumn.setCellValueFactory(new PropertyValueFactory<>("bookId"));
        TenSColumn.setCellValueFactory(new PropertyValueFactory<>("bookName"));
        TacGiaColumn.setCellValueFactory(new PropertyValueFactory<>("author"));
        GiaColumn.setCellValueFactory(new PropertyValueFactory<>("price"));
        SLColumn.setCellValueFactory(new PropertyValueFactory<>("quantity"));
        
        loadTableData();
        
        generateNewBookId();
        
        KHTable.getSelectionModel().selectedItemProperty().addListener(
                (obs, oldSelection, newSelection) -> {
                    if (newSelection != null) {
                        fillForm(newSelection);
                    }
                }
        );
    }
    
    private void generateNewBookId() {
        int maxId = dao.getMaxBookId();
        IDSField.setText(String.valueOf(maxId + 1));
        IDSField.setEditable(false);
        IDSField.setStyle("-fx-background-color: #f0f0f0; -fx-font-weight: bold;");
    }
    
    private void loadTableData() {
        try {
            bookList.clear();
            bookList.addAll(dao.getAll());
            KHTable.setItems(bookList);
        } catch (Exception e) {
            e.printStackTrace();
            showAlert("Lỗi", "Không thể tải dữ liệu: " + e.getMessage(), Alert.AlertType.ERROR);
        }
    }
    
    private void fillForm(Book book) {
        if (book != null) {
            IDSField.setText(String.valueOf(book.getBookId()));
            TSField.setText(book.getBookName());
            TGField.setText(book.getAuthor());
            GiaField.setText(String.valueOf(book.getPrice()));
            SLField.setText(String.valueOf(book.getQuantity()));
        }
    }
    
    private void clearForm() {
        generateNewBookId();
        TSField.clear();
        TGField.clear();
        GiaField.clear();
        SLField.clear();
        SearchT.clear();
        KHTable.getSelectionModel().clearSelection();
    }
    
    @FXML
    public void handleTS(ActionEvent event) {
        if (!validateInput()) {
            return;
        }
        
        try {
            int id = Integer.parseInt(IDSField.getText().trim());
            String name = TSField.getText().trim();
            String author = TGField.getText().trim();
            double price = Double.parseDouble(GiaField.getText().trim());
            int quantity = Integer.parseInt(SLField.getText().trim());
            
            Book existingBook = dao.findById(id);
            if (existingBook != null) {
                showAlert("Lỗi", "Mã sách đã tồn tại", Alert.AlertType.WARNING);
                return;
            }
            
            // ĐÃ FIX: Nhồi thêm 2 giá trị mặc định cho Hạng thuê và Link đọc để khớp với cấu trúc 7 tham số
            Book book = new Book(id, name, author, price, quantity, 0.0, "Đang cập nhật link");
            
            if (dao.insert(book)) {
                showAlert("Thành công", "Thêm sách thành công", Alert.AlertType.INFORMATION);
                clearForm();
                loadTableData();
                generateNewBookId();
            } else {
                showAlert("Thất bại", "Thêm sách thất bại", Alert.AlertType.ERROR);
            }
            
        } catch (NumberFormatException e) {
            showAlert("Lỗi", "Dữ liệu nhập không hợp lệ", Alert.AlertType.ERROR);
        } catch (Exception e) {
            e.printStackTrace();
            showAlert("Lỗi", "Có lỗi xảy ra: " + e.getMessage(), Alert.AlertType.ERROR);
        }
    }
    
    @FXML
    public void handleXS(ActionEvent event) {
        if (IDSField.getText().trim().isEmpty()) {
            showAlert("Lỗi", "Vui lòng chọn sách cần xóa", Alert.AlertType.WARNING);
            return;
        }
        
        Alert confirm = new Alert(Alert.AlertType.CONFIRMATION);
        confirm.setTitle("Xác nhận xóa");
        confirm.setHeaderText(null);
        confirm.setContentText("Bạn có chắc chắn muốn xóa sách này?");
        
        if (confirm.showAndWait().get() == ButtonType.OK) {
            try {
                int id = Integer.parseInt(IDSField.getText().trim());
                
                if (dao.delete(id)) {
                    showAlert("Thành công", "Xóa sách thành công", Alert.AlertType.INFORMATION);
                    clearForm();
                    loadTableData();
                    generateNewBookId();
                } else {
                    showAlert("Thất bại", "Xóa sách thất bại", Alert.AlertType.ERROR);
                }
                
            } catch (NumberFormatException e) {
                showAlert("Lỗi", "Mã sách không hợp lệ", Alert.AlertType.ERROR);
            } catch (Exception e) {
                e.printStackTrace();
                showAlert("Lỗi", "Có lỗi xảy ra: " + e.getMessage(), Alert.AlertType.ERROR);
            }
        }
    }
    
    @FXML
    public void handleSS(ActionEvent event) {
        if (!validateInput()) {
            return;
        }
        
        try {
            int id = Integer.parseInt(IDSField.getText().trim());
            String name = TSField.getText().trim();
            String author = TGField.getText().trim();
            double price = Double.parseDouble(GiaField.getText().trim());
            int quantity = Integer.parseInt(SLField.getText().trim());
            
            // ĐÃ FIX: Truy xuất lại DB để nhấc cái Link và Giá thuê lên ghép vào, tránh việc update bị mất data
            Book existingBook = dao.findById(id);
            double rentPrice = (existingBook != null) ? existingBook.getRentPrice() : 0.0;
            String readLink = (existingBook != null) ? existingBook.getReadLink() : "Đang cập nhật link";
            
            Book book = new Book(id, name, author, price, quantity, rentPrice, readLink);
            
            if (dao.update(book)) {
                showAlert("Thành công", "Cập nhật sách thành công", Alert.AlertType.INFORMATION);
                clearForm();
                loadTableData();
                generateNewBookId();
            } else {
                showAlert("Thất bại", "Cập nhật sách thất bại", Alert.AlertType.ERROR);
            }
            
        } catch (NumberFormatException e) {
            showAlert("Lỗi", "Dữ liệu nhập không hợp lệ", Alert.AlertType.ERROR);
        } catch (Exception e) {
            e.printStackTrace();
            showAlert("Lỗi", "Có lỗi xảy ra: " + e.getMessage(), Alert.AlertType.ERROR);
        }
    }
    
    @FXML
    public void handleTKS(ActionEvent event) {
        String searchText = SearchT.getText().trim();
        
        if (searchText.isEmpty()) {
            loadTableData();
            return;
        }
        
        try {
            int id = Integer.parseInt(searchText);
            Book book = dao.findById(id);
            
            if (book != null) {
                ObservableList<Book> searchResult = FXCollections.observableArrayList();
                searchResult.add(book);
                KHTable.setItems(searchResult);
                fillForm(book);
                showAlert("Thông báo", "Đã tìm thấy sách", Alert.AlertType.INFORMATION);
            } else {
                showAlert("Thông báo", "Không tìm thấy sách", Alert.AlertType.WARNING);
                loadTableData();
            }
        } catch (NumberFormatException e) {
            showAlert("Lỗi", "Mã sách phải là số", Alert.AlertType.WARNING);
        } catch (Exception e) {
            e.printStackTrace();
            showAlert("Lỗi", "Có lỗi xảy ra khi tìm kiếm", Alert.AlertType.ERROR);
        }
    }
    
    @FXML
    public void handleClear(ActionEvent event) {
        clearForm();
    }
    
    @FXML
    public void openOrder(ActionEvent event) {
        try {
            FXMLLoader loader = new FXMLLoader(
                    getClass().getResource("/qlchs.fxml/order.fxml")
            );
            Scene scene = new Scene(loader.load(), 1200, 750);
            Stage stage = (Stage) ((Node) event.getSource()).getScene().getWindow();
            stage.setTitle("Quản lý hóa đơn & Bán hàng");
            stage.setScene(scene);
            stage.show();
        } catch (Exception e) {
            e.printStackTrace();
            showAlert("Lỗi", "Không thể mở giao diện hóa đơn", Alert.AlertType.ERROR);
        }
    }
    
    @FXML
    public void openOrderDetails(ActionEvent event) {
        try {
            FXMLLoader loader = new FXMLLoader(
                    getClass().getResource("/qlchs/fxml/orderDetails.fxml")
            );
            Scene scene = new Scene(loader.load(), 1200, 750);
            Stage stage = (Stage) ((Node) event.getSource()).getScene().getWindow();
            stage.setTitle("Chi tiết hóa đơn");
            stage.setScene(scene);
            stage.show();
        } catch (Exception e) {
            e.printStackTrace();
            showAlert("Lỗi", "Không thể mở giao diện chi tiết hóa đơn", Alert.AlertType.ERROR);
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
    
    private boolean validateInput() {
        if (IDSField.getText().trim().isEmpty()) {
            showAlert("Lỗi", "Mã sách không được để trống", Alert.AlertType.WARNING);
            return false;
        }
        
        if (TSField.getText().trim().isEmpty()) {
            showAlert("Lỗi", "Tên sách không được để trống", Alert.AlertType.WARNING);
            return false;
        }
        
        if (TGField.getText().trim().isEmpty()) {
            showAlert("Lỗi", "Tác giả không được để trống", Alert.AlertType.WARNING);
            return false;
        }
        
        if (GiaField.getText().trim().isEmpty()) {
            showAlert("Lỗi", "Giá không được để trống", Alert.AlertType.WARNING);
            return false;
        }
        
        if (SLField.getText().trim().isEmpty()) {
            showAlert("Lỗi", "Số lượng không được để trống", Alert.AlertType.WARNING);
            return false;
        }
        
        try {
            int id = Integer.parseInt(IDSField.getText().trim());
            if (id <= 0) {
                showAlert("Lỗi", "Mã sách phải là số dương", Alert.AlertType.WARNING);
                return false;
            }
        } catch (NumberFormatException e) {
            showAlert("Lỗi", "Mã sách phải là số", Alert.AlertType.WARNING);
            return false;
        }
        
        try {
            double price = Double.parseDouble(GiaField.getText().trim());
            if (price < 0) {
                showAlert("Lỗi", "Giá không được âm", Alert.AlertType.WARNING);
                return false;
            }
        } catch (NumberFormatException e) {
            showAlert("Lỗi", "Giá phải là số", Alert.AlertType.WARNING);
            return false;
        }
        
        try {
            int quantity = Integer.parseInt(SLField.getText().trim());
            if (quantity < 0) {
                showAlert("Lỗi", "Số lượng không được âm", Alert.AlertType.WARNING);
                return false;
            }
        } catch (NumberFormatException e) {
            showAlert("Lỗi", "Số lượng phải là số", Alert.AlertType.WARNING);
            return false;
        }
        
        return true;
    }
    
    private void showAlert(String title, String content, Alert.AlertType type) {
        Alert alert = new Alert(type);
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.setContentText(content);
        alert.showAndWait();
    }
}