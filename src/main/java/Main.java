import config.DatabaseInitializer;
import ui.LoginFrame;

import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import java.sql.SQLException;

public class Main {

    public static void main(String[] args) {
        try {
            UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
        } catch (Exception ignored) {
            // fall back to the default look and feel
        }

        SwingUtilities.invokeLater(() -> {
            try {
                DatabaseInitializer.init();          // creates tables + default admin on first run
            } catch (SQLException e) {
                JOptionPane.showMessageDialog(null,
                        "Cannot connect to the MySQL database:\n" + e.getMessage()
                                + "\n\nCheck that MySQL is running and that DB_USER / DB_PASSWORD\n"
                                + "(or config.properties) are correct.",
                        "Database error", JOptionPane.ERROR_MESSAGE);
                System.exit(1);
                return;
            }
            new LoginFrame().setVisible(true);
        });
    }
}
