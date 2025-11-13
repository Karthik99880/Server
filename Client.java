import java.io.*;
import java.net.*;
import java.util.Scanner;
import javax.crypto.SecretKey;

public class Client {
    private static final String SERVER_HOST = "localhost";
    private static final int SERVER_PORT = 8080;
    private static final String SHARED_KEY = "MySecretChatKey123456789012345"; // Same as server
    
    private Socket socket;
    private ObjectOutputStream output;
    private ObjectInputStream input;
    private String username;
    private SecretKey encryptionKey;
    private volatile boolean running;
    
    public Client(String username) {
        this.username = username;
        this.encryptionKey = AESUtil.getKeyFromString(SHARED_KEY);
    }
    
    public void connect() {
        try {
            socket = new Socket(SERVER_HOST, SERVER_PORT);
            output = new ObjectOutputStream(socket.getOutputStream());
            input = new ObjectInputStream(socket.getInputStream());
            
            // Send username to server
            output.writeObject(username);
            output.flush();
            
            running = true;
            System.out.println("🔐 Connected to encrypted chat server!");
            System.out.println("💬 Type '/help' for commands");
            System.out.println("📝 Start typing messages...\n");
            
            // Start message receiver thread
            Thread messageReceiver = new Thread(this::receiveMessages);
            messageReceiver.start();
            
            // Handle user input
            handleUserInput();
            
        } catch (IOException e) {
            System.err.println("❌ Connection error: " + e.getMessage());
        }
    }
    
    private void receiveMessages() {
        try {
            Message message;
            while (running && (message = (Message) input.readObject()) != null) {
                handleReceivedMessage(message);
            }
        } catch (Exception e) {
            if (running) {
                System.err.println("❌ Error receiving messages: " + e.getMessage());
            }
        }
    }
    
    private void handleReceivedMessage(Message message) {
        try {
            String decryptedContent = AESUtil.decrypt(message.getEncryptedContent(), encryptionKey);
            
            switch (message.getType()) {
                case JOIN:
                    System.out.println("🟢 " + decryptedContent);
                    break;
                case LEAVE:
                    System.out.println("🔴 " + decryptedContent);
                    break;
                case GROUP_MESSAGE:
                    System.out.println("💬 " + message.getSender() + ": " + decryptedContent);
                    break;
                case DIRECT_MESSAGE:
                    System.out.println("📩 [DM] " + message.getSender() + ": " + decryptedContent);
                    break;
                default:
                    break;
            }
        } catch (Exception e) {
            System.err.println("❌ Error decrypting message: " + e.getMessage());
        }
    }
    
    private void handleUserInput() {
        Scanner scanner = new Scanner(System.in);
        String input;
        
        while (running && (input = scanner.nextLine()) != null) {
            if (input.trim().isEmpty()) continue;
            
            try {
                if (input.startsWith("/")) {
                    handleCommand(input);
                } else {
                    sendGroupMessage(input);
                }
            } catch (Exception e) {
                System.err.println("❌ Error sending message: " + e.getMessage());
            }
        }
        
        scanner.close();
    }
    
    private void handleCommand(String command) throws Exception {
        if (command.equals("/help")) {
            printHelp();
        } else if (command.equals("/quit") || command.equals("/exit")) {
            disconnect();
        } else if (command.startsWith("/dm ")) {
            handleDirectMessage(command);
        } else {
            System.out.println("❓ Unknown command. Type '/help' for available commands.");
        }
    }
    
    private void handleDirectMessage(String command) throws Exception {
        String[] parts = command.split(" ", 3);
        if (parts.length < 3) {
            System.out.println("❓ Usage: /dm <username> <message>");
            return;
        }
        
        String recipient = parts[1];
        String messageText = parts[2];
        sendDirectMessage(recipient, messageText);
    }
    
    private void sendGroupMessage(String messageText) throws Exception {
        String encryptedContent = AESUtil.encrypt(messageText, encryptionKey);
        Message message = new Message(username, null, encryptedContent, Message.MessageType.GROUP_MESSAGE);
        output.writeObject(message);
        output.flush();
    }
    
    private void sendDirectMessage(String recipient, String messageText) throws Exception {
        String encryptedContent = AESUtil.encrypt(messageText, encryptionKey);
        Message message = new Message(username, recipient, encryptedContent, Message.MessageType.DIRECT_MESSAGE);
        output.writeObject(message);
        output.flush();
        System.out.println("📤 DM sent to " + recipient);
    }
    
    private void printHelp() {
        System.out.println("\n📋 Available Commands:");
        System.out.println("  /help          - Show this help message");
        System.out.println("  /dm <user> <msg> - Send direct message");
        System.out.println("  /quit or /exit - Leave the chat");
        System.out.println("  <message>      - Send group message");
        System.out.println();
    }
    
    public void disconnect() {
        running = false;
        try {
            if (output != null) output.close();
            if (input != null) input.close();
            if (socket != null) socket.close();
            System.out.println("👋 Disconnected from server");
        } catch (IOException e) {
            System.err.println("❌ Error disconnecting: " + e.getMessage());
        }
        System.exit(0);
    }
    
    public static void main(String[] args) {
        Scanner scanner = new Scanner(System.in);
        
        System.out.println("🔐 Encrypted Chat Client");
        System.out.println("========================");
        System.out.print("Enter your username: ");
        String username = scanner.nextLine().trim();
        
        if (username.isEmpty()) {
            System.out.println("❌ Username cannot be empty!");
            scanner.close();
            return;
        }
        
        Client client = new Client(username);
        
        // Handle graceful shutdown
        Runtime.getRuntime().addShutdownHook(new Thread(client::disconnect));
        
        client.connect();
        scanner.close();
    }
}