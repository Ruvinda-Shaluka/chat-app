module lk.ijse.chatapp {
    requires javafx.controls;
    requires javafx.fxml;
    requires javafx.graphics;
    requires java.desktop;


    opens lk.ijse.chatapp to javafx.fxml;
    exports lk.ijse.chatapp;
    exports lk.ijse.chatapp.controller;
    opens lk.ijse.chatapp.controller to javafx.fxml;
}