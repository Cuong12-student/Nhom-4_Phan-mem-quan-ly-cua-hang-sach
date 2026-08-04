/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package qlchs.controller;

import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.scene.control.Label;
import javafx.stage.Stage;
import qlchs.dao.BookDAO;
import qlchs.dao.CustomerDAO;
import qlchs.dao.EmployeeDAO;
import qlchs.dao.OrderDAO;

public class StatisticsController {
    
    @FXML private Label lblTotalBooks;
    @FXML private Label lblTotalCustomers;
    @FXML private Label lblTotalOrders;
    @FXML private Label lblTotalRevenue;
    @FXML private Label lblTotalEmployees;
    
    @FXML
    public void initialize() {
        loadStatistics();
    }
    
    private void loadStatistics() {
        try {
            BookDAO bookDAO = new BookDAO();
            CustomerDAO customerDAO = new CustomerDAO();
            OrderDAO orderDAO = new OrderDAO();
            EmployeeDAO employeeDAO = new EmployeeDAO();
            
            lblTotalBooks.setText(String.valueOf(bookDAO.getAll().size()));
            lblTotalCustomers.setText(String.valueOf(customerDAO.getAll().size()));
            lblTotalOrders.setText(String.valueOf(orderDAO.getAllOrderViews().size()));
            lblTotalRevenue.setText(String.format("%,.0fđ", orderDAO.getTotalRevenue()));
            lblTotalEmployees.setText(String.valueOf(employeeDAO.getAll().size()));
        } catch (Exception e) {
            e.printStackTrace();
        }
    }
    
    // ========== QUAY LẠI MENU CHÍNH ==========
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