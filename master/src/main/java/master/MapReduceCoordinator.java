package master;

import common.protocol.Message;
import common.protocol.MessageType;

import org.json.JSONObject;

import java.io.IOException;
import java.util.List;
import java.util.UUID;

/**
 * Orchestrates the MapReduce process.
 *
 * Flow:
 * 1. Master sends MAP_REQUEST to Workers (with reducerHost, masterPort)
 * 2. Workers send results to Reducer directly
 * 3. Reducer collects, reduces, connects TO Master (port 5000) and sends result
 * 4. ClientHandler receives REDUCE_RESPONSE, stores in resultStore
 * 5. This thread wakes up and returns the result
 *
 * No temporary ServerSocket needed — Reducer connects to Master's main port.
 */
public class MapReduceCoordinator {
    private final List<WorkerConnection> workers;
    private final String reducerHost;
    private final int reducerPort;
    private final int masterPort;
    private final MapReduceResultStore resultStore;

    public MapReduceCoordinator(List<WorkerConnection> workers,
                                String reducerHost, int reducerPort,
                                int masterPort,
                                MapReduceResultStore resultStore) {
        this.workers = workers;
        this.reducerHost = reducerHost;
        this.reducerPort = reducerPort;
        this.masterPort = masterPort;
        this.resultStore = resultStore;
    }

    public JSONObject executeMapReduce(Message mapRequest, String reduceType)
            throws IOException, InterruptedException {

        int numWorkers = workers.size();
        String mapId = UUID.randomUUID().toString();

        System.out.println("[MapReduce] Starting mapId=" + mapId
                + " | type=" + reduceType + " | workers=" + numWorkers);

        // === STEP 1: Send MAP_REQUEST to all Workers in PARALLEL ===
        JSONObject mapPayload = mapRequest.getPayload();
        mapPayload.put("mapId", mapId);
        mapPayload.put("reducerHost", reducerHost);
        mapPayload.put("reducerPort", reducerPort);
        mapPayload.put("numWorkers", numWorkers);
        mapPayload.put("reduceType", reduceType);
        mapPayload.put("masterPort", masterPort);
        mapPayload.put("masterHost", "localhost");  // Reducer will connect here

        Message enrichedMapRequest = new Message(mapRequest.getType(), mapPayload);

        Thread[] mapThreads = new Thread[numWorkers];
        for (int i = 0; i < numWorkers; i++) {
            final int workerIndex = i;
            final WorkerConnection worker = workers.get(i);

            mapThreads[i] = new Thread(() -> {
                try {
                    worker.sendAndReceive(enrichedMapRequest);
                    System.out.println("[MapReduce] Worker " + workerIndex + " acknowledged");
                } catch (IOException e) {
                    System.out.println("[MapReduce] Worker " + workerIndex
                            + " error: " + e.getMessage());
                }
            });
            mapThreads[i].start();
        }

        // Wait for all Workers to respond "OK"
        for (Thread t : mapThreads) {
            t.join();
        }
        System.out.println("[MapReduce] All workers done. Waiting for Reducer result...");

        // === STEP 2: Wait for Reducer to send result to Master ===
        // Reducer connects to Master's port (5000), sends REDUCE_RESPONSE
        // ClientHandler stores it in resultStore and notifies us
        JSONObject result = resultStore.waitForResult(mapId);

        System.out.println("[MapReduce] Complete for mapId=" + mapId);
        return result;
    }
}