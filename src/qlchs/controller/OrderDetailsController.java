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
import qlchs.dao.OrderDAO;
import qlchs.dao.OrderDetailsDAO;
import qlchs.model.OrderDetails;

import java.math.BigDecimal;

public class OrderDetailsController {
    
    @FXML private TextField txtMaCTHD;
    @FXML private ComboBox<Integer> cbOrder;
    @FXML private ComboBox<Integer> cbBook;
    @FXML private TextField txtSL;
    @FXML private Label lblprice;
    @FXML private Label lbltotal;
    @FXML private TextField SearchT;
    @FXML private Label lblTongSoLuong;
    @FXML private Label lblTongDoanhThu;
    @FXML private TableView<OrderDetails> KHTable;
    @FXML private TableColumn<OrderDetails, Integer> colMaCTHD;
    @FXML private TableColumn<OrderDetails, Integer> colMaHD;
    @FXML private TableColumn<OrderDetails, Integer> colMaSach;
    @FXML private TableColumn<OrderDetails, Integer> colSL;
    @FXML private TableColumn<OrderDetails, BigDecimal> colprice;
    @FXML private TableColumn<OrderDetails, BigDecimal> coltotal;
    
    private OrderDetailsDAO dao = new OrderDetailsDAO();
    private OrderDAO orderDAO = new OrderDAO();
    private BookDAO bookDAO = new BookDAO();
    private ObservableList<OrderDetails> detailsList = FXCollections.observableArrayList();
    
    @FXML
    public void initialize() {
        colMaCTHD.setCellValueFactory(new PropertyValueFactory<>("detailId"));
        colMaHD.setCellValueFactory(new PropertyValueFactory<>("orderId"));
        colMaSach.setCellValueFactory(new PropertyValueFactory<>("bookId"));
        colSL.setCellValueFactory(new PropertyValueFactory<>("quantity"));
        colprice.setCellValueFactory(new PropertyValueFactory<>("unitPrice"));
        coltotal.setCellValueFactory(new PropertyValueFactory<>("totalPrice"));
        
        loadComboBoxData();
        loadTableData();
        updateStatistics();
        
        cbBook.valueProperty().addListener((obs, oldVal, newVal) -> {
            if (newVal != null) updatePriceFromBook(newVal);
        });
        
        txtSL.textProperty().addListener((obs, oldVal, newVal) -> calculateTotal());
        
        KHTable.getSelectionModel().selectedItemProperty().addListener(
                (obs, oldSelection, newSelection) -> {
                    if (newSelection != null) fillForm(newSelection);
                }
        );
    }
    
    private void loadComboBoxData() {
        cbOrder.setItems(FXCollections.observableArrayList(orderDAO.getAllOrderIDs()));
        cbBook.setItems(FXCollections.observableArrayList(bookDAO.getAllBookID()));
    }
    
    private void loadTableData() {
        detailsList.clear();
        detailsList.addAll(dao.getAll());
        KHTable.setItems(detailsList);
    }
    
    private void fillForm(OrderDetails detail) {
        txtMaCTHD.setText(String.valueOf(detail.getDetailId()));
        cbOrder.setValue(detail.getOrderId());
        cbBook.setValue(detail.getBookId());
        txtSL.setText(String.valueOf(detail.getQuantity()));
        lblprice.setText(detail.getUnitPrice().toString());
        lbltotal.setText(detail.getTotalPrice().toString());
    }
    
    private void clearForm() {
        txtMaCTHD.clear();
        cbOrder.setValue(null);
        cbBook.setValue(null);
        txtSL.clear();
        lblprice.setText("0");
        lbltotal.setText("0");
        SearchT.clear();
        KHTable.getSelectionModel().clearSelection();
    }
    
    private void updatePriceFromBook(int bookId) {
        lblprice.setText(String.valueOf(bookDAO.getPriceById(bookId)));
        calculateTotal();
    }
    
    private void calculateTotal() {
        try {
            if (!txtSL.getText().isEmpty() && !lblprice.getText().equals("0")) {
                int quantity = Integer.parseInt(txtSL.getText());
                BigDecimal total = new BigDecimal(lblprice.getText()).multiply(BigDecimal.valueOf(quantity));
                lbltotal.setText(total.toString());
            }
        } catch (NumberFormatException e) {
            lbltotal.setText("0");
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
            stage.show();
        } catch (Exception e) {
            e.printStackTrace();
            showAlert("Lỗi", "Không thể quay lại: " + e.getMessage(), Alert.AlertType.ERROR);
        }
    }
    
    @FXML
    public void handleThem(ActionEvent event) {
        if (!validateInput()) return;
        
        try {
            OrderDetails detail = new OrderDetails(
                Integer.parseInt(txtMaCTHD.getText()),
                cbOrder.getValue(),
                cbBook.getValue(),
                Integer.parseInt(txtSL.getText()),
                new BigDecimal(lblprice.getText())
            );
            
            if (dao.insert(detail)) {
                showAlert("Thành công", "Thêm chi tiết thành công", Alert.AlertType.INFORMATION);
                clearForm();
                loadTableData();
                updateStatistics();
            }
        } catch (Exception e) {
            showAlert("Lỗi", "Thêm chi tiết thất bại", Alert.AlertType.ERROR);
        }
    }
    
    @FXML
    public void handleXoa(ActionEvent event) {
        if (txtMaCTHD.getText().isEmpty()) {
            showAlert("Lỗi", "Chọn chi tiết cần xóa", Alert.AlertType.WARNING);
            return;
        }
        
        if (dao.delete(Integer.parseInt(txtMaCTHD.getText()))) {
            showAlert("Thành công", "Xóa chi tiết thành công", Alert.AlertType.INFORMATION);
            clearForm();
            loadTableData();
            updateStatistics();
        }
    }
    
    @FXML
    public void handleSua(ActionEvent event) {
        if (!validateInput()) return;
        
        try {
            OrderDetails detail = new OrderDetails(
                Integer.parseInt(txtMaCTHD.getText()),
                cbOrder.getValue(),
                cbBook.getValue(),
                Integer.parseInt(txtSL.getText()),
                new BigDecimal(lblprice.getText()),
                new BigDecimal(lbltotal.getText())
            );
            
            if (dao.update(detail)) {
                showAlert("Thành công", "Sửa chi tiết thành công", Alert.AlertType.INFORMATION);
                clearForm();
                loadTableData();
                updateStatistics();
            }
        } catch (Exception e) {
            showAlert("Lỗi", "Sửa chi tiết thất bại", Alert.AlertType.ERROR);
        }
    }
    
    @FXML
    public void handleTK(ActionEvent event) {
        if (SearchT.getText().isEmpty()) {
            loadTableData();
            return;
        }
        
        OrderDetails detail = dao.findById(Integer.parseInt(SearchT.getText()));
        if (detail != null) {
            ObservableList<OrderDetails> result = FXCollections.observableArrayList();
            result.add(detail);
            KHTable.setItems(result);
            fillForm(detail);
        } else {
            showAlert("Thông báo", "Không tìm thấy chi tiết", Alert.AlertType.INFORMATION);
        }
    }
    
    @FXML
    public void handleClear(ActionEvent event) {
        clearForm();
    }
    
    private void updateStatistics() {
        lblTongDoanhThu.setText(dao.getTotalRevenue().toString());
        int total = detailsList.stream().mapToInt(OrderDetails::getQuantity).sum();
        lblTongSoLuong.setText(String.valueOf(total));
    }
    
    private boolean validateInput() {
        if (txtMaCTHD.getText().isEmpty() || cbOrder.getValue() == null ||
            cbBook.getValue() == null || txtSL.getText().isEmpty()) {
            showAlert("Lỗi", "Vui lòng nhập đầy đủ thông tin", Alert.AlertType.WARNING);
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