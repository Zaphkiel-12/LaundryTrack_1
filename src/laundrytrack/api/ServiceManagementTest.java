
package laundrytrack.api;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import javax.swing.*;
import java.awt.*;

public class ServiceManagementTest {

    public static void main(String[] args) {

        JTextField emailField = new JTextField();
        JPasswordField passwordField = new JPasswordField();

        JPanel panel = new JPanel(new GridLayout(2, 2, 8, 8));

        panel.add(new JLabel("Admin Email:"));
        panel.add(emailField);

        panel.add(new JLabel("Admin Password:"));
        panel.add(passwordField);

        int option = JOptionPane.showConfirmDialog(
                null,
                panel,
                "LaundryTrack Service Management",
                JOptionPane.OK_CANCEL_OPTION
        );

        if (option != JOptionPane.OK_OPTION) {
            return;
        }

        String email = emailField.getText().trim();
        String password =
                new String(passwordField.getPassword());

        if (email.isEmpty() || password.isEmpty()) {
            JOptionPane.showMessageDialog(
                    null,
                    "Please enter your admin credentials."
            );
            return;
        }

        new SwingWorker<String, Void>() {

            @Override
            protected String doInBackground() throws Exception {

                // ADMIN LOGIN
                JsonObject user = ApiClient.login(
                        email,
                        password
                );

                // GET SERVICES FROM API
                JsonObject response = ApiClient
                        .get("/services")
                        .getAsJsonObject();

                JsonArray services =
                        response.getAsJsonArray("data");

                StringBuilder result = new StringBuilder();

                result.append("SERVICE MANAGEMENT\n");
                result.append("========================\n\n");

                result.append("Logged in as: ")
                        .append(user.get("full_name").getAsString())
                        .append("\n\n");

                for (JsonElement element : services) {

                    JsonObject service = element.getAsJsonObject();

                    result.append("Service ID: ")
                            .append(service.get("id").getAsString())
                            .append("\n");

                    result.append("Name: ")
                            .append(service.get("name").getAsString())
                            .append("\n");

                    result.append("Unit: ")
                            .append(service.get("unit").getAsString())
                            .append("\n");

                    result.append("Price: PHP ")
                            .append(service.get("price").getAsString())
                            .append("\n");

                    result.append("Active: ")
                            .append(service.get("is_active").getAsBoolean())
                            .append("\n");

                    result.append("------------------------\n");
                }

                result.append("\nTotal Services: ")
                        .append(services.size());

                return result.toString();
            }

            @Override
            protected void done() {

                try {
                    JOptionPane.showMessageDialog(
                            null,
                            get(),
                            "LaundryTrack Services",
                            JOptionPane.INFORMATION_MESSAGE
                    );

                } catch (Exception e) {

                    JOptionPane.showMessageDialog(
                            null,
                            "API ERROR:\n" + e.getMessage(),
                            "Connection Error",
                            JOptionPane.ERROR_MESSAGE
                    );

                } finally {
                    ApiClient.logout();
                }
            }

        }.execute();
    }
}
