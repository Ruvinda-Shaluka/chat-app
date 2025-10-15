package lk.ijse.chatapp.controller;

import javafx.application.Platform;
import javafx.fxml.Initializable;
import javafx.geometry.Pos;
import javafx.scene.control.*;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser;
import javafx.stage.Stage;
import javafx.stage.Window;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.*;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.URL;
import java.util.ResourceBundle;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

public class ServerController implements Initializable {
    public ImageView pfp;
    public ScrollPane scrollPane;
    public TextField msgInput;
    public ImageView sendBtn;
    public VBox chatDisplay;
    public ImageView imageUpload;

    private Socket socket;
    private DataOutputStream dOS;
    private DataInputStream dIS;
    private volatile long lastReceivedTime = System.currentTimeMillis();
    private ScheduledExecutorService scheduler = Executors.newSingleThreadScheduledExecutor();

    @Override
    public void initialize(URL url, ResourceBundle resourceBundle) {
        new Thread(() -> {
            try (ServerSocket serverSocket = new ServerSocket(3000)) {
                System.out.println("Server started. Waiting for client...");
                socket = serverSocket.accept();
                System.out.println("Client connected.");

                dOS = new DataOutputStream(socket.getOutputStream());
                dIS = new DataInputStream(socket.getInputStream());

                // Auto disconnect if inactive for 20 seconds
                scheduler.scheduleAtFixedRate(() -> {
                    if (System.currentTimeMillis() - lastReceivedTime > 20_000) {
                        try {
                            socket.close();
                            System.out.println("Connection closed due to inactivity.");
                            Platform.runLater(() -> {
                                Alert alert = new Alert(Alert.AlertType.CONFIRMATION, "Connection closed due to inactivity. Do you want to close the app?");
                                alert.showAndWait().ifPresent(response -> {
                                    if (response == ButtonType.OK) {
                                        for (Window window : Stage.getWindows()) {
                                            if (window instanceof Stage) {
                                                ((Stage) window).close();
                                            }
                                        }
                                    }
                                });
                            });
                        } catch (IOException ignored) {}
                        scheduler.shutdown();
                    }
                }, 1, 1, TimeUnit.SECONDS);

                // Message listener loop
                while (!socket.isClosed()) {
                    try {
                        String type = dIS.readUTF();
                        lastReceivedTime = System.currentTimeMillis();

                        if (type.equals("TEXT")) {
                            String message = dIS.readUTF();
                            Platform.runLater(() -> displayMsg(message, "client"));
                        } else if (type.equals("IMAGE")) {
                            int size = dIS.readInt();
                            byte[] imageBytes = new byte[size];
                            dIS.readFully(imageBytes);

                            InputStream in = new ByteArrayInputStream(imageBytes);
                            Image image = new Image(in);
                            Platform.runLater(() -> displayImage(image, "client"));
                        }
                    } catch (IOException e) {
                        break;
                    }
                }
            } catch (IOException e) {
                e.printStackTrace();
            }
        }).start();
    }

    public void sendMsg(MouseEvent mouseEvent) {
        try {
            String message = msgInput.getText();
            dOS.writeUTF("TEXT");
            dOS.writeUTF(message);
            dOS.flush();
            displayMsg(message, "server");
            msgInput.clear();
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    private void displayMsg(String inputMsg, String sender) {
        HBox bubble = new HBox();
        Label msg = new Label(inputMsg);
        msg.setWrapText(true);
        msg.setStyle("-fx-background-color: #4a90e2; -fx-text-fill: white; -fx-padding: 8 12; -fx-background-radius: 15;");
        bubble.getChildren().add(msg);
        bubble.setAlignment(sender.equalsIgnoreCase("client") ? Pos.BASELINE_LEFT : Pos.BASELINE_RIGHT);
        chatDisplay.getChildren().add(bubble);
    }

    private void displayImage(Image image, String sender) {
        HBox bubble = new HBox();
        ImageView imgView = new ImageView(image);
        imgView.setFitWidth(200);
        imgView.setPreserveRatio(true);
        bubble.getChildren().add(imgView);
        bubble.setAlignment(sender.equalsIgnoreCase("client") ? Pos.BASELINE_LEFT : Pos.BASELINE_RIGHT);
        chatDisplay.getChildren().add(bubble);
    }

    public void imageUploadOnAction(MouseEvent mouseEvent) {
        FileChooser fileChooser = new FileChooser();
        fileChooser.setTitle("Select Image to Send");
        fileChooser.getExtensionFilters().addAll(
                new FileChooser.ExtensionFilter("Image Files", "*.png", "*.jpg", "*.jpeg", "*.gif")
        );

        File selectedFile = fileChooser.showOpenDialog(new Stage());
        if (selectedFile != null) {
            try {
                BufferedImage bufferedImage = ImageIO.read(selectedFile);
                ByteArrayOutputStream baos = new ByteArrayOutputStream();
                ImageIO.write(bufferedImage, "png", baos);
                byte[] imageBytes = baos.toByteArray();

                dOS.writeUTF("IMAGE");
                dOS.writeInt(imageBytes.length);
                dOS.write(imageBytes);
                dOS.flush();

                Image fxImage = new Image(new ByteArrayInputStream(imageBytes));
                displayImage(fxImage, "server");

            } catch (IOException e) {
                e.printStackTrace();
            }
        } else {
            new Alert(Alert.AlertType.INFORMATION, "No file selected.").show();
        }
    }
}
