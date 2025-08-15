package de.luh.vss.chat.server;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.PriorityQueue;

public class ChatServer {

    private static final int PORT = 12345;
    private static final int MESSAGE_EXPIRY_TIME = 10_000; // 10 seconds

    private PriorityQueue<Message> messageQueue = new PriorityQueue<>((m1, m2) -> {
        if (m1.priority == m2.priority) {
            return Long.compare(m1.timestamp, m2.timestamp); // Order by timestamp within the same priority
        }
        return m2.priority - m1.priority ; // High priority first
    });

    public static void main(String[] args) {
        new ChatServer().startServer();
    }

    public void startServer() {
        try (ServerSocket serverSocket = new ServerSocket(PORT)) {
            System.out.println("Server is running on port " + PORT);

            while (true) {
                Socket clientSocket = serverSocket.accept();
                System.out.println("Client connected: " + clientSocket.getInetAddress());

                new Thread(() -> handleClient(clientSocket)).start();
            }
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    private void handleClient(Socket clientSocket) {
        try (DataInputStream in = new DataInputStream(clientSocket.getInputStream());
             DataOutputStream out = new DataOutputStream(clientSocket.getOutputStream())) {

            while (true) {
                String clientMessage = in.readUTF(); // Read message from client
                int priority = in.readInt(); // Read priority from client

                long timestamp = System.currentTimeMillis();
                messageQueue.offer(new Message(clientMessage, priority, timestamp));

                processMessages(out);
            }
        } catch (IOException e) {
            System.out.println("Client disconnected: " + e.getMessage());
        }
    }

    private void processMessages(DataOutputStream out) throws IOException {
        long currentTime = System.currentTimeMillis();

        while (!messageQueue.isEmpty()) {
            Message message = messageQueue.peek();

            if (currentTime - message.timestamp > MESSAGE_EXPIRY_TIME) {
            	System.out.println("Discarding expired message: " + message.content);
                messageQueue.poll(); // Remove expired message
                continue;
            }

            messageQueue.poll(); // Process the message
            String response = "[Server Response] " + message.content;
            out.writeUTF(response);
        }
    }

    private static class Message {
        String content;
        int priority; // 1 = high priority, 0 = low priority
        long timestamp;

        public Message(String content, int priority, long timestamp) {
            this.content = content;
            this.priority = priority;
            this.timestamp = timestamp;
        }
    }
}
