package de.luh.vss.chat.server;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.PriorityQueue;

package de.luh.vss.chat.server;

import de.luh.vss.chat.common.Message;
import de.luh.vss.chat.common.Message.ChatMessage;
import de.luh.vss.chat.common.Message.RegisterRequest;
import de.luh.vss.chat.common.Message.RegisterResponse;
import de.luh.vss.chat.common.Message.ErrorResponse;
import de.luh.vss.chat.common.User.UserId;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.HashMap;
import java.util.Map;

public class ChatServer {

    private static final int PORT = 12345;
    private final Map<UserId, Socket> registeredUsers = new HashMap<>();
    private final Map<String, ChatMessage> globalMessageCache = new HashMap<>();

    public static void main(String[] args) {
        try {
            new ChatServer().start();
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    public void start() throws IOException {
        try (ServerSocket serverSocket = new ServerSocket(PORT)) {
            System.out.println("Chat server started on port " + PORT);

            while (true) {
                Socket clientSocket = serverSocket.accept();
                new Thread(() -> handleClient(clientSocket)).start();
            }
        }
    }

    private void handleClient(Socket clientSocket) {
        try (DataInputStream in = new DataInputStream(clientSocket.getInputStream());
             DataOutputStream out = new DataOutputStream(clientSocket.getOutputStream())) {

            Message message = Message.parse(in);

            if (message instanceof RegisterRequest registerRequest) {
                handleRegister(registerRequest, out, clientSocket);
            } else if (message instanceof ChatMessage chatMessage) {
                handleChatMessage(chatMessage);
            } else {
                out.writeInt(new ErrorResponse("Unknown message type").getMessageType().msgType());
            }

        } catch (IOException | ReflectiveOperationException e) {
            e.printStackTrace();
        }
    }

    private void handleRegister(RegisterRequest registerRequest, DataOutputStream out, Socket clientSocket) throws IOException {
        UserId userId = registerRequest.getUserId();
        if (!registeredUsers.containsKey(userId)) {
            registeredUsers.put(userId, clientSocket);
            System.out.println("Registered user: " + userId.id());
            new RegisterResponse().toStream(out);
        } else {
            new ErrorResponse("User already registered").toStream(out);
        }
    }

    private void handleChatMessage(ChatMessage chatMessage) {
        String messageId = chatMessage.getRecipient().id() + "-" + System.currentTimeMillis();
        globalMessageCache.put(messageId, chatMessage);

        // Forward the message to the recipient if they're online
        Socket recipientSocket = registeredUsers.get(chatMessage.getRecipient());
        if (recipientSocket != null) {
            try (DataOutputStream out = new DataOutputStream(recipientSocket.getOutputStream())) {
                chatMessage.toStream(out);
                System.out.println("Forwarded message: " + chatMessage.getMessage());
            } catch (IOException e) {
                e.printStackTrace();
            }
        }
    }

    public Map<String, ChatMessage> getGlobalMessageCache() {
        return globalMessageCache;
    }
}