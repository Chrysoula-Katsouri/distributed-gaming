package worker;

import common.models.BetResult;
import common.models.Game;
import common.protocol.Message;
import common.protocol.MessageType;
import common.protocol.Protocol;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.IOException;
import java.net.Socket;

/**
 * Handles requests from the Master server.
 * Each connection from the Master gets its own handler thread.
 *
 * Processes: ADD_GAME, REMOVE_GAME, MODIFY_GAME, SEARCH_REQUEST,
 * PLAY_REQUEST, RATE_GAME, ADD_BALANCE, PROFIT_BY_PROVIDER, PROFIT_BY_PLAYER
 */
public class MasterRequestHandler implements Runnable {
    private final Socket masterSocket;
    private final GameStore gameStore;
    private final BetProcessor betProcessor;
    private final String srgHost;
    private final int srgPort;

    // One SRG client per game (lazy initialized)
    private final java.util.HashMap<String, SRGClient> srgClients;

    public MasterRequestHandler(Socket masterSocket, GameStore gameStore,
                                BetProcessor betProcessor,
                                String srgHost, int srgPort) {
        this.masterSocket = masterSocket;
        this.gameStore = gameStore;
        this.betProcessor = betProcessor;
        this.srgHost = srgHost;
        this.srgPort = srgPort;
        this.srgClients = new java.util.HashMap<>();
    }

    @Override
    public void run() {
        try {
            System.out.println("[Worker] Master connected from " + masterSocket.getInetAddress());

            // Keep processing messages until connection closes
            while (!masterSocket.isClosed()) {
                Message request = Protocol.receiveMessage(masterSocket);
                Message response = handleRequest(request);

                if (response != null) {
                    Protocol.sendMessage(masterSocket, response);
                }
            }
        } catch (IOException e) {
            System.out.println("[Worker] Master disconnected: " + e.getMessage());
        } finally {
            // Clean up SRG clients
            for (SRGClient client : srgClients.values()) {
                client.close();
            }
            try {
                masterSocket.close();
            } catch (IOException e) {
                // ignore
            }
        }
    }

    private Message handleRequest(Message request) {
        MessageType type = request.getType();
        JSONObject payload = request.getPayload();

        switch (type) {
            case ADD_GAME:
                return handleAddGame(payload);
            case REMOVE_GAME:
                return handleRemoveGame(payload);
            case MODIFY_GAME:
                return handleModifyGame(payload);
            case SEARCH_REQUEST:
            case MAP_REQUEST:
                return handleSearch(payload);
            case PLAY_REQUEST:
                return handlePlay(payload);
            case RATE_GAME:
                return handleRate(payload);
            case ADD_BALANCE:
                return handleAddBalance(payload);
            case PROFIT_BY_PROVIDER:
                return handleProfitByProvider(payload);
            case PROFIT_BY_PLAYER:
                return handleProfitByPlayer(payload);
            default:
                System.out.println("[Worker] Unknown request type: " + type);
                return null;
        }
    }

    private Message handleAddGame(JSONObject payload) {
        Game game = new Game(payload);
        gameStore.addGame(game);

        // Initialize SRG client for this game
        try {
            SRGClient srgClient = new SRGClient(srgHost, srgPort,
                    game.getGameName(), game.getHashKey());
            srgClient.connect();
            srgClients.put(game.getGameName(), srgClient);
        } catch (IOException e) {
            System.out.println("[Worker] Failed to connect SRG for game "
                    + game.getGameName() + ": " + e.getMessage());
        }

        JSONObject response = new JSONObject();
        response.put("status", "OK");
        response.put("gameName", game.getGameName());
        return new Message(MessageType.ADD_GAME, response);
    }

    private Message handleRemoveGame(JSONObject payload) {
        String gameName = payload.getString("gameName");
        gameStore.removeGame(gameName);

        // Close SRG client for this game
        SRGClient client = srgClients.remove(gameName);
        if (client != null) client.close();

        JSONObject response = new JSONObject();
        response.put("status", "OK");
        response.put("gameName", gameName);
        return new Message(MessageType.REMOVE_GAME, response);
    }

    private Message handleModifyGame(JSONObject payload) {
        String gameName = payload.getString("gameName");
        String newRiskLevel = payload.getString("riskLevel");
        gameStore.modifyGameRisk(gameName, newRiskLevel);

        JSONObject response = new JSONObject();
        response.put("status", "OK");
        response.put("gameName", gameName);
        return new Message(MessageType.MODIFY_GAME, response);
    }

    private Message handleSearch(JSONObject filters) {
        // This is the MAP function: filter games on this worker
        JSONArray matchingGames = gameStore.searchGames(filters);

        JSONObject response = new JSONObject();
        response.put("games", matchingGames);
        return new Message(MessageType.MAP_RESPONSE, response);
    }

    private Message handlePlay(JSONObject payload) {
        String gameName = payload.getString("gameName");
        String playerId = payload.getString("playerId");
        double betAmount = payload.getDouble("betAmount");

        SRGClient srgClient = srgClients.get(gameName);
        JSONObject response = new JSONObject();

        if (srgClient == null) {
            response.put("status", "ERROR");
            response.put("message", "No SRG client for game: " + gameName);
            return new Message(MessageType.PLAY_RESPONSE, response);
        }

        BetResult result = betProcessor.processBet(gameName, playerId, betAmount, srgClient);

        if (result != null) {
            response.put("status", "OK");
            response.put("result", result.toJson());
        } else {
            response.put("status", "ERROR");
            response.put("message", "Bet failed. Check balance or game limits.");
        }

        return new Message(MessageType.PLAY_RESPONSE, response);
    }

    private Message handleRate(JSONObject payload) {
        String gameName = payload.getString("gameName");
        int rating = payload.getInt("rating");
        gameStore.rateGame(gameName, rating);

        JSONObject response = new JSONObject();
        response.put("status", "OK");
        return new Message(MessageType.RATE_GAME, response);
    }

    private Message handleAddBalance(JSONObject payload) {
        String playerId = payload.getString("playerId");
        double amount = payload.getDouble("amount");
        gameStore.addPlayerBalance(playerId, amount);

        JSONObject response = new JSONObject();
        response.put("status", "OK");
        response.put("newBalance", gameStore.getOrCreatePlayer(playerId).getBalance());
        return new Message(MessageType.ADD_BALANCE, response);
    }

    private Message handleProfitByProvider(JSONObject payload) {
        String providerName = payload.getString("providerName");
        JSONArray profits = gameStore.getProfitByProvider(providerName);

        JSONObject response = new JSONObject();
        response.put("profits", profits);
        return new Message(MessageType.MAP_RESPONSE, response);
    }

    private Message handleProfitByPlayer(JSONObject payload) {
        String playerId = payload.getString("playerId");
        JSONObject playerProfit = gameStore.getProfitByPlayer(playerId);

        JSONObject response = new JSONObject();
        response.put("playerProfit", playerProfit);
        return new Message(MessageType.MAP_RESPONSE, response);
    }
}
