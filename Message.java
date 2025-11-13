import java.io.Serializable;
import java.time.LocalDateTime;

public class Message implements Serializable {
    private static final long serialVersionUID = 1L;
    
    private String sender;
    private String recipient; // null for broadcast messages
    private String encryptedContent;
    private LocalDateTime timestamp;
    private MessageType type;
    
    public enum MessageType {
        JOIN, LEAVE, DIRECT_MESSAGE, GROUP_MESSAGE
    }
    
    public Message(String sender, String recipient, String encryptedContent, MessageType type) {
        this.sender = sender;
        this.recipient = recipient;
        this.encryptedContent = encryptedContent;
        this.type = type;
        this.timestamp = LocalDateTime.now();
    }
    
    // Getters and setters
    public String getSender() { return sender; }
    public void setSender(String sender) { this.sender = sender; }
    
    public String getRecipient() { return recipient; }
    public void setRecipient(String recipient) { this.recipient = recipient; }
    
    public String getEncryptedContent() { return encryptedContent; }
    public void setEncryptedContent(String encryptedContent) { this.encryptedContent = encryptedContent; }
    
    public LocalDateTime getTimestamp() { return timestamp; }
    public void setTimestamp(LocalDateTime timestamp) { this.timestamp = timestamp; }
    
    public MessageType getType() { return type; }
    public void setType(MessageType type) { this.type = type; }
    
    @Override
    public String toString() {
        return String.format("[%s] %s -> %s: %s", 
                           timestamp, sender, recipient != null ? recipient : "ALL", type);
    }
}