package gr.softeng.myapplication;

import gr.softeng.myapplication.common.protocol.Message;
import gr.softeng.myapplication.common.protocol.MessageType;
import gr.softeng.myapplication.common.protocol.Protocol;

import org.json.JSONObject;

import java.io.IOException;
import java.net.Socket;

/**
 * TCP client που συνδέεται στον Master server.
 *
 * ΣΗΜΑΝΤΙΚΟ: Όλες οι μέθοδοι κάνουν network I/O,
 * άρα ΠΡΕΠΕΙ να καλούνται από background thread (όχι UI thread).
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
    }

    public void close() {
        try {
            if (socket != null) socket.close();
        } catch (IOException ignored) {}
    }

    public Message sendAndReceive(Message message) throws Exception {
        Protocol.sendMessage(socket, message);
        return Protocol.receiveMessage(socket);
    }

    /** Search games με φίλτρα */
    public Message searchGames(String riskLevel, String betCategory, int minStars) throws Exception {
        JSONObject payload = new JSONObject();
        if (riskLevel != null && !riskLevel.isEmpty()) payload.put("riskLevel", riskLevel);
        if (betCategory != null && !betCategory.isEmpty()) payload.put("betCategory", betCategory);
        if (minStars > 0) payload.put("minStars", minStars);
        return sendAndReceive(new Message(MessageType.SEARCH_REQUEST, payload));
    }

    /** Play - ποντάρισμα */
    public Message play(String gameName, String playerId, double betAmount) throws Exception {
        JSONObject payload = new JSONObject();
        payload.put("gameName", gameName);
        payload.put("playerId", playerId);
        payload.put("betAmount", betAmount);
        return sendAndReceive(new Message(MessageType.PLAY_REQUEST, payload));
    }

    /** Add balance (tokens) */
    public Message addBalance(String playerId, double amount) throws Exception {
        JSONObject payload = new JSONObject();
        payload.put("playerId", playerId);
        payload.put("amount", amount);
        return sendAndReceive(new Message(MessageType.ADD_BALANCE, payload));
    }

    /** Rate a game (1-5 stars) */
    public Message rateGame(String gameName, int rating) throws Exception {
        JSONObject payload = new JSONObject();
        payload.put("gameName", gameName);
        payload.put("rating", rating);
        return sendAndReceive(new Message(MessageType.RATE_GAME, payload));
    }
}
