package client;

import java.io.*;
import java.net.*;
import java.util.Scanner;
import com.google.gson.*;
import common.Protocol;
import common.Message;

public class Client {
    private static final String SERVER_IP = "192.168.44.244"; 
    private static final int SERVER_PORT = 9000;

    public static void main(String[] args) throws IOException {
        Socket socket = new Socket(SERVER_IP, SERVER_PORT);
        BufferedReader in = new BufferedReader(new InputStreamReader(socket.getInputStream()));
        PrintWriter out = new PrintWriter(socket.getOutputStream(), true);
        Scanner sc = new Scanner(System.in);
        Gson gson = new Gson();
        String currentUser = null;

        System.out.println("Connected to MiniMail server");
        
        
        Runnable safeReadExit = () -> {
            System.out.println("Server disconnected. Exiting...");
            try { socket.close(); } catch (IOException ignored) {}
            System.exit(0);
        };
        
        Thread disconnectChecker = new Thread(() -> {
            while (true) {
                try {
                    if (socket.isClosed() || !socket.isConnected()) {
                        System.out.println("\nServer disconnected. Exiting...");
                        System.exit(0);
                    }
                    Thread.sleep(1000); // check every 1 second
                } catch (InterruptedException e) { break; }
            }
        });
        disconnectChecker.setDaemon(true);
        disconnectChecker.start();



        while (true) {
            if (currentUser == null) {
                System.out.println("===== Main Menu =====");
                System.out.println("1. Register\n2. Login\n3. Exit");
                System.out.print("Enter choice: ");
                String choice = sc.nextLine();
                JsonObject request = new JsonObject();

                switch (choice) {
                    case "1":
                        request.addProperty("cmd", Protocol.REGISTER);
                        System.out.print("Username: "); request.addProperty("username", sc.nextLine());
                        System.out.print("Password: "); request.addProperty("password", sc.nextLine());
                        out.println(gson.toJson(request));
                        break;

                    case "2": // Login
                        request.addProperty("cmd", Protocol.LOGIN);
                        System.out.print("Username: ");
                        String uname = sc.nextLine();
                        request.addProperty("username", uname);
                        System.out.print("Password: ");
                        request.addProperty("password", sc.nextLine());
                        out.println(gson.toJson(request));

                        String responseLine = in.readLine();
                        if (responseLine == null) safeReadExit.run();
                        JsonObject response = gson.fromJson(responseLine, JsonObject.class);
                        System.out.println(response.get("msg").getAsString());

                        if ("OK".equals(response.get("status").getAsString()) &&
                            "Login successful".equals(response.get("msg").getAsString())) {
                            currentUser = uname;
                        }
                        break;

                    case "3":
                        System.out.println("Exiting...");
                        socket.close();
                        return;

                    default:
                        System.out.println("Invalid choice");
                }
            } else {
                System.out.println("===== Menu =====");
                System.out.println("1. Send Message\n2. Inbox\n3. Read Message\n4. Logout\n5. View Sent Messages");
                System.out.print("Enter choice: ");
                String choice = sc.nextLine();
                JsonObject request = new JsonObject();

                switch (choice) {
                    case "1": // Send with confirmation
                        request.addProperty("cmd", Protocol.SEND);
                        request.addProperty("from", currentUser);
                        System.out.print("To: "); request.addProperty("to", sc.nextLine());
                        System.out.print("Subject: "); request.addProperty("subject", sc.nextLine());
                        System.out.print("Body: "); request.addProperty("body", sc.nextLine());
                        System.out.print("Send this message? (yes/no): ");
                        if (sc.nextLine().equalsIgnoreCase("yes")) {
                            out.println(gson.toJson(request));
                            String sendResp = in.readLine();
                            if (sendResp == null) safeReadExit.run();
                            JsonObject sendObj = gson.fromJson(sendResp, JsonObject.class);
                            System.out.println(sendObj.get("msg").getAsString());
                        } else System.out.println("Message canceled.");
                        break;

                    case "2": // Inbox
                        request.addProperty("cmd", Protocol.GET_INBOX);
                        request.addProperty("username", currentUser);
                        out.println(gson.toJson(request));
                        String inboxJson = in.readLine();
                        if (inboxJson == null) safeReadExit.run();
                        Message[] inbox = gson.fromJson(inboxJson, Message[].class);
                        if (inbox == null || inbox.length == 0) System.out.println("Inbox empty.");
                        else {
                            System.out.println("===== Inbox =====");
                            for (Message m : inbox)
                                System.out.printf("ID:%d From:%s Subject:%s Timestamp:%s%n",
                                        m.getId(), m.getFromUser(), m.getSubject(), m.getTimestamp());
                        }
                        break;

                    case "3": // Read message
                        request.addProperty("cmd", Protocol.READ);
                        System.out.print("Enter Message ID: "); request.addProperty("id", Integer.parseInt(sc.nextLine()));
                        out.println(gson.toJson(request));
                        String msgJson = in.readLine();
                        if (msgJson == null) safeReadExit.run();
                        Message msg = gson.fromJson(msgJson, Message.class);
                        if (msg != null) {
                            System.out.println("From: " + msg.getFromUser());
                            System.out.println("Subject: " + msg.getSubject());
                            System.out.println("Body: " + msg.getBody());
                            System.out.println("Timestamp: " + msg.getTimestamp());
                        } else System.out.println("Message not found.");
                        break;

                    case "4": // Logout
                        request.addProperty("cmd", Protocol.LOGOUT);
                        out.println(gson.toJson(request));
                        String logoutMsg = in.readLine();
                        if (logoutMsg == null) safeReadExit.run();
                        System.out.println(logoutMsg);
                        currentUser = null;
                        break;

                    case "5": // View sent messages
                        request.addProperty("cmd", Protocol.GET_SENT);
                        request.addProperty("username", currentUser);
                        out.println(gson.toJson(request));
                        String sentJson = in.readLine();
                        if (sentJson == null) safeReadExit.run();
                        Message[] sent = gson.fromJson(sentJson, Message[].class);
                        if (sent == null || sent.length == 0) System.out.println("No sent messages.");
                        else {
                            System.out.println("===== Sent Messages =====");
                            for (Message m : sent)
                                System.out.printf("ID:%d To:%s Subject:%s Body:%s Timestamp:%s%n",
                                        m.getId(), m.getToUser(), m.getSubject(), m.getBody(), m.getTimestamp());
                        }
                        break;

                    default:
                        System.out.println("Invalid choice");
                }
            }
        }
    }
}

