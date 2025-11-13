package common;

public class Message {
    private int id;
    private String fromUser;
    private String toUser;
    private String subject;
    private String body;
    private String timestamp; // as String for easier JSON handling

    public Message(int id, String fromUser, String toUser, String subject, String body, String timestamp) {
        this.id = id;
        this.fromUser = fromUser;
        this.toUser = toUser;
        this.subject = subject;
        this.body = body;
        this.timestamp = timestamp;
    }

    // Getters
    public int getId() { return id; }
    public String getFromUser() { return fromUser; }
    public String getToUser() { return toUser; }
    public String getSubject() { return subject; }
    public String getBody() { return body; }
    public String getTimestamp() { return timestamp; }

    // Setters
    public void setId(int id) { this.id = id; }
    public void setFromUser(String fromUser) { this.fromUser = fromUser; }
    public void setToUser(String toUser) { this.toUser = toUser; }
    public void setSubject(String subject) { this.subject = subject; }
    public void setBody(String body) { this.body = body; }
    public void setTimestamp(String timestamp) { this.timestamp = timestamp; }
}

