package server;

import java.io.*;
import java.net.*;
import java.util.*;
import java.time.LocalDateTime;
import java.util.concurrent.*;
import com.google.gson.*;
import common.Protocol;
import common.Message;

public class Server {
    private static final int PORT = 9000;
    private static final String USERS_FILE = "users.csv";
    private static final String MESSAGES_FILE = "messages.csv";

    private Map<String, String> users = new ConcurrentHashMap<>();
    private List<Message> messages = Collections.synchronizedList(new ArrayList<>());
    private int messageIdCounter = 1;

    public static void main(String[] args) throws IOException {
        new Server().start();
    }

    private void start() throws IOException {
        loadUsers();
        loadMessages();
        String ip = InetAddress.getLocalHost().getHostAddress();
        System.out.println("MiniMail Server running at: " + ip + PORT);
        ServerSocket serverSocket = new ServerSocket(PORT);
        ExecutorService pool = Executors.newFixedThreadPool(10);
      
        while (true) {
            Socket clientSocket = serverSocket.accept();
            System.out.println("Client connected: " + clientSocket.getInetAddress());
            pool.execute(new ClientHandler(clientSocket));
        }
    }

    private void loadUsers() {
        try (BufferedReader br = new BufferedReader(new FileReader(USERS_FILE))) {
            String line;
            while ((line = br.readLine()) != null) {
                String[] parts = line.split(",");
                if (parts.length >= 2) users.put(parts[0], parts[1]);
            }
        } catch (IOException e) {
            System.out.println("No users file found. Starting fresh.");
        }
    }

    private void saveUser(String username, String password) {
        try (PrintWriter pw = new PrintWriter(new FileWriter(USERS_FILE, true))) {
            pw.println(username + "," + password);
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    private void loadMessages() {
        try (BufferedReader br = new BufferedReader(new FileReader(MESSAGES_FILE))) {
            Gson gson = new Gson();
            String line;
            while ((line = br.readLine()) != null) {
                messages.add(gson.fromJson(line, Message.class));
                messageIdCounter = Math.max(messageIdCounter, messages.get(messages.size()-1).getId() + 1);
            }
        } catch (IOException e) {
            System.out.println("No messages file found. Starting fresh.");
        }
    }

    private void saveMessage(Message msg) {
        try (PrintWriter pw = new PrintWriter(new FileWriter(MESSAGES_FILE, true))) {
            Gson gson = new Gson();
            pw.println(gson.toJson(msg));
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    private class ClientHandler implements Runnable {
        private Socket socket;
        private String loggedInUser = null;
        private BufferedReader in;
        private PrintWriter out;
        private Gson gson = new Gson();

        public ClientHandler(Socket socket) {
            this.socket = socket;
        }

        @Override
        public void run() {
            try {
                in = new BufferedReader(new InputStreamReader(socket.getInputStream()));
                out = new PrintWriter(socket.getOutputStream(), true);

                String line;
                while ((line = in.readLine()) != null) {
                    JsonObject request = gson.fromJson(line, JsonObject.class);
                    String cmd = request.get("cmd").getAsString();

                    switch (cmd) {
                        case Protocol.REGISTER:
                            handleRegister(request);
                            break;
                        case Protocol.LOGIN:
                            handleLogin(request);
                            break;
                        case Protocol.SEND:
                            handleSend(request);
                            break;
                        case Protocol.GET_INBOX:
                            handleGetInbox();
                            break;
                        case Protocol.GET_SENT:
                            handleGetSent();
                            break;
                        case Protocol.READ:
                            handleRead(request);
                            break;
                        case Protocol.LOGOUT:
                            handleLogout();
                            break;
                        default:
                            sendError("Unknown command");
                    }
                }
            } catch (IOException e) {
                System.out.println("Client disconnected");
            } finally {
                try {
                    socket.close();
                } catch (IOException ex) { /* ignore */ }
            }
        }

        private void handleRegister(JsonObject request) {
            String username = request.get("username").getAsString();
            String password = request.get("password").getAsString();
            if (users.containsKey(username)) {
                sendError("Username already exists");
            } else {
                users.put(username, password);
                saveUser(username, password);
                sendOk("Registered successfully");
            }
        }

        private void handleLogin(JsonObject request) {
            String username = request.get("username").getAsString();
            String password = request.get("password").getAsString();
            if (users.containsKey(username) && users.get(username).equals(password)) {
                loggedInUser = username;
                sendOk("Login successful");
            } else sendError("Invalid credentials");
        }

        private void handleSend(JsonObject request) {
            if (loggedInUser == null) { sendError("Not logged in"); return; }
            String to = request.get("to").getAsString();
            String subject = request.get("subject").getAsString();
            String body = request.get("body").getAsString();

            if (!users.containsKey(to)) { sendError("Recipient does not exist"); return; }

            Message msg = new Message(messageIdCounter++, loggedInUser, to, subject, body, LocalDateTime.now().toString());
            messages.add(msg);
            saveMessage(msg);
            sendOk("Message sent successfully");
        }

        private void handleGetInbox() {
            if (loggedInUser == null) { sendError("Not logged in"); return; }
            List<Message> inbox = new ArrayList<>();
            synchronized (messages) {
                for (Message m : messages) {
                    if (m.getToUser().equals(loggedInUser)) inbox.add(m);
                }
            }
            out.println(gson.toJson(inbox)); // send JSON array
        }

        private void handleGetSent() {
            if (loggedInUser == null) { sendError("Not logged in"); return; }
            List<Message> sent = new ArrayList<>();
            synchronized (messages) {
                for (Message m : messages) {
                    if (m.getFromUser().equals(loggedInUser)) sent.add(m);
                }
            }
            out.println(gson.toJson(sent)); // send JSON array
        }

        private void handleRead(JsonObject request) {
            if (loggedInUser == null) { sendError("Not logged in"); return; }
            int id = request.get("id").getAsInt();
            Message msg = null;
            for (Message m : messages) if (m.getId() == id && m.getToUser().equals(loggedInUser)) msg = m;
            if (msg != null) out.println(gson.toJson(msg));
            else sendError("Message not found");
        }

        private void handleLogout() {
            loggedInUser = null;
            sendOk("Logged out successfully");
        }

        private void sendOk(String msg) {
            JsonObject resp = new JsonObject();
            resp.addProperty("status", "OK");
            resp.addProperty("msg", msg);
            out.println(gson.toJson(resp));
        }

        private void sendError(String msg) {
            JsonObject resp = new JsonObject();
            resp.addProperty("status", "ERROR");
            resp.addProperty("msg", msg);
            out.println(gson.toJson(resp));
        }
    }
}
