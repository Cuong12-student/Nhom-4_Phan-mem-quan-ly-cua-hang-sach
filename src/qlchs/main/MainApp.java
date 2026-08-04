/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package qlchs.main;

import javafx.application.Application;
import javafx.fxml.FXMLLoader;
import javafx.scene.Scene;
import javafx.stage.Stage;

public class MainApp extends Application {

    @Override
    public void start(Stage stage) throws Exception {
        try {
            FXMLLoader loader = new FXMLLoader(
                    MainApp.class.getResource("/qlchs.fxml/login.fxml")
            );

            Scene scene = new Scene(loader.load(), 1180, 700);
            
            stage.setScene(scene);
            stage.setTitle("Creative Book - Đăng nhập");
            stage.setMinWidth(980);
            stage.setMinHeight(620);
            stage.setResizable(true);
            stage.centerOnScreen();
            stage.show();
            
        } catch (Exception e) {
            e.printStackTrace();
            System.err.println("Không thể khởi động ứng dụng: " + e.getMessage());
        }
    }

    public static void main(String[] args) {
        launch(args);
    }
}
