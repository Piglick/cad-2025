
import javax.swing.*;
import java.awt.*;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;

public class TaskManagerForm extends JFrame {

    private JList<String> taskList;
    private DefaultListModel<String> taskListModel;
    private String authHeader;
    private final java.util.List<Long> taskIds = new java.util.ArrayList<>();
    private JComboBox<String> sortBox;

    private record TaskItem(
            Long id,
            String title,
            String description,
            String priority
    ) {
    }

    private final java.util.List<TaskItem> allTasks =
            new java.util.ArrayList<>();


    public TaskManagerForm(String authHeader) {
        this.authHeader = authHeader;

        setTitle("Task Manager");
        setSize(900, 450);
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setLocationRelativeTo(null);
        setLayout(new BorderLayout());
        JLabel titleLabel = new JLabel("Список задач", SwingConstants.CENTER);
        titleLabel.setFont(new Font("SansSerif", Font.BOLD, 22));
        add(titleLabel, BorderLayout.NORTH);

        // Список задач
        taskListModel = new DefaultListModel<>();
        taskList = new JList<>(taskListModel);
        taskList.setFont(new Font("SansSerif", Font.PLAIN, 15));
        taskList.setFixedCellHeight(30);
        taskList.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);

        add(new JScrollPane(taskList), BorderLayout.CENTER);

        // Панель с кнопкой обновления

        JPanel buttonPanel = new JPanel();

        JButton refreshButton = new JButton("Обновить задачи");
        JButton addButton = new JButton("Добавить задачу");
        JButton deleteButton = new JButton("Удалить задачу");
        sortBox = new JComboBox<>(new String[]{
                "Без сортировки",
                "По названию",
                "По приоритету"
        });

        buttonPanel.add(refreshButton);
        buttonPanel.add(addButton);
        buttonPanel.add(deleteButton);
        buttonPanel.add(new JLabel("Сортировка:"));
        buttonPanel.add(sortBox);

        add(buttonPanel, BorderLayout.SOUTH);

        refreshButton.addActionListener(e -> loadTasks());
        addButton.addActionListener(e -> addTask());
        deleteButton.addActionListener(e -> deleteTask());
        sortBox.addActionListener(e -> renderTasks());


        // Загрузка задач с сервера
        loadTasks();
    }

    private void deleteTask() {
        int selectedIndex = taskList.getSelectedIndex();

        if (selectedIndex == -1) {
            JOptionPane.showMessageDialog(this, "Выберите задачу");
            return;
        }

        Long taskId = taskIds.get(selectedIndex);

        int confirm = JOptionPane.showConfirmDialog(
                this,
                "Удалить выбранную задачу?",
                "Подтверждение удаления",
                JOptionPane.YES_NO_OPTION
        );

        if (confirm != JOptionPane.YES_OPTION) {
            return;
        }

        HttpURLConnection conn = null;

        try {
            URL url = new URL("http://localhost:8080/api/tasks/" + taskId);
            conn = (HttpURLConnection) url.openConnection();

            conn.setRequestMethod("DELETE");
            conn.setRequestProperty("Authorization", "Basic " + authHeader);
            conn.setConnectTimeout(5000);
            conn.setReadTimeout(5000);

            int responseCode = conn.getResponseCode();

            if (responseCode == 204) {
                JOptionPane.showMessageDialog(this, "Задача удалена");
                loadTasks();
            } else if (responseCode == 403) {
                JOptionPane.showMessageDialog(
                        this, "Доступ запрещён. Нужна роль MODERATOR или ADMIN"
                );
            } else {
                JOptionPane.showMessageDialog(
                        this, "Ошибка удаления. Код: " + responseCode
                );
            }

        } catch (Exception e) {
            JOptionPane.showMessageDialog(
                    this, "Ошибка: " + e.getMessage()
            );
        } finally {
            if (conn != null) {
                conn.disconnect();
            }
        }
    }

    private void addTask() {
        JTextField titleField = new JTextField();
        JTextField descriptionField = new JTextField();
        JComboBox<String> priorityBox = new JComboBox<>(
                new String[]{"LOW", "MEDIUM", "HIGH"});
        priorityBox.setSelectedItem("MEDIUM");

        JPanel panel = new JPanel(new GridLayout(3, 2, 5, 5));
        panel.add(new JLabel("Название:"));
        panel.add(titleField);
        panel.add(new JLabel("Описание:"));
        panel.add(descriptionField);
        panel.add(new JLabel("Приоритет:"));
        panel.add(priorityBox);

        int result = JOptionPane.showConfirmDialog(
                this, panel, "Добавить задачу",
                JOptionPane.OK_CANCEL_OPTION);

        if (result != JOptionPane.OK_OPTION) return;

        String title = titleField.getText().trim();
        String description = descriptionField.getText().trim();
        String priority = (String) priorityBox.getSelectedItem();

        if (title.isEmpty()) {
            JOptionPane.showMessageDialog(this, "Введите название задачи");
            return;
        }

        String json = "{\"title\":\"" + escapeJson(title)
                + "\",\"description\":\"" + escapeJson(description)
                + "\",\"priority\":\"" + priority + "\"}";

        HttpURLConnection conn = null;

        try {
            URL url = new URL("http://localhost:8080/api/tasks");
            conn = (HttpURLConnection) url.openConnection();
            conn.setRequestMethod("POST");
            conn.setDoOutput(true);
            conn.setConnectTimeout(5000);
            conn.setReadTimeout(5000);
            conn.setRequestProperty("Authorization", "Basic " + authHeader);
            conn.setRequestProperty("Content-Type", "application/json; charset=UTF-8");

            try (java.io.OutputStream out = conn.getOutputStream()) {
                out.write(json.getBytes(StandardCharsets.UTF_8));
            }

            int responseCode = conn.getResponseCode();

            if (responseCode == 201) {
                JOptionPane.showMessageDialog(this, "Задача добавлена");
                loadTasks();
            } else {
                JOptionPane.showMessageDialog(this, "Ошибка: " + responseCode);
            }
        } catch (Exception e) {
            JOptionPane.showMessageDialog(this, "Ошибка: " + e.getMessage());
        } finally {
            if (conn != null) conn.disconnect();
        }
    }

    private String escapeJson(String value) {
        return value.replace("\\", "\\\\")
                .replace("\"", "\\\"")
                .replace("\r", "\\r")
                .replace("\n", "\\n")
                .replace("\t", "\\t");
    }

    private void loadTasks() {
        HttpURLConnection conn = null;

        try {
            URL url = new URL("http://localhost:8080/api");
            conn = (HttpURLConnection) url.openConnection();

            conn.setRequestMethod("GET");
            conn.setRequestProperty(
                    "Authorization", "Basic " + authHeader
            );

            int responseCode = conn.getResponseCode();
            System.out.println("Response Code: " + responseCode);

            if (responseCode == 200) {
                StringBuilder jsonResponse = new StringBuilder();

                try (BufferedReader in = new BufferedReader(
                        new InputStreamReader(
                                conn.getInputStream(),
                                StandardCharsets.UTF_8
                        ))) {

                    String inputLine;

                    while ((inputLine = in.readLine()) != null) {
                        jsonResponse.append(inputLine);
                    }
                }

                parseJson(jsonResponse.toString());

            } else {
                JOptionPane.showMessageDialog(
                        this,
                        "Ошибка загрузки задач. Код: " + responseCode
                );
            }

        } catch (Exception e) {
            JOptionPane.showMessageDialog(
                    this,
                    "Ошибка подключения к серверу: " + e.getMessage()
            );
        } finally {
            if (conn != null) {
                conn.disconnect();
            }
        }
    }

    private void renderTasks() {
        java.util.List<TaskItem> sorted = new java.util.ArrayList<>(allTasks);

        String selectedSort = (String) sortBox.getSelectedItem();

        if ("По названию".equals(selectedSort)) {
            sorted.sort(java.util.Comparator.comparing(
                    TaskItem::title, String.CASE_INSENSITIVE_ORDER));
        } else if ("По приоритету".equals(selectedSort)) {
            sorted.sort(java.util.Comparator.comparingInt(item -> {
                String p = item.priority();
                if ("HIGH".equals(p)) return 0;
                if ("MEDIUM".equals(p)) return 1;
                if ("LOW".equals(p)) return 2;
                return 3;
            }));
        }

        taskListModel.clear();
        taskIds.clear();

        int taskNumber = 1;

        for (TaskItem item : sorted) {
            String priority = item.priority();

            if (priority == null || priority.equals("null")) {
                priority = "Not set";
            }

            String text = "Задача " + taskNumber++ + ": "
                    + item.title() + " - " + item.description()
                    + " | Приоритет: " + priority;

            taskListModel.addElement(text);
            taskIds.add(item.id());
        }
    }


    private void parseJson(String json) {
        allTasks.clear();
        taskListModel.clear();
        taskIds.clear();

        json = json.trim();
        if (json.equals("[]")) {
            return;
        }

        if (json.startsWith("[") && json.endsWith("]")) {
            json = json.substring(1, json.length() - 1);
        }

        String[] tasksArray = json.split("\\},\\{");

        for (String task : tasksArray) {
            task = task.replace("{", "").replace("}", "").trim();

            String idText = extractField(task, "id");
            String title = extractField(task, "title");
            String description = extractField(task, "description");
            String priority = extractField(task, "priority");

            if (idText != null) {
                try {
                    Long id = Long.parseLong(idText);

                    allTasks.add(new TaskItem(
                            id,
                            title == null ? "" : title,
                            description == null ? "" : description,
                            priority
                    ));
                } catch (NumberFormatException e) {
                    System.err.println("Некорректный ID: " + idText);
                }
            }
        }

        renderTasks();
    }


    private String extractField(String task, String fieldName) {
        String[] fields = task.split(",");

        for (String field : fields) {
            String[] keyValue = field.split(":", 2);

            if (keyValue.length == 2) {
                String key = keyValue[0]
                        .trim()
                        .replace("\"", "");

                String value = keyValue[1]
                        .trim()
                        .replace("\"", "");

                if (key.equals(fieldName)) {
                    return value;
                }
            }
        }

        return null;
    }
}
