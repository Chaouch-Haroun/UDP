package de.luh.vss.chat.client;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.net.Socket;
import java.util.PriorityQueue;
import java.util.Scanner;
import java.util.Timer;
import java.util.TimerTask;


public class ChatClient {

    private static final String SERVER_ADDRESS = "localhost";
    private static final int SERVER_PORT = 12345;
    private static final long TTL = 5000; 
    private boolean isOnline = true; // Connection status
    
    
    public static void main(String[] args) {
   	 try {
            ChatClient client = new ChatClient();
            //client.runTests();
            client.startClient();
        } catch (Exception e) {
            e.printStackTrace();
        }
   }
               
    private PriorityQueue<Message> messageQueue = new PriorityQueue<>((m1, m2) -> {
        if (m1.priority == m2.priority) {
            return Long.compare(m1.timestamp, m2.timestamp); // Order by timestamp within the same priority
        }
        return m2.priority - m1.priority ; // High priority first
    });
    

    // Simulate sending a message
    public void sendMessage(Message message) {
        if (isOnline) {
            try {
                sendToServer(message); // Try sending the message to the server
            } catch (IOException e) {
                System.out.println("Failed to send message. Going offline...");
                isOnline = false; // Switch to offline mode
                messageQueue.add(message); // Buffer the message
            }
        } else {
            System.out.println("Client is offline. Buffering message: " + message.content);
            messageQueue.add(message);
        }
    }

    // Simulate reconnection
    public void simulateReconnection() {
        try {
            System.out.println("Simulating reconnection... Please wait.");
            Thread.sleep(3000); // Wait 3 seconds for reconnection
            isOnline = true;
            System.out.println("Reconnected to the server. Processing buffered messages...");
            while (!messageQueue.isEmpty()) {
                Message bufferedMessage = messageQueue.poll();
                try {
                    sendToServer(bufferedMessage); // Ensure that messages are actually sent to the server
                    System.out.println("Sent buffered message: " + bufferedMessage.content);
                } catch (IOException e) {
                    System.out.println("Failed to send buffered message. Re-buffering...");
                    messageQueue.add(bufferedMessage);
                    break; // Stop processing if reconnection fails again
                }
            }
        } catch (InterruptedException e) {
            System.err.println("Reconnection was interrupted.");
        }
    }

    
    private void processAndSendMessages(DataOutputStream out, DataInputStream in) throws IOException {
        while (!messageQueue.isEmpty()) {
            Message message = messageQueue.poll();
            out.writeUTF(message.content); // Send message
            out.writeInt(message.priority); // Send priority
            System.out.println("Sent: " + message.content);

            // Read response from server
            String serverResponse = in.readUTF();
            System.out.println("Server response: " + serverResponse);
        }
    }
    
    // Mock server communication
    private void sendToServer(Message message) throws IOException {
        System.out.println("Processing: " + message.content + ", Priority: " + message.priority);
        // Simulate success or failure
        if (Math.random() > 0) { // chance of failure
            throw new IOException("Simulated connection failure");
        }
    }
    
    
    private void enqueueMessage(Message message) {
        if (System.currentTimeMillis() > message.timestamp + TTL) {
            System.out.println("Discarding expired message: " + message.content);
        } else {
            messageQueue.offer(message);
        }
    }
    
    public void runTests() throws IOException {
        System.out.println("Running automated tests...");

        // Connect to the server
        try (Socket socket = new Socket(SERVER_ADDRESS, SERVER_PORT);
             DataInputStream in = new DataInputStream(socket.getInputStream());
             DataOutputStream out = new DataOutputStream(socket.getOutputStream())) {

            // Test 1: Message Priority
            System.out.println("Test 1: Message Priority - Sending messages to the server.");
            enqueueMessage(new Message("Low Priority Message 1", 0, System.currentTimeMillis()));
            enqueueMessage(new Message("High Priority Message 1", 1, System.currentTimeMillis()));
            enqueueMessage(new Message("Low Priority Message 2", 0, System.currentTimeMillis()));
            enqueueMessage(new Message("High Priority Message 2", 1, System.currentTimeMillis()));
            
            processAndSendMessages(out, in); // Send messages to the server and validate responses

            // Test 2: Message Expiry
            System.out.println("Test 2: Message Expiry - Sending expired message to the server.");
            enqueueMessage(new Message("Expiring Message", 0, System.currentTimeMillis() - TTL - 1));
            processAndSendMessages(out, in); // Send expired messages to the server (should not be sent)

            // Test 3: Offline Buffering
            System.out.println("Test 3: Offline Buffering - Simulating offline state and buffering messages.");
            isOnline = false; // Simulate offline state
            sendMessage(new Message("Buffered High Priority", 1, System.currentTimeMillis()));
            sendMessage(new Message("Buffered Low Priority", 0, System.currentTimeMillis()));
            System.out.println("Messages buffered while offline.");

            simulateReconnection(); // Wait for reconnection
            processAndSendMessages(out, in);
            System.out.println("Test 3: Offline Buffering - Sending buffered messages to the server.");
            processAndSendMessages(out, in); // Process buffered messages and send to the server

        } catch (IOException e) {
            e.printStackTrace();
        }

        System.out.println("Automated tests completed.");
    }
    
    public void startClient() {
        try (Socket socket = new Socket(SERVER_ADDRESS, SERVER_PORT);
             DataInputStream in = new DataInputStream(socket.getInputStream());
             DataOutputStream out = new DataOutputStream(socket.getOutputStream());
             Scanner scanner = new Scanner(System.in)) {

            System.out.println("Connected to the server. Type your messages below:");

            Thread readerThread = new Thread(() -> {
                try {
                    while (true) {
                        String serverResponse = in.readUTF(); // Read server response
                        System.out.println(serverResponse);
                    }
                } catch (IOException e) {
                    System.out.println("Connection to the server lost.");
                }
            });

            readerThread.start();

            while (true) {
            	System.out.println("");
                System.out.print("Enter your message: ");
                String message = scanner.nextLine();
                System.out.println("");
                System.out.print("Enter priority (0 = Low, 1 = High): ");
                System.out.println("");
                int priority = scanner.nextInt();
                scanner.nextLine(); // Clear the newline
                out.writeUTF(message); // Send message
                out.writeInt(priority); // Send priority
            }
        } catch (IOException e) {
            e.printStackTrace();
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
