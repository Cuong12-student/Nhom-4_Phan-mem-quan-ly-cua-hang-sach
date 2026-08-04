package qlchs.controller;

import javafx.event.ActionEvent;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;
import qlchs.main.MainApp; 
import qlchs.session.AppSession;

public class MainController {
    
    @FXML private StackPane contentArea; 
    @FXML private VBox dashboardContent; 
    
    @FXML
    public void initialize() {
    }
    
    @FXML
    public void openDashboard(ActionEvent event) {
        updateActiveButton((Button) event.getSource());
        contentArea.getChildren().setAll(dashboardContent);
    }
    
    @FXML
    public void openBook(ActionEvent event) {
        loadCenterContent(event, "book.fxml");
    }
    
    @FXML
    public void openCustomer(ActionEvent event) {
        loadCenterContent(event, "customer.fxml");
    }
    
    @FXML
    public void openOrder(ActionEvent event) {
        loadCenterContent(event, "order.fxml");
    }
    
    @FXML
    public void openEmployee(ActionEvent event) {
        loadCenterContent(event, "employee.fxml");
    }
    
    @FXML
    public void openStatistics(ActionEvent event) {
        loadCenterContent(event, "statistic.fxml");
    }
    
    private void loadCenterContent(ActionEvent event, String fxmlFileName) {
        try {
            updateActiveButton((Button) event.getSource());
            FXMLLoader loader = new FXMLLoader(MainApp.class.getResource("/qlchs.fxml/" + fxmlFileName));
            Node centerContent = loader.load();
            contentArea.getChildren().setAll(centerContent);
        } catch (Exception e) {
            e.printStackTrace();
            showAlert("Lỗi Giao Diện", "Không thể mở tính năng này. File: " + fxmlFileName, Alert.AlertType.ERROR);
        }
    }

    private void updateActiveButton(Button activeBtn) {
        try {
            BorderPane mainPane = (BorderPane) activeBtn.getScene().getRoot();
            VBox sidebar = (VBox) mainPane.getLeft(); 
            for (Node node : sidebar.getChildren()) {
                if (node instanceof Button) {
                    Button btn = (Button) node;
                    btn.setStyle("-fx-background-color: transparent; -fx-background-radius: 8; -fx-cursor: hand; -fx-alignment: CENTER_LEFT; -fx-text-fill: #b2b7c6; -fx-font-size: 13px; -fx-padding: 0 0 0 20;");
                }
            }
            activeBtn.setStyle("-fx-background-color: #00bcd4; -fx-background-radius: 8; -fx-cursor: hand; -fx-alignment: CENTER_LEFT; -fx-text-fill: white; -fx-font-weight: bold; -fx-font-size: 13px; -fx-padding: 0 0 0 20;");
        } catch (Exception e) {}
    }

    @FXML
    public void handleLogout(ActionEvent event) {
        try {
            AdminController.loggedInCustomerUser = "";
            AdminController.loggedInEmployeeUser = "";
            AdminController.loggedInEmployeeId = -1;
            AdminController.loggedInEmployeeName = "";
            AdminController.loggedInEmployeeRole = "";
            AppSession.reset();
            FXMLLoader loader = new FXMLLoader(MainApp.class.getResource("/qlchs.fxml/login.fxml"));
            Scene scene = new Scene(loader.load(), 1180, 700);
            Stage stage = (Stage) ((Node) event.getSource()).getScene().getWindow();
            stage.setTitle("Creative Book - Đăng nhập");
            stage.setMaximized(false);
            stage.setMinWidth(980);
            stage.setMinHeight(620);
            stage.setWidth(1180);
            stage.setHeight(700);
            stage.setResizable(true);
            stage.setScene(scene);
            stage.centerOnScreen();
            stage.show();
        } catch (Exception e) {
            e.printStackTrace();
            showAlert("Lỗi", "Không thể đăng xuất: " + e.getMessage(), Alert.AlertType.ERROR);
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
