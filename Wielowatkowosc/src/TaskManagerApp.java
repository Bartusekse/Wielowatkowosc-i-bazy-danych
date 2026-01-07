import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.sql.*;
import java.util.ArrayList;
import java.util.List;

public class TaskManagerApp extends JFrame {
    private JTable taskTable;
    private DefaultTableModel tableModel;
    private JLabel statusLabel;
    private JButton loadButton, addButton;
    private JProgressBar progressBar;

    private final String DB_URL = "jdbc:sqlite:tasks.db";

    public TaskManagerApp() {
        setTitle("Menedżer Zadań - Swing Multithreading");
        setSize(600, 400);
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setLayout(new BorderLayout());

        // 1. Inicjalizacja bazy danych
        initDatabase();

        // 2. Tworzenie GUI
        tableModel = new DefaultTableModel(new String[]{"ID", "Tytuł", "Opis", "Gotowe"}, 0);
        taskTable = new JTable(tableModel);
        statusLabel = new JLabel("Gotowy");
        progressBar = new JProgressBar();
        progressBar.setIndeterminate(true);
        progressBar.setVisible(false);

        loadButton = new JButton("Wczytaj Zadania");
        addButton = new JButton("Dodaj Zadanie");

        // Panel przycisków
        JPanel buttonPanel = new JPanel();
        buttonPanel.add(loadButton);
        buttonPanel.add(addButton);

        // Panel dolny (Status i Progress)
        JPanel bottomPanel = new JPanel(new BorderLayout());
        bottomPanel.add(statusLabel, BorderLayout.WEST);
        bottomPanel.add(progressBar, BorderLayout.EAST);

        add(new JScrollPane(taskTable), BorderLayout.CENTER);
        add(buttonPanel, BorderLayout.NORTH);
        add(bottomPanel, BorderLayout.SOUTH);

        // 3. Obsługa Zdarzeń
        loadButton.addActionListener(e -> startLoadingTasks());
        addButton.addActionListener(e -> startAddingTask());
    }

    // --- LOGIKA ASYNCHRONICZNA ---

    private void startLoadingTasks() {
        // Przygotowanie GUI w wątku EDT
        loadButton.setEnabled(false);
        statusLabel.setText("Ładowanie danych... Proszę czekać.");
        progressBar.setVisible(true);
        tableModel.setRowCount(0);

        // Tworzenie Workera
        SwingWorker<List<Task>, Void> worker = new SwingWorker<>() {
            @Override
            protected List<Task> doInBackground() throws Exception {
                Thread.sleep(4000); // Sztuczne opóźnienie (wymaganie projektu)
                List<Task> tasks = new ArrayList<>();

                try (Connection conn = DriverManager.getConnection(DB_URL);
                     Statement stmt = conn.createStatement();
                     ResultSet rs = stmt.executeQuery("SELECT * FROM tasks")) {

                    while (rs.next()) {
                        tasks.add(new Task(
                                rs.getInt("id"),
                                rs.getString("title"),
                                rs.getString("description"),
                                rs.getBoolean("is_done")
                        ));
                    }
                }
                return tasks;
            }

            @Override
            protected void done() {
                try {
                    List<Task> tasks = get();
                    for (Task t : tasks) {
                        tableModel.addRow(new Object[]{t.getId(), t.getTitle(), t.getDescription(), t.isDone()});
                    }
                    statusLabel.setText("Gotowe. Wczytano " + tasks.size() + " zadań.");
                } catch (Exception ex) {
                    statusLabel.setText("Błąd: " + ex.getMessage());
                } finally {
                    loadButton.setEnabled(true);
                    progressBar.setVisible(false);
                }
            }
        };
        worker.execute();
    }

    private void startAddingTask() {
        String title = JOptionPane.showInputDialog(this, "Podaj tytuł zadania:");
        if (title == null || title.isEmpty()) return;

        statusLabel.setText("Dodawanie zadania...");

        SwingWorker<Boolean, Void> addWorker = new SwingWorker<>() {
            @Override
            protected Boolean doInBackground() throws Exception {
                String sql = "INSERT INTO tasks(title, description, is_done) VALUES(?, ?, ?)";
                try (Connection conn = DriverManager.getConnection(DB_URL);
                     PreparedStatement pstmt = conn.prepareStatement(sql)) {
                    pstmt.setString(1, title);
                    pstmt.setString(2, "Opis zadania...");
                    pstmt.setBoolean(3, false);
                    pstmt.executeUpdate();
                    return true;
                }
            }

            @Override
            protected void done() {
                statusLabel.setText("Zadanie dodane!");
                startLoadingTasks(); // Automatyczne odświeżenie tabeli
            }
        };
        addWorker.execute();
    }

    private void initDatabase() {
        try (Connection conn = DriverManager.getConnection(DB_URL);
             Statement stmt = conn.createStatement()) {
            stmt.execute("CREATE TABLE IF NOT EXISTS tasks (" +
                    "id INTEGER PRIMARY KEY AUTOINCREMENT, " +
                    "title TEXT NOT NULL, " +
                    "description TEXT, " +
                    "is_done BOOLEAN NOT NULL)");
        } catch (SQLException e) {
            e.printStackTrace();
        }
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> new TaskManagerApp().setVisible(true));
    }
}