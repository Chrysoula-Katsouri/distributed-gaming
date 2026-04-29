package master;

import org.json.JSONObject;

import java.util.HashMap;

/**
 * Shared store on the Master side.
 *
 * When the Reducer connects to the Master and sends REDUCE_RESPONSE,
 * the result is stored here by mapId.
 * The MapReduceCoordinator thread waits here until the result arrives.
 *
 * Uses synchronized + wait/notify.
 */
public class MapReduceResultStore {

    // mapId -> final reduced result
    private final HashMap<String, JSONObject> results;

    public MapReduceResultStore() {
        this.results = new HashMap<>();
    }

    /**
     * Called when Reducer sends REDUCE_RESPONSE to Master.
     * Stores the result and wakes up the waiting MapReduceCoordinator thread.
     */
    public synchronized void addResult(String mapId, JSONObject result) {
        results.put(mapId, result);
        System.out.println("[ResultStore] Received result for mapId=" + mapId);
        notifyAll();  // Wake up MapReduceCoordinator
    }

    /**
     * Called by MapReduceCoordinator.
     * BLOCKS until the Reducer sends the result for this mapId.
     */
    public synchronized JSONObject waitForResult(String mapId) throws InterruptedException {
        while (!results.containsKey(mapId)) {
            System.out.println("[ResultStore] Waiting for mapId=" + mapId);
            wait();
        }
        System.out.println("[ResultStore] Got result for mapId=" + mapId);
        return results.remove(mapId);
    }
}
