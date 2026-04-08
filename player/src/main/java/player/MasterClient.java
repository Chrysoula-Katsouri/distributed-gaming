package player;

import common.protocol.Message;
import common.protocol.MessageType;
import common.protocol.Protocol;

import org.json.JSONObject;

import java.io.IOException;
import java.net.Socket;

/**
 * TCP client that connects to Master for player operations.
 */
public class MasterClient {
    private final String host;
    private final int port;
    private Socket socket;

    public MasterClient(String host, int port) {
        this.host = host;
        this.port = port;
    }

    public void connect() throws IOException {
        socket = new Socket(host, port);
        System.out.println("[Player] Connected to Master at " + host + ":" + port);
    }

    public Message sendAndReceive(Message message) throws IOException {
        Protocol.sendMessage(socket, message);
        return Protocol.receiveMessage(socket);
    }

    /**
     * Search for games with filters.
     */
    public Message searchGames(String riskLevel, String betCategory,
                               int minStars) throws IOException {
        JSONObject payload = new JSONObject();
        if (!riskLevel.isEmpty()) payload.put("riskLevel", riskLevel);
        if (!betCategory.isEmpty()) payload.put("betCategory", betCategory);
        if (minStars > 0) payload.put("minStars", minStars);

        Message request = new Message(MessageType.SEARCH_REQUEST, payload);
        return sendAndReceive(request);
    }

    /**
     * Play a bet on a specific game.
     */
    public Message play(String gameName, String playerId,
                        double betAmount) throws IOException {
        JSONObject payload = new JSONObject();
        payload.put("gameName", gameName);
        payload.put("playerId", playerId);
        payload.put("betAmount", betAmount);

        Message request = new Message(MessageType.PLAY_REQUEST, payload);
        return sendAndReceive(request);
    }

    /**
     * Add balance (tokens) to player account.
     */
    public Message addBalance(String playerId, double amount) throws IOException {
        JSONObject payload = new JSONObject();
        payload.put("playerId", playerId);
        payload.put("amount", amount);

        Message request = new Message(MessageType.ADD_BALANCE, payload);
        return sendAndReceive(request);
    }

    /**
     * Rate a game with stars (1-5).
     */
    public Message rateGame(String gameName, int rating) throws IOException {
        JSONObject payload = new JSONObject();
        payload.put("gameName", gameName);
        payload.put("rating", rating);

        Message request = new Message(MessageType.RATE_GAME, payload);
        return sendAndReceive(request);
    }

    public void close() {
        try {
            if (socket != null) socket.close();
        } catch (IOException e) {
            // ignore
        }
    }
}