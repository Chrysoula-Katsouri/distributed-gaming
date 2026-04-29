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

public class MasterRequestHandler implements Runnable {

    private final Socket masterSocket;
    private final GameStore gameStore;
    private final BetProcessor betProcessor;
    private final SRGClientRegistry srgRegistry;

    public MasterRequestHandler(Socket masterSocket,
                                GameStore gameStore,
                                BetProcessor betProcessor,
                                SRGClientRegistry srgRegistry) {
        this.masterSocket = masterSocket;
        this.gameStore = gameStore;
        this.betProcessor = betProcessor;
        this.srgRegistry = srgRegistry;
    }

    @Override
    public void run() {
        try {
            System.out.println("[Worker] Master connected from " + masterSocket.getInetAddress());
            while (!masterSocket.isClosed()) {
                Message request = Protocol.receiveMessage(masterSocket);
                Message response = handleRequest(request);
                if (response != null) Protocol.sendMessage(masterSocket, response);
            }
        } catch (IOException e) {
            System.out.println("[Worker] Master disconnected: " + e.getMessage());
        } finally {
            try { masterSocket.close(); } catch (IOException ignored) {}
        }
    }

    private Message handleRequest(Message request) {
        JSONObject payload = request.getPayload();
        switch (request.getType()) {
            case ADD_GAME:           return handleAddGame(payload);
            case REMOVE_GAME:        return handleRemoveGame(payload);
            case MODIFY_GAME:        return handleModifyGame(payload);
            case SEARCH_REQUEST:
            case MAP_REQUEST:        return handleMapRequest(payload);
            case PLAY_REQUEST:       return handlePlay(payload);
            case RATE_GAME:          return handleRate(payload);
            case ADD_BALANCE:        return handleAddBalance(payload);
            case PROFIT_BY_PROVIDER: return handleProfitByProviderMap(payload);
            case PROFIT_BY_PLAYER:   return handleProfitByPlayerMap(payload);
            default:
                System.out.println("[Worker] Unknown type: " + request.getType());
                return null;
        }
    }

    // --- Game Management ---

    private Message handleAddGame(JSONObject payload) {
        Game game = new Game(payload);
        gameStore.addGame(game);
        srgRegistry.register(game.getGameName(), game.getHashKey());
        JSONObject resp = new JSONObject();
        resp.put("status", "OK");
        resp.put("gameName", game.getGameName());
        return new Message(MessageType.ADD_GAME, resp);
    }

    private Message handleRemoveGame(JSONObject payload) {
        String gameName = payload.getString("gameName");
        gameStore.removeGame(gameName);
        srgRegistry.remove(gameName);
        JSONObject resp = new JSONObject();
        resp.put("status", "OK");
        resp.put("gameName", gameName);
        return new Message(MessageType.REMOVE_GAME, resp);
    }

    private Message handleModifyGame(JSONObject payload) {
        String gameName = payload.getString("gameName");
        gameStore.modifyGameRisk(gameName, payload.getString("riskLevel"));
        JSONObject resp = new JSONObject();
        resp.put("status", "OK");
        resp.put("gameName", gameName);
        return new Message(MessageType.MODIFY_GAME, resp);
    }

    // --- MAP Requests → στέλνει αποτελέσματα απευθείας στον Reducer ---
    // Σημαντικό: προωθεί numWorkers, reduceType, masterHost, masterPort
    // που έστειλε ο MapReduceCoordinator, ώστε ο Reducer να ξέρει πού να στείλει το αποτέλεσμα

    private Message handleMapRequest(JSONObject payload) {
        String mapId       = payload.getString("mapId");
        String reducerHost = payload.getString("reducerHost");
        int reducerPort    = payload.getInt("reducerPort");

        JSONArray results = gameStore.searchGames(payload);
        sendToReducer(reducerHost, reducerPort, mapId, results, payload);

        JSONObject resp = new JSONObject(); resp.put("status", "OK");
        return new Message(MessageType.MAP_RESPONSE, resp);
    }

    private Message handleProfitByProviderMap(JSONObject payload) {
        String mapId       = payload.getString("mapId");
        String reducerHost = payload.getString("reducerHost");
        int reducerPort    = payload.getInt("reducerPort");

        JSONArray results = gameStore.getProfitByProvider(payload.getString("providerName"));
        sendToReducer(reducerHost, reducerPort, mapId, results, payload);

        JSONObject resp = new JSONObject(); resp.put("status", "OK");
        return new Message(MessageType.MAP_RESPONSE, resp);
    }

    private Message handleProfitByPlayerMap(JSONObject payload) {
        String mapId       = payload.getString("mapId");
        String reducerHost = payload.getString("reducerHost");
        int reducerPort    = payload.getInt("reducerPort");

        JSONObject profit = gameStore.getProfitByPlayer(payload.getString("playerId"));
        JSONArray results = new JSONArray();
        if (profit.length() > 0) results.put(profit);
        sendToReducer(reducerHost, reducerPort, mapId, results, payload);

        JSONObject resp = new JSONObject(); resp.put("status", "OK");
        return new Message(MessageType.MAP_RESPONSE, resp);
    }

    /**
     * Στέλνει map αποτελέσματα στον Reducer μέσω νέας TCP σύνδεσης.
     * Περιλαμβάνει όλα τα metadata που χρειάζεται ο Reducer:
     * numWorkers, reduceType, masterHost, masterPort
     */
    private void sendToReducer(String reducerHost, int reducerPort,
                               String mapId, JSONArray results,
                               JSONObject originalPayload) {
        try {
            Socket s = new Socket(reducerHost, reducerPort);
            JSONObject payload = new JSONObject();
            payload.put("mapId", mapId);
            payload.put("results", results);
            // Metadata που ο Reducer χρειάζεται για να ξέρει πότε είναι έτοιμος
            // και πού να στείλει το αποτέλεσμα
            payload.put("numWorkers",  originalPayload.getInt("numWorkers"));
            payload.put("reduceType",  originalPayload.getString("reduceType"));
            payload.put("masterHost",  originalPayload.getString("masterHost"));
            payload.put("masterPort",  originalPayload.getInt("masterPort"));
            Protocol.sendMessage(s, new Message(MessageType.MAP_RESPONSE, payload));
            s.close();
            System.out.println("[Worker] -> Reducer mapId=" + mapId + " count=" + results.length());
        } catch (IOException e) {
            System.out.println("[Worker] Failed to send to Reducer: " + e.getMessage());
        }
    }

    // --- Player Actions ---

    private Message handlePlay(JSONObject payload) {
        String gameName  = payload.getString("gameName");
        String playerId  = payload.getString("playerId");
        double betAmount = payload.getDouble("betAmount");

        SRGClient srgClient = srgRegistry.get(gameName);
        JSONObject resp = new JSONObject();

        if (srgClient == null) {
            resp.put("status", "ERROR");
            resp.put("message", "No SRG client for game: " + gameName);
            return new Message(MessageType.PLAY_RESPONSE, resp);
        }

        BetResult result = betProcessor.processBet(gameName, playerId, betAmount, srgClient);
        if (result != null) {
            resp.put("status", "OK");
            resp.put("result", result.toJson());
        } else {
            resp.put("status", "ERROR");
            resp.put("message", "Bet failed. Check balance or game limits.");
        }
        return new Message(MessageType.PLAY_RESPONSE, resp);
    }

    private Message handleRate(JSONObject payload) {
        gameStore.rateGame(payload.getString("gameName"), payload.getInt("rating"));
        JSONObject resp = new JSONObject(); resp.put("status", "OK");
        return new Message(MessageType.RATE_GAME, resp);
    }

    private Message handleAddBalance(JSONObject payload) {
        String playerId = payload.getString("playerId");
        double amount   = payload.getDouble("amount");
        gameStore.addPlayerBalance(playerId, amount);
        JSONObject resp = new JSONObject();
        resp.put("status", "OK");
        resp.put("newBalance", gameStore.getOrCreatePlayer(playerId).getBalance());
        return new Message(MessageType.ADD_BALANCE, resp);
    }
}