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
 * Handles a single client connection (Manager or Player app).
 * Each client gets its own thread.
 *
 * Routes requests:
 * - ADD/REMOVE/MODIFY game -> hash to specific Worker
 * - SEARCH -> MapReduce across all Workers
 * - PLAY -> hash to specific Worker
 * - ADD_BALANCE -> broadcast to all Workers (player could be on any)
 * - RATE -> hash to specific Worker
 * - PROFIT queries -> MapReduce across all Workers
 */
public class ClientHandler implements Runnable {
    private final Socket clientSocket;
    private final List<WorkerConnection> workers;
    private final MapReduceCoordinator mapReduceCoordinator;

    public ClientHandler(Socket clientSocket, List<WorkerConnection> workers,
                         MapReduceCoordinator mapReduceCoordinator) {
        this.clientSocket = clientSocket;
        this.workers = workers;
        this.mapReduceCoordinator = mapReduceCoordinator;
    }

    @Override
    public void run() {
        try {
            System.out.println("[Master] Client connected from "
                    + clientSocket.getInetAddress());

            while (!clientSocket.isClosed()) {
                Message request = Protocol.receiveMessage(clientSocket);
                Message response = handleRequest(request);

                if (response != null) {
                    Protocol.sendMessage(clientSocket, response);
                }
            }
        } catch (IOException e) {
            System.out.println("[Master] Client disconnected: " + e.getMessage());
        } finally {
            try {
                clientSocket.close();
            } catch (IOException e) {
                // ignore
            }
        }
    }

    private Message handleRequest(Message request) {
        try {
            switch (request.getType()) {
                case ADD_GAME:
                    return handleAddGame(request);
                case REMOVE_GAME:
                    return handleRemoveGame(request);
                case MODIFY_GAME:
                    return handleModifyGame(request);
                case SEARCH_REQUEST:
                    return handleSearch(request);
                case PLAY_REQUEST:
                    return handlePlay(request);
                case RATE_GAME:
                    return handleRate(request);
                case ADD_BALANCE:
                    return handleAddBalance(request);
                case PROFIT_BY_PROVIDER:
                    return handleProfitByProvider(request);
                case PROFIT_BY_PLAYER:
                    return handleProfitByPlayer(request);
                default:
                    JSONObject err = new JSONObject();
                    err.put("status", "ERROR");
                    err.put("message", "Unknown request type");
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
     * ADD_GAME: hash game name -> forward to correct Worker.
     */
    private Message handleAddGame(Message request) throws IOException {
        JSONObject payload = request.getPayload();
        String gameName = payload.getString("GameName");
        int workerIndex = HashUtils.getWorkerIndex(gameName, workers.size());

        System.out.println("[Master] Adding game '" + gameName
                + "' to Worker " + workerIndex);

        WorkerConnection worker = workers.get(workerIndex);
        return worker.sendAndReceive(request);
    }

    /**
     * REMOVE_GAME: hash game name -> forward to correct Worker.
     */
    private Message handleRemoveGame(Message request) throws IOException {
        String gameName = request.getPayload().getString("gameName");
        int workerIndex = HashUtils.getWorkerIndex(gameName, workers.size());

        WorkerConnection worker = workers.get(workerIndex);
        return worker.sendAndReceive(request);
    }

    /**
     * MODIFY_GAME: hash game name -> forward to correct Worker.
     */
    private Message handleModifyGame(Message request) throws IOException {
        String gameName = request.getPayload().getString("gameName");
        int workerIndex = HashUtils.getWorkerIndex(gameName, workers.size());

        WorkerConnection worker = workers.get(workerIndex);
        return worker.sendAndReceive(request);
    }

    /**
     * SEARCH: MapReduce across all Workers.
     * Map phase: send filters to ALL workers.
     * Reduce phase: merge all game lists.
     */
    private Message handleSearch(Message request) throws IOException, InterruptedException {
        Message mapRequest = new Message(MessageType.MAP_REQUEST, request.getPayload());
        JSONObject result = mapReduceCoordinator.executeMapReduce(mapRequest, "search");

        return new Message(MessageType.SEARCH_RESPONSE, result);
    }

    /**
     * PLAY: hash game name -> forward to the Worker that has this game.
     */
    private Message handlePlay(Message request) throws IOException {
        String gameName = request.getPayload().getString("gameName");
        int workerIndex = HashUtils.getWorkerIndex(gameName, workers.size());

        WorkerConnection worker = workers.get(workerIndex);
        return worker.sendAndReceive(request);
    }

    /**
     * RATE: hash game name -> forward to correct Worker.
     */
    private Message handleRate(Message request) throws IOException {
        String gameName = request.getPayload().getString("gameName");
        int workerIndex = HashUtils.getWorkerIndex(gameName, workers.size());

        WorkerConnection worker = workers.get(workerIndex);
        return worker.sendAndReceive(request);
    }

    /**
     * ADD_BALANCE: send to ALL workers (player state could be on any worker).
     */
    private Message handleAddBalance(Message request) throws IOException {
        Message lastResponse = null;
        for (WorkerConnection worker : workers) {
            lastResponse = worker.sendAndReceive(request);
        }
        return lastResponse;
    }

    /**
     * PROFIT_BY_PROVIDER: MapReduce across all Workers.
     */
    private Message handleProfitByProvider(Message request)
            throws IOException, InterruptedException {
        Message mapRequest = new Message(MessageType.PROFIT_BY_PROVIDER,
                request.getPayload());
        JSONObject result = mapReduceCoordinator.executeMapReduce(
                mapRequest, "profitByProvider");

        return new Message(MessageType.SEARCH_RESPONSE, result);
    }

    /**
     * PROFIT_BY_PLAYER: MapReduce across all Workers.
     */
    private Message handleProfitByPlayer(Message request)
            throws IOException, InterruptedException {
        Message mapRequest = new Message(MessageType.PROFIT_BY_PLAYER,
                request.getPayload());
        JSONObject result = mapReduceCoordinator.executeMapReduce(
                mapRequest, "profitByPlayer");

        return new Message(MessageType.SEARCH_RESPONSE, result);
    }
}
