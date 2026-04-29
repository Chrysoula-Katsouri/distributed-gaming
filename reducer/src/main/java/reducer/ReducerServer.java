package reducer;

import common.protocol.Message;
import common.protocol.MessageType;
import common.protocol.Protocol;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.IOException;
import java.net.ServerSocket;
import java.net.Socket;

/**
 * Reducer Server - accepts connections ONLY from Workers.
 *
 * When all Workers for a mapId have sent results:
 * 1. Runs the reduce function
 * 2. OPENS TCP connection TO Master (masterHost:masterPort)
 * 3. Sends REDUCE_RESPONSE with mapId and final result
 *
 * Matches the assignment diagram:
 * - Workers -> Reducer (Workers connect to Reducer)
 * - Reducer -> Master (Reducer connects to Master)
 * - NO Master -> Reducer arrow
 */
public class ReducerServer {

    private final int port;
    private final ReducerStore store;

    public ReducerServer(int port) {
        this.port = port;
        this.store = new ReducerStore();
    }

    public void start() {
        try {
            ServerSocket serverSocket = new ServerSocket(port);
            System.out.println("[Reducer] Listening on port " + port);

            while (true) {
                Socket socket = serverSocket.accept();
                System.out.println("[Reducer] Worker connected from "
                        + socket.getInetAddress());

                Thread handler = new Thread(new WorkerResultReceiver(socket, store));
                handler.start();
            }
        } catch (IOException e) {
            System.out.println("[Reducer] Error: " + e.getMessage());
        }
    }

    /**
     * Handles one Worker connection.
     * Receives results, stores them.
     * If all results are in, runs reduce and sends to Master.
     */
    private static class WorkerResultReceiver implements Runnable {
        private final Socket workerSocket;
        private final ReducerStore store;

        public WorkerResultReceiver(Socket workerSocket, ReducerStore store) {
            this.workerSocket = workerSocket;
            this.store = store;
        }

        @Override
        public void run() {
            try {
                Message message = Protocol.receiveMessage(workerSocket);
                workerSocket.close();

                JSONObject payload = message.getPayload();
                String mapId = payload.getString("mapId");
                JSONArray results = payload.getJSONArray("results");
                int numWorkers = payload.getInt("numWorkers");
                String reduceType = payload.getString("reduceType");
                String masterHost = payload.getString("masterHost");
                int masterPort = payload.getInt("masterPort");

                System.out.println("[Reducer] Received result for mapId=" + mapId);

                boolean allDone = store.addResult(mapId, results,
                        numWorkers, reduceType, masterHost, masterPort);

                if (allDone) {
                    System.out.println("[Reducer] All results in for mapId=" + mapId);
                    reduceAndSendToMaster(mapId);
                }

            } catch (IOException e) {
                System.out.println("[Reducer] Worker connection error: " + e.getMessage());
            }
        }

        /**
         * Runs reduce and OPENS TCP TO Master to send final result.
         */
        private void reduceAndSendToMaster(String mapId) {
            try {
                JSONArray[] workerResults = store.getResults(mapId);
                String reduceType = store.getReduceType(mapId);
                String masterHost = store.getMasterHost(mapId);
                int masterPort = store.getMasterPort(mapId);

                // Run reduce
                JSONObject response = new JSONObject();
                response.put("mapId", mapId);  // Master needs this to match the request

                switch (reduceType) {
                    case "search":
                        JSONArray merged = ReduceEngine.mergeGameLists(workerResults);
                        response.put("games", merged);
                        break;
                    case "profitByProvider":
                        JSONObject providerResult = ReduceEngine.reduceProfitByProvider(workerResults);
                        response.put("result", providerResult);
                        break;
                    case "profitByPlayer":
                        JSONObject playerResult = ReduceEngine.reduceProfitByPlayer(workerResults);
                        response.put("result", playerResult);
                        break;
                    default:
                        response.put("error", "Unknown reduce type: " + reduceType);
                }

                // REDUCER OPENS TCP TO MASTER
                Socket masterSocket = new Socket(masterHost, masterPort);
                Message responseMsg = new Message(MessageType.REDUCE_RESPONSE, response);
                Protocol.sendMessage(masterSocket, responseMsg);
                masterSocket.close();

                System.out.println("[Reducer] Sent result to Master at "
                        + masterHost + ":" + masterPort + " for mapId=" + mapId);

            } catch (IOException e) {
                System.out.println("[Reducer] Failed to send to Master: " + e.getMessage());
            }
        }
    }

    public static void main(String[] args) {
        int port = 7000;
        if (args.length > 0) {
            port = Integer.parseInt(args[0]);
        }

        ReducerServer server = new ReducerServer(port);
        server.start();
    }
}