import java.io.*;
import java.net.*;
import java.util.*;
import java.util.concurrent.*;
import javax.crypto.SecretKey;

public class Server {
    private static final int PORT = 8080;
    private static final String SHARED_KEY = "MySecretChatKey123456789012345"; // 32 chars for AES-256
    
    private ServerSocket serverSocket;
    private Map<String, ClientHandler> clients;
    private SecretKey encryptionKey;
    private ExecutorService executor;
    private volatile boolean running;
    
    public Server() {
        clients = new ConcurrentHashMap<>();
        executor = Executors.newCachedThreadPool();
        encryptionKey = AESUtil.getKeyFromString(SHARED_KEY);
    }
    
    public void start() {
        try {
            serverSocket = new ServerSocket(PORT);
            running = true;
            System.out.println("🚀 Server started on port " + PORT);
            System.out.println("📡 Waiting for clients...");
            
            while (running) {
                try {
                    Socket clientSocket = serverSocket.accept();
                    System.out.println("🔌 New client connected: " + clientSocket.getInetAddress());
                    
                    ClientHandler clientHandler = new ClientHandler(clientSocket);
                    executor.submit(clientHandler);
                    
                } catch (IOException e) {
                    if (running) {
                        System.err.println("❌ Error accepting client: " + e.getMessage());
                    }
                }
            }
        } catch (IOException e) {
            System.err.println("❌ Server error: " + e.getMessage());
        }
    }
    
    public void stop() {
        running = false;
        try {
            if (serverSocket != null && !serverSocket.isClosed()) {
                serverSocket.close();
            }
            executor.shutdown();
        } catch (IOException e) {
            System.err.println("❌ Error stopping server: " + e.getMessage());
        }
    }
    
    private void broadcastMessage(Message message, String senderUsername) {
        for (Map.Entry<String, ClientHandler> entry : clients.entrySet()) {
            if (!entry.getKey().equals(senderUsername)) {
                entry.getValue().sendMessage(message);
            }
        }
    }
    
    private void sendDirectMessage(Message message, String recipient) {
        ClientHandler recipientHandler = clients.get(recipient);
        if (recipientHandler != null) {
            recipientHandler.sendMessage(message);
        }
    }
    
    private class ClientHandler implements Runnable {
        private Socket socket;
        private ObjectInputStream input;
        private ObjectOutputStream output;
        private String username;
        
        public ClientHandler(Socket socket) {
            this.socket = socket;
        }
        
        @Override
        public void run() {
            try {
                output = new ObjectOutputStream(socket.getOutputStream());
                input = new ObjectInputStream(socket.getInputStream());
                
                // Get username
                username = (String) input.readObject();
                clients.put(username, this);
                
                System.out.println("👤 " + username + " joined the chat");
                
                // Notify others about new user
                String joinMsg = AESUtil.encrypt(username + " joined the chat", encryptionKey);
                Message joinMessage = new Message("SERVER", null, joinMsg, Message.MessageType.JOIN);
                broadcastMessage(joinMessage, username);
                
                // Handle messages
                Message message;
                while (running && (message = (Message) input.readObject()) != null) {
                    handleMessage(message);
                }
                
            } catch (Exception e) {
                System.err.println("❌ Error handling client " + username + ": " + e.getMessage());
            } finally {
                cleanup();
            }
        }
        
        private void handleMessage(Message message) {
            try {
                String decryptedMsg = AESUtil.decrypt(message.getEncryptedContent(), encryptionKey);
                System.out.println(" Message from " + message.getSender() + ": " + message.getType() + ": " + decryptedMsg);
                
                if (message.getType() == Message.MessageType.GROUP_MESSAGE) {
                    broadcastMessage(message, message.getSender());
                } else if (message.getType() == Message.MessageType.DIRECT_MESSAGE) {
                    sendDirectMessage(message, message.getRecipient());
                }
                
            } catch (Exception e) {
                System.err.println("❌ Error handling message: " + e.getMessage());
            }
        }
        
        public void sendMessage(Message message) {
            try {
                output.writeObject(message);
                output.flush();
            } catch (IOException e) {
                System.err.println("❌ Error sending message to " + username + ": " + e.getMessage());
                cleanup();
            }
        }
        
        private void cleanup() {
            try {
                if (username != null) {
                    clients.remove(username);
                    System.out.println("👋 " + username + " left the chat");
                    
                    // Notify others about user leaving
                    String leaveMsg = AESUtil.encrypt(username + " left the chat", encryptionKey);
                    Message leaveMessage = new Message("SERVER", null, leaveMsg, Message.MessageType.LEAVE);
                    broadcastMessage(leaveMessage, username);
                }
                
                if (input != null) input.close();
                if (output != null) output.close();
                if (socket != null) socket.close();
                
            } catch (Exception e) {
                System.err.println("❌ Error cleaning up client: " + e.getMessage());
            }
        }
    }
    
    public static void main(String[] args) {
        Server server = new Server();
        
        // Handle graceful shutdown
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            System.out.println("\n🛑 Shutting down server...");
            server.stop();
        }));
        
        server.start();
    }
}