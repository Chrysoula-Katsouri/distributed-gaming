package manager;

import common.protocol.Message;
import common.protocol.MessageType;
import common.protocol.Protocol;

import org.json.JSONObject;

import java.io.IOException;
import java.net.Socket;

/**
 * TCP client that connects to the Master server.
 * Sends manager commands and receives responses.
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
        System.out.println("[Manager] Connected to Master at " + host + ":" + port);
    }

    /**
     * Send a message to Master and wait for response.
     */
    public Message sendAndReceive(Message message) throws IOException {
        Protocol.sendMessage(socket, message);
        return Protocol.receiveMessage(socket);
    }

    /**
     * Add a game by sending its JSON to the Master.
     */
    public Message addGame(JSONObject gameJson) throws IOException {
        Message request = new Message(MessageType.ADD_GAME, gameJson);
        return sendAndReceive(request);
    }

    /**
     * Remove a game by name.
     */
    public Message removeGame(String gameName) throws IOException {
        JSONObject payload = new JSONObject();
        payload.put("gameName", gameName);
        Message request = new Message(MessageType.REMOVE_GAME, payload);
        return sendAndReceive(request);
    }

    /**
     * Modify a game's risk level.
     */
    public Message modifyGameRisk(String gameName, String newRiskLevel) throws IOException {
        JSONObject payload = new JSONObject();
        payload.put("gameName", gameName);
        payload.put("riskLevel", newRiskLevel);
        Message request = new Message(MessageType.MODIFY_GAME, payload);
        return sendAndReceive(request);
    }

    /**
     * Query profit/loss by provider (MapReduce).
     */
    public Message getProfitByProvider(String providerName) throws IOException {
        JSONObject payload = new JSONObject();
        payload.put("providerName", providerName);
        Message request = new Message(MessageType.PROFIT_BY_PROVIDER, payload);
        return sendAndReceive(request);
    }

    /**
     * Query profit/loss by player (MapReduce).
     */
    public Message getProfitByPlayer(String playerId) throws IOException {
        JSONObject payload = new JSONObject();
        payload.put("playerId", playerId);
        Message request = new Message(MessageType.PROFIT_BY_PLAYER, payload);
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