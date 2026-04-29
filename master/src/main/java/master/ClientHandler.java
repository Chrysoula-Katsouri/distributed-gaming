package master;

import common.protocol.Message;
import common.protocol.MessageType;
import common.protocol.Protocol;
import common.utils.HashUtils;

import org.json.JSONObject;

import java.io.IOException;
import java.net.Socket;
import java.util.List;

/**
 * Handles a single client connection (Manager, Player, or Reducer).
 *
 * ADD_GAME:
 *   1. notifySRGAddGame(): Master → SRG (SRG_ADD_GAME)
 *   2. Master → Worker (ADD_GAME, hash routing)
 *
 * REDUCE_RESPONSE (από Reducer):
 *   Αποθηκεύει αποτέλεσμα στο MapReduceResultStore ώστε
 *   ο MapReduceCoordinator να ξυπνήσει και να επιστρέψει.
 */
public class ClientHandler implements Runnable {

    private final Socket clientSocket;
    private final List<WorkerConnection> workers;
    private final MapReduceCoordinator mapReduceCoordinator;
    private final String srgHost;
    private final int srgPort;
    private final MapReduceResultStore resultStore;

    public ClientHandler(Socket clientSocket,
                         List<WorkerConnection> workers,
                         MapReduceCoordinator mapReduceCoordinator,
                         String srgHost, int srgPort,
                         MapReduceResultStore resultStore) {
        this.clientSocket = clientSocket;
        this.workers = workers;
        this.mapReduceCoordinator = mapReduceCoordinator;
        this.srgHost = srgHost;
        this.srgPort = srgPort;
        this.resultStore = resultStore;
    }

    @Override
    public void run() {
        try {
            while (!clientSocket.isClosed()) {
                Message request = Protocol.receiveMessage(clientSocket);
                Message response = handleRequest(request);
                if (response != null) Protocol.sendMessage(clientSocket, response);
            }
        } catch (IOException e) {
            System.out.println("[Master] Client disconnected: " + e.getMessage());
        } finally {
            try { clientSocket.close(); } catch (IOException ignored) {}
        }
    }

    private Message handleRequest(Message request) {
        try {
            switch (request.getType()) {
                case ADD_GAME:           return handleAddGame(request);
                case REMOVE_GAME:        return handleRemoveGame(request);
                case MODIFY_GAME:        return handleModifyGame(request);
                case SEARCH_REQUEST:     return handleSearch(request);
                case PLAY_REQUEST:       return handlePlay(request);
                case RATE_GAME:          return handleRate(request);
                case ADD_BALANCE:        return handleAddBalance(request);
                case PROFIT_BY_PROVIDER: return handleProfitByProvider(request);
                case PROFIT_BY_PLAYER:   return handleProfitByPlayer(request);
                // Reducer → Master: αποθήκευση αποτελέσματος
                case REDUCE_RESPONSE:    return handleReduceResponse(request);
                default:
                    JSONObject err = new JSONObject();
                    err.put("status", "ERROR");
                    err.put("message", "Unknown request type: " + request.getType());
                    return new Message(request.getType(), err);
            }
        } catch (Exception e) {
            JSONObject err = new JSONObject();
            err.put("status", "ERROR");
            err.put("message", e.getMessage());
            return new Message(request.getType(), err);
        }
    }

    /**
     * Ο Reducer στέλνει REDUCE_RESPONSE στον Master.
     * Αποθηκεύουμε στο resultStore — ο MapReduceCoordinator περιμένει εκεί.
     */
    private Message handleReduceResponse(Message request) {
        JSONObject payload = request.getPayload();
        String mapId = payload.getString("mapId");
        resultStore.storeResult(mapId, payload);
        System.out.println("[Master] Received REDUCE_RESPONSE for mapId=" + mapId);
        return null; // δεν χρειάζεται απάντηση στον Reducer
    }

    private Message handleAddGame(Message request) throws IOException {
        JSONObject payload = request.getPayload();
        String gameName = payload.getString("GameName");
        String secret   = payload.getString("HashKey");

        notifySRGAddGame(gameName, secret);

        int workerIndex = HashUtils.getWorkerIndex(gameName, workers.size());
        System.out.println("[Master] Adding game '" + gameName + "' to Worker " + workerIndex);
        return workers.get(workerIndex).sendAndReceive(request);
    }

    private void notifySRGAddGame(String gameName, String secret) {
        try (Socket srgSocket = new Socket(srgHost, srgPort)) {
            JSONObject srgPayload = new JSONObject();
            srgPayload.put("gameName", gameName);
            srgPayload.put("secret", secret);
            Protocol.sendMessage(srgSocket, new Message(MessageType.SRG_ADD_GAME, srgPayload));
            Message resp = Protocol.receiveMessage(srgSocket);
            System.out.println("[Master] SRG_ADD_GAME '" + gameName
                    + "' -> " + resp.getPayload().optString("status", "?"));
        } catch (IOException e) {
            System.out.println("[Master] WARNING: SRG notification failed for '"
                    + gameName + "': " + e.getMessage());
        }
    }

    private Message handleRemoveGame(Message request) throws IOException {
        String gameName = request.getPayload().getString("gameName");
        int idx = HashUtils.getWorkerIndex(gameName, workers.size());
        return workers.get(idx).sendAndReceive(request);
    }

    private Message handleModifyGame(Message request) throws IOException {
        String gameName = request.getPayload().getString("gameName");
        int idx = HashUtils.getWorkerIndex(gameName, workers.size());
        return workers.get(idx).sendAndReceive(request);
    }

    private Message handleSearch(Message request)
            throws IOException, InterruptedException {
        Message mapRequest = new Message(MessageType.MAP_REQUEST, request.getPayload());
        JSONObject result = mapReduceCoordinator.executeMapReduce(mapRequest, "search");
        return new Message(MessageType.SEARCH_RESPONSE, result);
    }

    private Message handlePlay(Message request) throws IOException {
        String gameName = request.getPayload().getString("gameName");
        int idx = HashUtils.getWorkerIndex(gameName, workers.size());
        return workers.get(idx).sendAndReceive(request);
    }

    private Message handleRate(Message request) throws IOException {
        String gameName = request.getPayload().getString("gameName");
        int idx = HashUtils.getWorkerIndex(gameName, workers.size());
        return workers.get(idx).sendAndReceive(request);
    }

    private Message handleAddBalance(Message request) throws IOException {
        Message lastResponse = null;
        for (WorkerConnection worker : workers)
            lastResponse = worker.sendAndReceive(request);
        return lastResponse;
    }

    private Message handleProfitByProvider(Message request)
            throws IOException, InterruptedException {
        Message mapRequest = new Message(MessageType.PROFIT_BY_PROVIDER, request.getPayload());
        JSONObject result = mapReduceCoordinator.executeMapReduce(mapRequest, "profitByProvider");
        return new Message(MessageType.SEARCH_RESPONSE, result);
    }

    private Message handleProfitByPlayer(Message request)
            throws IOException, InterruptedException {
        Message mapRequest = new Message(MessageType.PROFIT_BY_PLAYER, request.getPayload());
        JSONObject result = mapReduceCoordinator.executeMapReduce(mapRequest, "profitByPlayer");
        return new Message(MessageType.SEARCH_RESPONSE, result);
    }
}