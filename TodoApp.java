import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import com.sun.net.httpserver.HttpServer;
import java.awt.Desktop;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.URLDecoder;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;

public class TodoApp {
    private static final int PORT = getPort();

    private static int getPort() {
        String portEnv = System.getenv("PORT");
        if (portEnv != null && !portEnv.trim().isEmpty()) {
            try {
                return Integer.parseInt(portEnv.trim());
            } catch (NumberFormatException ignored) {}
        }
        return 8080;
    }

    public static void main(String[] args) throws Exception {
        HttpServer server = HttpServer.create(new InetSocketAddress(PORT), 0);
        server.createContext("/", new PageHandler());
        server.createContext("/api/tasks", new TasksApiHandler());
        server.createContext("/api/add", new AddTaskHandler());
        server.createContext("/api/edit", new EditTaskHandler());
        server.createContext("/api/toggle", new ToggleTaskHandler());
        server.createContext("/api/delete", new DeleteTaskHandler());
        server.createContext("/api/clear-completed", new ClearCompletedHandler());
        server.setExecutor(null);
        server.start();

        String url = "http://localhost:" + PORT;
        System.out.println("=========================================");
        System.out.println("  Core Java To-Do App Server Started!    ");
        System.out.println("  Connected to MySQL Database (todo)     ");
        System.out.println("  Open in browser: " + url);
        System.out.println("  Press Stop / Close console to exit.    ");
        System.out.println("=========================================");

        try {
            if (System.getenv("PORT") == null && Desktop.isDesktopSupported()) {
                Desktop.getDesktop().browse(new URI(url));
            }
        } catch (Exception e) {
            System.out.println("Please open " + url + " manually in your browser.");
        }
    }

    static class PageHandler implements HttpHandler {
        @Override
        public void handle(HttpExchange exchange) throws IOException {
            byte[] response = getHtmlPage().getBytes("UTF-8");
            exchange.getResponseHeaders().set("Content-Type", "text/html; charset=UTF-8");
            exchange.sendResponseHeaders(200, response.length);
            OutputStream os = exchange.getResponseBody();
            os.write(response);
            os.close();
        }
    }

    static class TasksApiHandler implements HttpHandler {
        @Override
        public void handle(HttpExchange exchange) throws IOException {
            ArrayList<Task1> tasks = DatabaseHelper.getAllTasks();
            StringBuilder json = new StringBuilder("[");
            for (int i = 0; i < tasks.size(); i++) {
                json.append(tasks.get(i).toJson());
                if (i < tasks.size() - 1) json.append(",");
            }
            json.append("]");
            sendJson(exchange, json.toString());
        }
    }

    static class AddTaskHandler implements HttpHandler {
        @Override
        public void handle(HttpExchange exchange) throws IOException {
            if ("POST".equalsIgnoreCase(exchange.getRequestMethod())) {
                Map<String, String> params = parseFormBody(exchange.getRequestBody());
                String title = params.get("title");
                String category = params.get("category");
                String priority = params.get("priority");
                String dueDate = params.get("dueDate");
                if (title != null && !title.trim().isEmpty()) {
                    String createdAt = new Task1(title.trim(), category, priority, dueDate).getCreatedAt();
                    DatabaseHelper.addTask(title.trim(), category, priority, createdAt, dueDate);
                }
            }
            sendJson(exchange, "{\"status\":\"ok\"}");
        }
    }

    static class EditTaskHandler implements HttpHandler {
        @Override
        public void handle(HttpExchange exchange) throws IOException {
            if ("POST".equalsIgnoreCase(exchange.getRequestMethod())) {
                Map<String, String> params = parseFormBody(exchange.getRequestBody());
                String idStr = params.get("id");
                String title = params.get("title");
                String category = params.get("category");
                String priority = params.get("priority");
                String dueDate = params.get("dueDate");
                if (idStr != null && title != null && !title.trim().isEmpty()) {
                    try {
                        int id = Integer.parseInt(idStr);
                        DatabaseHelper.updateTask(id, title.trim(), category, priority, dueDate);
                    } catch (NumberFormatException ignored) {}
                }
            }
            sendJson(exchange, "{\"status\":\"ok\"}");
        }
    }

    static class ToggleTaskHandler implements HttpHandler {
        @Override
        public void handle(HttpExchange exchange) throws IOException {
            int id = getIdParam(exchange.getRequestURI().getQuery());
            if (id != -1) {
                DatabaseHelper.toggleTask(id);
            }
            sendJson(exchange, "{\"status\":\"ok\"}");
        }
    }

    static class DeleteTaskHandler implements HttpHandler {
        @Override
        public void handle(HttpExchange exchange) throws IOException {
            int id = getIdParam(exchange.getRequestURI().getQuery());
            if (id != -1) {
                DatabaseHelper.deleteTask(id);
            }
            sendJson(exchange, "{\"status\":\"ok\"}");
        }
    }

    static class ClearCompletedHandler implements HttpHandler {
        @Override
        public void handle(HttpExchange exchange) throws IOException {
            DatabaseHelper.clearCompleted();
            sendJson(exchange, "{\"status\":\"ok\"}");
        }
    }

    private static void sendJson(HttpExchange exchange, String json) throws IOException {
        byte[] bytes = json.getBytes("UTF-8");
        exchange.getResponseHeaders().set("Content-Type", "application/json; charset=UTF-8");
        exchange.sendResponseHeaders(200, bytes.length);
        OutputStream os = exchange.getResponseBody();
        os.write(bytes);
        os.close();
    }

    private static int getIdParam(String query) {
        if (query == null) return -1;
        String[] pairs = query.split("&");
        for (int i = 0; i < pairs.length; i++) {
            String[] kv = pairs[i].split("=");
            if (kv.length == 2 && kv[0].equals("id")) {
                try {
                    return Integer.parseInt(kv[1]);
                } catch (NumberFormatException e) {
                    return -1;
                }
            }
        }
        return -1;
    }

    private static Map<String, String> parseFormBody(InputStream is) throws IOException {
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        byte[] buffer = new byte[1024];
        int len;
        while ((len = is.read(buffer)) != -1) {
            baos.write(buffer, 0, len);
        }
        String body = baos.toString("UTF-8");
        Map<String, String> map = new HashMap<String, String>();
        String[] pairs = body.split("&");
        for (int i = 0; i < pairs.length; i++) {
            String[] kv = pairs[i].split("=");
            if (kv.length == 2) {
                map.put(URLDecoder.decode(kv[0], "UTF-8"), URLDecoder.decode(kv[1], "UTF-8"));
            }
        }
        return map;
    }

    private static String getHtmlPage() {
        return "<!DOCTYPE html>\n"
            + "<html lang=\"en\">\n"
            + "<head>\n"
            + "<meta charset=\"UTF-8\">\n"
            + "<meta name=\"viewport\" content=\"width=device-width, initial-scale=1.0\">\n"
            + "<title>Core Java To-Do App</title>\n"
            + "<style>\n"
            + "  :root {\n"
            + "    --bg: #0b1120; --bg-grad: #1e293b; --card: #162032; --input-bg: #0b1120; --border: #2a3a54;\n"
            + "    --text: #f8fafc; --muted: #94a3b8; --accent: #3b82f6;\n"
            + "    --high: #ef4444; --med: #f59e0b; --low: #10b981;\n"
            + "    --empty-bg: rgba(22, 32, 50, 0.5); --modal-backdrop: rgba(2, 6, 23, 0.72);\n"
            + "  }\n"
            + "  body.light-mode {\n"
            + "    --bg: #f1f5f9; --bg-grad: #e2e8f0; --card: #ffffff; --input-bg: #f8fafc; --border: #cbd5e1;\n"
            + "    --text: #0f172a; --muted: #475569; --accent: #2563eb;\n"
            + "    --empty-bg: rgba(255, 255, 255, 0.75); --modal-backdrop: rgba(15, 23, 42, 0.45);\n"
            + "  }\n"
            + "  * { box-sizing: border-box; margin: 0; padding: 0; font-family: 'Segoe UI', system-ui, sans-serif; }\n"
            + "  body { background: radial-gradient(circle at top right, var(--bg-grad), var(--bg) 65%); color: var(--text); min-height: 100vh; padding: 20px; transition: background 0.3s ease, color 0.3s ease; }\n"
            + "  .container { max-width: 880px; margin: 0 auto; animation: fadeUp 0.55s cubic-bezier(0.16, 1, 0.3, 1); }\n"
            + "  @keyframes fadeUp { from { opacity: 0; transform: translateY(18px); } to { opacity: 1; transform: translateY(0); } }\n"
            + "  @keyframes slideIn { from { opacity: 0; transform: translateX(-18px) scale(0.98); } to { opacity: 1; transform: translateX(0) scale(1); } }\n"
            + "  @keyframes popIn { from { opacity: 0; transform: scale(0.92); } to { opacity: 1; transform: scale(1); } }\n"
            + "  @keyframes pulse { 0%, 100% { box-shadow: 0 0 0 0 rgba(52, 211, 153, 0.45); } 50% { box-shadow: 0 0 0 6px rgba(52, 211, 153, 0); } }\n"
            + "  header { display: flex; justify-content: space-between; align-items: center; margin-bottom: 20px; flex-wrap: wrap; gap: 10px; }\n"
            + "  header h1 { font-size: 1.8rem; font-weight: 700; letter-spacing: -0.5px; }\n"
            + "  .header-right { display: flex; align-items: center; gap: 10px; flex-wrap: wrap; }\n"
            + "  .theme-btn { display: inline-flex; align-items: center; gap: 6px; background: var(--card); color: var(--text); border: 1px solid var(--border); padding: 6px 13px; border-radius: 999px; font-size: 0.8rem; font-weight: 600; cursor: pointer; transition: all 0.2s ease; }\n"
            + "  .theme-btn:hover { border-color: var(--accent); transform: translateY(-1px); }\n"
            + "  .badge { display: inline-flex; align-items: center; gap: 7px; background: rgba(16, 185, 129, 0.14); color: #10b981; padding: 6px 13px; border-radius: 999px; font-size: 0.8rem; font-weight: 600; border: 1px solid rgba(16, 185, 129, 0.35); }\n"
            + "  .dot { width: 8px; height: 8px; border-radius: 50%; background: #10b981; animation: pulse 2s infinite; }\n"
            + "  .stats { display: grid; grid-template-columns: repeat(3, 1fr); gap: 12px; margin-bottom: 18px; }\n"
            + "  .stat-card { background: var(--card); border: 1px solid var(--border); padding: 15px; border-radius: 14px; text-align: center; transition: transform 0.22s ease, border-color 0.22s ease, background 0.3s ease; }\n"
            + "  .stat-card:hover { transform: translateY(-4px); border-color: var(--accent); }\n"
            + "  .stat-num { font-size: 1.6rem; font-weight: 700; color: var(--accent); }\n"
            + "  .stat-label { font-size: 0.8rem; color: var(--muted); margin-top: 2px; }\n"
            + "  .progress-wrap { background: var(--card); border: 1px solid var(--border); border-radius: 999px; height: 10px; overflow: hidden; margin-bottom: 20px; }\n"
            + "  .progress-bar { height: 100%; width: 0%; background: linear-gradient(90deg, #3b82f6, #10b981); border-radius: 999px; transition: width 0.5s cubic-bezier(0.22, 1, 0.36, 1); }\n"
            + "  .form-card { background: var(--card); border: 1px solid var(--border); padding: 16px; border-radius: 16px; margin-bottom: 14px; display: grid; grid-template-columns: 2fr 1fr 1fr 1.1fr auto; gap: 10px; transition: background 0.3s ease; }\n"
            + "  input, select, button { padding: 10px 12px; border-radius: 10px; border: 1px solid var(--border); background: var(--input-bg); color: var(--text); font-size: 0.92rem; outline: none; transition: all 0.2s ease; }\n"
            + "  input[type='date']::-webkit-calendar-picker-indicator { filter: invert(1); cursor: pointer; }\n"
            + "  body.light-mode input[type='date']::-webkit-calendar-picker-indicator { filter: invert(0); }\n"
            + "  input:focus, select:focus { border-color: var(--accent); box-shadow: 0 0 0 3px rgba(59, 130, 246, 0.25); }\n"
            + "  .btn-add { background: linear-gradient(135deg, #3b82f6, #2563eb); border: none; color: #fff; font-weight: 600; cursor: pointer; white-space: nowrap; }\n"
            + "  .btn-add:hover { transform: translateY(-2px); box-shadow: 0 6px 16px rgba(59, 130, 246, 0.35); }\n"
            + "  .toolbar { display: flex; justify-content: space-between; align-items: center; gap: 10px; margin-bottom: 16px; flex-wrap: wrap; }\n"
            + "  .filters { display: flex; gap: 8px; flex-wrap: wrap; align-items: center; }\n"
            + "  .filter-btn { background: transparent; border: 1px solid var(--border); color: var(--muted); padding: 7px 14px; border-radius: 999px; cursor: pointer; font-size: 0.85rem; }\n"
            + "  .filter-btn:hover { color: var(--text); border-color: var(--accent); }\n"
            + "  .filter-btn.active { background: var(--accent); border-color: var(--accent); color: #fff; }\n"
            + "  .cat-select { padding: 7px 12px; border-radius: 999px; font-size: 0.85rem; cursor: pointer; }\n"
            + "  .search-wrap { display: flex; gap: 8px; align-items: center; flex: 1; justify-content: flex-end; flex-wrap: wrap; }\n"
            + "  .search-input { width: 100%; max-width: 210px; padding: 8px 14px; border-radius: 999px; font-size: 0.88rem; }\n"
            + "  .export-btn { background: rgba(16,185,129,0.14); color: #10b981; border: 1px solid rgba(16,185,129,0.35); padding: 7px 13px; border-radius: 999px; cursor: pointer; font-size: 0.8rem; font-weight: 600; white-space: nowrap; }\n"
            + "  .export-btn:hover { background: var(--low); color: #fff; }\n"
            + "  .clear-btn { background: rgba(239,68,68,0.12); color: #ef4444; border: 1px solid rgba(239,68,68,0.3); padding: 7px 13px; border-radius: 999px; cursor: pointer; font-size: 0.8rem; font-weight: 600; white-space: nowrap; }\n"
            + "  .clear-btn:hover { background: var(--high); color: #fff; }\n"
            + "  .task-list { display: flex; flex-direction: column; gap: 10px; }\n"
            + "  .task-item { background: var(--card); border: 1px solid var(--border); border-radius: 14px; padding: 14px 16px; display: flex; align-items: center; justify-content: space-between; gap: 12px; animation: slideIn 0.35s cubic-bezier(0.16, 1, 0.3, 1); transition: transform 0.2s ease, border-color 0.2s ease, opacity 0.25s ease, background 0.3s ease; }\n"
            + "  .task-item:hover { transform: translateX(5px); border-color: var(--accent); }\n"
            + "  .task-item.overdue { border-color: rgba(239,68,68,0.7); background: linear-gradient(90deg, rgba(239,68,68,0.1), var(--card)); }\n"
            + "  .task-item.done { opacity: 0.58; }\n"
            + "  .task-item.done .task-title { text-decoration: line-through; }\n"
            + "  .task-left { display: flex; align-items: center; gap: 12px; flex: 1; min-width: 0; }\n"
            + "  .check-btn { width: 25px; height: 25px; border-radius: 50%; border: 2px solid var(--accent); background: transparent; cursor: pointer; flex-shrink: 0; display: flex; align-items: center; justify-content: center; padding: 0; color: #fff; font-size: 0.85rem; transition: all 0.2s ease; }\n"
            + "  .check-btn:hover { transform: scale(1.12); }\n"
            + "  .check-btn.checked { background: var(--low); border-color: var(--low); }\n"
            + "  .task-info { min-width: 0; }\n"
            + "  .task-title { font-weight: 600; font-size: 1rem; word-wrap: break-word; }\n"
            + "  .task-meta { font-size: 0.78rem; color: var(--muted); margin-top: 4px; display: flex; gap: 8px; flex-wrap: wrap; align-items: center; }\n"
            + "  .prio { padding: 2px 9px; border-radius: 999px; font-weight: 600; font-size: 0.7rem; letter-spacing: 0.3px; }\n"
            + "  .prio-HIGH { background: rgba(239,68,68,0.18); color: #ef4444; }\n"
            + "  .prio-MEDIUM { background: rgba(245,158,11,0.18); color: #d97706; }\n"
            + "  .prio-LOW { background: rgba(16,185,129,0.18); color: #059669; }\n"
            + "  .overdue-badge { background: rgba(239,68,68,0.2); color: #ef4444; padding: 2px 8px; border-radius: 999px; font-weight: 700; font-size: 0.68rem; border: 1px solid rgba(239,68,68,0.4); }\n"
            + "  .due-badge { background: rgba(148,163,184,0.18); color: var(--text); padding: 2px 8px; border-radius: 999px; font-size: 0.7rem; }\n"
            + "  .actions { display: flex; gap: 6px; flex-shrink: 0; }\n"
            + "  .edit-btn { background: rgba(59,130,246,0.15); color: var(--accent); border: none; padding: 7px 12px; border-radius: 8px; cursor: pointer; font-size: 0.8rem; font-weight: 600; }\n"
            + "  .edit-btn:hover { background: var(--accent); color: #fff; transform: scale(1.05); }\n"
            + "  .del-btn { background: rgba(239,68,68,0.12); color: #ef4444; border: none; padding: 7px 12px; border-radius: 8px; cursor: pointer; font-size: 0.8rem; font-weight: 600; }\n"
            + "  .del-btn:hover { background: var(--high); color: #fff; transform: scale(1.05); }\n"
            + "  .empty { text-align: center; color: var(--muted); padding: 42px 10px; background: var(--empty-bg); border: 1px dashed var(--border); border-radius: 14px; }\n"
            + "  .modal-backdrop { position: fixed; inset: 0; background: var(--modal-backdrop); backdrop-filter: blur(4px); display: none; align-items: center; justify-content: center; padding: 16px; z-index: 50; }\n"
            + "  .modal-backdrop.open { display: flex; }\n"
            + "  .modal { background: var(--card); border: 1px solid var(--border); border-radius: 16px; padding: 20px; width: 100%; max-width: 420px; animation: popIn 0.25s cubic-bezier(0.16, 1, 0.3, 1); }\n"
            + "  .modal h2 { font-size: 1.2rem; margin-bottom: 14px; }\n"
            + "  .modal-fields { display: flex; flex-direction: column; gap: 10px; }\n"
            + "  .modal-actions { display: flex; justify-content: flex-end; gap: 8px; margin-top: 16px; }\n"
            + "  .btn-cancel { background: transparent; border: 1px solid var(--border); color: var(--muted); cursor: pointer; }\n"
            + "  .btn-cancel:hover { color: var(--text); border-color: var(--muted); }\n"
            + "  @media (max-width: 720px) {\n"
            + "    body { padding: 12px; }\n"
            + "    .form-card { grid-template-columns: 1fr; }\n"
            + "    .search-wrap { width: 100%; justify-content: stretch; }\n"
            + "    .search-input { max-width: none; flex: 1; }\n"
            + "    .stats { gap: 8px; }\n"
            + "    .stat-card { padding: 12px 8px; }\n"
            + "    header h1 { font-size: 1.4rem; }\n"
            + "    .task-item { padding: 12px; flex-wrap: wrap; }\n"
            + "    .actions { width: 100%; justify-content: flex-end; }\n"
            + "  }\n"
            + "</style>\n"
            + "</head>\n"
            + "<body>\n"
            + "<div class=\"container\">\n"
            + "  <header>\n"
            + "    <h1>My To-Do Tasks</h1>\n"
            + "    <div class=\"header-right\">\n"
            + "      <button type=\"button\" class=\"theme-btn\" id=\"themeBtn\" onclick=\"toggleTheme()\">&#9728; Light Mode</button>\n"
            + "      <span class=\"badge\"><span class=\"dot\"></span>Core Java + MySQL</span>\n"
            + "    </div>\n"
            + "  </header>\n"
            + "  <div class=\"stats\">\n"
            + "    <div class=\"stat-card\"><div class=\"stat-num\" id=\"statTotal\">0</div><div class=\"stat-label\">Total</div></div>\n"
            + "    <div class=\"stat-card\"><div class=\"stat-num\" id=\"statPending\" style=\"color:#f59e0b\">0</div><div class=\"stat-label\">Pending</div></div>\n"
            + "    <div class=\"stat-card\"><div class=\"stat-num\" id=\"statDone\" style=\"color:#10b981\">0</div><div class=\"stat-label\">Done</div></div>\n"
            + "  </div>\n"
            + "  <div class=\"progress-wrap\" title=\"Completion Progress\"><div class=\"progress-bar\" id=\"progressBar\"></div></div>\n"
            + "  <form class=\"form-card\" id=\"todoForm\">\n"
            + "    <input type=\"text\" id=\"title\" placeholder=\"What needs to be done?\" required>\n"
            + "    <select id=\"category\">\n"
            + "      <option value=\"Study\">Study</option>\n"
            + "      <option value=\"Personal\">Personal</option>\n"
            + "      <option value=\"Work\">Work</option>\n"
            + "      <option value=\"NSS\">NSS</option>\n"
            + "    </select>\n"
            + "    <select id=\"priority\">\n"
            + "      <option value=\"HIGH\">High</option>\n"
            + "      <option value=\"MEDIUM\" selected>Medium</option>\n"
            + "      <option value=\"LOW\">Low</option>\n"
            + "    </select>\n"
            + "    <input type=\"date\" id=\"dueDate\" title=\"Due Date\">\n"
            + "    <button type=\"submit\" class=\"btn-add\">+ Add Task</button>\n"
            + "  </form>\n"
            + "  <div class=\"toolbar\">\n"
            + "    <div class=\"filters\">\n"
            + "      <button class=\"filter-btn active\" onclick=\"setFilter('ALL', this)\">All</button>\n"
            + "      <button class=\"filter-btn\" onclick=\"setFilter('PENDING', this)\">Pending</button>\n"
            + "      <button class=\"filter-btn\" onclick=\"setFilter('DONE', this)\">Completed</button>\n"
            + "      <select class=\"cat-select\" id=\"categoryFilter\" onchange=\"render()\" title=\"Filter by Category\">\n"
            + "        <option value=\"ALL\">All Categories</option>\n"
            + "        <option value=\"Study\">Study</option>\n"
            + "        <option value=\"Personal\">Personal</option>\n"
            + "        <option value=\"Work\">Work</option>\n"
            + "        <option value=\"NSS\">NSS</option>\n"
            + "      </select>\n"
            + "    </div>\n"
            + "    <div class=\"search-wrap\">\n"
            + "      <input type=\"text\" class=\"search-input\" id=\"searchInput\" placeholder=\"Search tasks...\" oninput=\"render()\">\n"
            + "      <button type=\"button\" class=\"export-btn\" onclick=\"exportToCSV()\">Export CSV</button>\n"
            + "      <button type=\"button\" class=\"clear-btn\" onclick=\"clearCompleted()\">Clear Done</button>\n"
            + "    </div>\n"
            + "  </div>\n"
            + "  <div class=\"task-list\" id=\"taskList\"></div>\n"
            + "</div>\n"
            + "<div class=\"modal-backdrop\" id=\"editModal\">\n"
            + "  <form class=\"modal\" id=\"editForm\">\n"
            + "    <h2>Edit Task</h2>\n"
            + "    <input type=\"hidden\" id=\"editId\">\n"
            + "    <div class=\"modal-fields\">\n"
            + "      <input type=\"text\" id=\"editTitle\" placeholder=\"Task title\" required>\n"
            + "      <select id=\"editCategory\">\n"
            + "        <option value=\"Study\">Study</option>\n"
            + "        <option value=\"Personal\">Personal</option>\n"
            + "        <option value=\"Work\">Work</option>\n"
            + "        <option value=\"NSS\">NSS</option>\n"
            + "      </select>\n"
            + "      <select id=\"editPriority\">\n"
            + "        <option value=\"HIGH\">High</option>\n"
            + "        <option value=\"MEDIUM\">Medium</option>\n"
            + "        <option value=\"LOW\">Low</option>\n"
            + "      </select>\n"
            + "      <input type=\"date\" id=\"editDueDate\" title=\"Due Date\">\n"
            + "    </div>\n"
            + "    <div class=\"modal-actions\">\n"
            + "      <button type=\"button\" class=\"btn-cancel\" onclick=\"closeEdit()\">Cancel</button>\n"
            + "      <button type=\"submit\" class=\"btn-add\">Save Changes</button>\n"
            + "    </div>\n"
            + "  </form>\n"
            + "</div>\n"
            + "<script>\n"
            + "  var allTasks = [];\n"
            + "  var currentFilter = 'ALL';\n"
            + "  function applyTheme(mode) {\n"
            + "    var btn = document.getElementById('themeBtn');\n"
            + "    if (mode === 'light') {\n"
            + "      document.body.classList.add('light-mode');\n"
            + "      btn.innerHTML = '&#127769; Dark Mode';\n"
            + "    } else {\n"
            + "      document.body.classList.remove('light-mode');\n"
            + "      btn.innerHTML = '&#9728; Light Mode';\n"
            + "    }\n"
            + "  }\n"
            + "  function toggleTheme() {\n"
            + "    var isLight = document.body.classList.contains('light-mode');\n"
            + "    var nextMode = isLight ? 'dark' : 'light';\n"
            + "    localStorage.setItem('todoTheme', nextMode);\n"
            + "    applyTheme(nextMode);\n"
            + "  }\n"
            + "  function getTodayStr() {\n"
            + "    var d = new Date();\n"
            + "    var m = (d.getMonth() + 1 < 10 ? '0' : '') + (d.getMonth() + 1);\n"
            + "    var day = (d.getDate() < 10 ? '0' : '') + d.getDate();\n"
            + "    return d.getFullYear() + '-' + m + '-' + day;\n"
            + "  }\n"
            + "  function loadTasks() {\n"
            + "    fetch('/api/tasks').then(function(r){ return r.json(); }).then(function(data){\n"
            + "      allTasks = data;\n"
            + "      render();\n"
            + "    });\n"
            + "  }\n"
            + "  function setFilter(f, btn) {\n"
            + "    currentFilter = f;\n"
            + "    var btns = document.querySelectorAll('.filter-btn');\n"
            + "    for (var i=0; i<btns.length; i++) btns[i].classList.remove('active');\n"
            + "    btn.classList.add('active');\n"
            + "    render();\n"
            + "  }\n"
            + "  function render() {\n"
            + "    var total = allTasks.length;\n"
            + "    var done = allTasks.filter(function(t){ return t.completed; }).length;\n"
            + "    var pct = total === 0 ? 0 : Math.round((done / total) * 100);\n"
            + "    var query = document.getElementById('searchInput').value.toLowerCase().trim();\n"
            + "    var catFilter = document.getElementById('categoryFilter').value;\n"
            + "    var today = getTodayStr();\n"
            + "    document.getElementById('statTotal').textContent = total;\n"
            + "    document.getElementById('statPending').textContent = total - done;\n"
            + "    document.getElementById('statDone').textContent = done;\n"
            + "    document.getElementById('progressBar').style.width = pct + '%';\n"
            + "    var filtered = allTasks.filter(function(t){\n"
            + "      if (currentFilter === 'PENDING' && t.completed) return false;\n"
            + "      if (currentFilter === 'DONE' && !t.completed) return false;\n"
            + "      if (catFilter !== 'ALL' && t.category !== catFilter) return false;\n"
            + "      if (query && t.title.toLowerCase().indexOf(query) === -1 && t.category.toLowerCase().indexOf(query) === -1) return false;\n"
            + "      return true;\n"
            + "    });\n"
            + "    var list = document.getElementById('taskList');\n"
            + "    if (filtered.length === 0) {\n"
            + "      list.innerHTML = '<div class=\"empty\">No matching tasks found.</div>';\n"
            + "      return;\n"
            + "    }\n"
            + "    list.innerHTML = filtered.map(function(t){\n"
            + "      var isOverdue = !t.completed && t.dueDate && t.dueDate < today;\n"
            + "      var dueHtml = t.dueDate ? (isOverdue ? '<span class=\"overdue-badge\">OVERDUE: ' + escapeHtml(t.dueDate) + '</span>' : '<span class=\"due-badge\">Due: ' + escapeHtml(t.dueDate) + '</span>') : '';\n"
            + "      return '<div class=\"task-item ' + (t.completed ? 'done' : '') + (isOverdue ? ' overdue' : '') + '\">' +\n"
            + "        '<div class=\"task-left\">' +\n"
            + "          '<button class=\"check-btn ' + (t.completed ? 'checked' : '') + '\" onclick=\"toggleTask(' + t.id + ')\">' + (t.completed ? '&#10003;' : '') + '</button>' +\n"
            + "          '<div class=\"task-info\">' +\n"
            + "            '<div class=\"task-title\">' + escapeHtml(t.title) + '</div>' +\n"
            + "            '<div class=\"task-meta\"><span class=\"prio prio-' + t.priority + '\">' + t.priority + '</span><span>' + escapeHtml(t.category) + '</span>' + dueHtml + '<span>' + t.createdAt + '</span></div>' +\n"
            + "          '</div>' +\n"
            + "        '</div>' +\n"
            + "        '<div class=\"actions\">' +\n"
            + "          '<button class=\"edit-btn\" onclick=\"openEdit(' + t.id + ')\">Edit</button>' +\n"
            + "          '<button class=\"del-btn\" onclick=\"deleteTask(' + t.id + ')\">Delete</button>' +\n"
            + "        '</div>' +\n"
            + "      '</div>';\n"
            + "    }).join('');\n"
            + "  }\n"
            + "  function exportToCSV() {\n"
            + "    if (allTasks.length === 0) { alert('No tasks to export!'); return; }\n"
            + "    var rows = [['ID', 'Title', 'Category', 'Priority', 'Status', 'Due Date', 'Created At']];\n"
            + "    for (var i = 0; i < allTasks.length; i++) {\n"
            + "      var t = allTasks[i];\n"
            + "      rows.push([\n"
            + "        t.id,\n"
            + "        '\"' + String(t.title).replace(/\"/g, '\"\"') + '\"',\n"
            + "        '\"' + String(t.category).replace(/\"/g, '\"\"') + '\"',\n"
            + "        t.priority,\n"
            + "        t.completed ? 'Completed' : 'Pending',\n"
            + "        t.dueDate || '',\n"
            + "        '\"' + String(t.createdAt).replace(/\"/g, '\"\"') + '\"'\n"
            + "      ]);\n"
            + "    }\n"
            + "    var csvContent = rows.map(function(r){ return r.join(','); }).join('\\n');\n"
            + "    var blob = new Blob([csvContent], { type: 'text/csv;charset=utf-8;' });\n"
            + "    var url = URL.createObjectURL(blob);\n"
            + "    var a = document.createElement('a');\n"
            + "    a.href = url;\n"
            + "    a.download = 'todo_tasks.csv';\n"
            + "    document.body.appendChild(a);\n"
            + "    a.click();\n"
            + "    document.body.removeChild(a);\n"
            + "    URL.revokeObjectURL(url);\n"
            + "  }\n"
            + "  function openEdit(id) {\n"
            + "    var task = allTasks.filter(function(t){ return t.id === id; })[0];\n"
            + "    if (!task) return;\n"
            + "    document.getElementById('editId').value = task.id;\n"
            + "    document.getElementById('editTitle').value = task.title;\n"
            + "    document.getElementById('editCategory').value = task.category;\n"
            + "    document.getElementById('editPriority').value = task.priority;\n"
            + "    document.getElementById('editDueDate').value = task.dueDate || '';\n"
            + "    document.getElementById('editModal').classList.add('open');\n"
            + "  }\n"
            + "  function closeEdit() {\n"
            + "    document.getElementById('editModal').classList.remove('open');\n"
            + "  }\n"
            + "  function escapeHtml(s) {\n"
            + "    return String(s).replace(/&/g,'&amp;').replace(/</g,'&lt;').replace(/>/g,'&gt;');\n"
            + "  }\n"
            + "  document.getElementById('todoForm').addEventListener('submit', function(e){\n"
            + "    e.preventDefault();\n"
            + "    var title = document.getElementById('title').value;\n"
            + "    var category = document.getElementById('category').value;\n"
            + "    var priority = document.getElementById('priority').value;\n"
            + "    var dueDate = document.getElementById('dueDate').value;\n"
            + "    var body = 'title=' + encodeURIComponent(title) + '&category=' + encodeURIComponent(category) + '&priority=' + encodeURIComponent(priority) + '&dueDate=' + encodeURIComponent(dueDate);\n"
            + "    fetch('/api/add', { method: 'POST', headers: {'Content-Type':'application/x-www-form-urlencoded'}, body: body })\n"
            + "      .then(function(){ document.getElementById('title').value = ''; document.getElementById('dueDate').value = ''; loadTasks(); });\n"
            + "  });\n"
            + "  document.getElementById('editForm').addEventListener('submit', function(e){\n"
            + "    e.preventDefault();\n"
            + "    var id = document.getElementById('editId').value;\n"
            + "    var title = document.getElementById('editTitle').value;\n"
            + "    var category = document.getElementById('editCategory').value;\n"
            + "    var priority = document.getElementById('editPriority').value;\n"
            + "    var dueDate = document.getElementById('editDueDate').value;\n"
            + "    var body = 'id=' + encodeURIComponent(id) + '&title=' + encodeURIComponent(title) + '&category=' + encodeURIComponent(category) + '&priority=' + encodeURIComponent(priority) + '&dueDate=' + encodeURIComponent(dueDate);\n"
            + "    fetch('/api/edit', { method: 'POST', headers: {'Content-Type':'application/x-www-form-urlencoded'}, body: body })\n"
            + "      .then(function(){ closeEdit(); loadTasks(); });\n"
            + "  });\n"
            + "  function toggleTask(id) { fetch('/api/toggle?id=' + id).then(loadTasks); }\n"
            + "  function deleteTask(id) { fetch('/api/delete?id=' + id).then(loadTasks); }\n"
            + "  function clearCompleted() {\n"
            + "    if (confirm('Delete all completed tasks?')) {\n"
            + "      fetch('/api/clear-completed').then(loadTasks);\n"
            + "    }\n"
            + "  }\n"
            + "  applyTheme(localStorage.getItem('todoTheme') || 'dark');\n"
            + "  loadTasks();\n"
            + "</script>\n"
            + "</body>\n"
            + "</html>";
    }
}