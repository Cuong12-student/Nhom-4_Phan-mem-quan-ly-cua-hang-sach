/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/module-info.java to edit this template
 */

module QuanLyCuaHangSach {
    requires javafx.base;
    requires javafx.controls;
    requires javafx.fxml;
    requires javafx.graphics;
    requires javafx.media;
    requires java.sql;
    
    // QUAN TRỌNG: Mở package controller cho JavaFX
    opens qlchs.controller to javafx.base, javafx.fxml;
    opens qlchs.model to javafx.base;
    
    exports qlchs.main;
    exports qlchs.controller;
    exports qlchs.model;
}
