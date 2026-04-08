package master;

import common.protocol.Message;
import common.protocol.MessageType;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.IOException;
import java.util.List;

/**
 * Orchestrates the MapReduce process:
 *
 * 1. MAP phase: sends the request to ALL workers in PARALLEL
 *    (each worker is contacted in a separate thread)
 * 2. Collects all partial results
 * 3. REDUCE phase: sends all partial results to the Reducer
 * 4. Returns the final merged result
 *
 * This is used for:
 * - Search: filters sent to all workers, results merged
 * - Profit by provider: provider name sent to all workers, profits summed
 * - Profit by player: player ID sent to all workers, profits summed
 */
public class MapReduceCoordinator {
    private final List<WorkerConnection> workers;
    private final ReducerConnection reducer;

    public MapReduceCoordinator(List<WorkerConnection> workers,
                                ReducerConnection reducer) {
        this.workers = workers;
        this.reducer = reducer;
    }

    /**
     * Execute a full MapReduce operation.
     *
     * @param mapRequest  the message to send to each worker (map phase)
     * @param reduceType  "search", "profitByProvider", or "profitByPlayer"
     * @return the final reduced result
     */
    public JSONObject executeMapReduce(Message mapRequest, String reduceType)
            throws IOException, InterruptedException {

        int numWorkers = workers.size();

        // === MAP PHASE: send to all workers in parallel ===
        JSONArray[] workerResults = new JSONArray[numWorkers];
        Thread[] mapThreads = new Thread[numWorkers];

        for (int i = 0; i < numWorkers; i++) {
            final int workerIndex = i;
            final WorkerConnection worker = workers.get(i);

            mapThreads[i] = new Thread(() -> {
                try {
                    Message response = worker.sendAndReceive(mapRequest);
                    JSONObject payload = response.getPayload();

                    // Extract the array of results from the worker's response
                    if (payload.has("games")) {
                        workerResults[workerIndex] = payload.getJSONArray("games");
                    } else if (payload.has("profits")) {
                        workerResults[workerIndex] = payload.getJSONArray("profits");
                    } else if (payload.has("playerProfit")) {
                        // Wrap single object in array for uniform reduce processing
                        JSONArray arr = new JSONArray();
                        arr.put(payload.getJSONObject("playerProfit"));
                        workerResults[workerIndex] = arr;
                    } else {
                        workerResults[workerIndex] = new JSONArray();
                    }
                } catch (IOException e) {
                    System.out.println("[MapReduce] Worker " + workerIndex
                            + " error: " + e.getMessage());
                    workerResults[workerIndex] = new JSONArray();
                }
            });
            mapThreads[i].start();
        }

        // Wait for all map threads to finish
        for (Thread t : mapThreads) {
            t.join();
        }

        System.out.println("[MapReduce] Map phase complete. Collected results from "
                + numWorkers + " workers.");

        // === REDUCE PHASE: send all results to the Reducer ===
        JSONObject reducePayload = new JSONObject();
        reducePayload.put("reduceType", reduceType);
        reducePayload.put("numWorkers", numWorkers);

        // Pack all worker results into a single array
        JSONArray allResults = new JSONArray();
        for (JSONArray result : workerResults) {
            allResults.put(result != null ? result : new JSONArray());
        }
        reducePayload.put("workerResults", allResults);

        Message reduceRequest = new Message(MessageType.REDUCE_REQUEST, reducePayload);
        Message reduceResponse = reducer.sendAndReceive(reduceRequest);

        System.out.println("[MapReduce] Reduce phase complete.");

        return reduceResponse.getPayload();
    }
}