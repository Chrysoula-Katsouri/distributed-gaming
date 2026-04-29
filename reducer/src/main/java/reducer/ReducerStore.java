package reducer;

import org.json.JSONArray;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;

/**
 * Thread-safe store for collecting Worker map results.
 *
 * Workers send: {mapId, results, numWorkers, reduceType, masterHost, masterPort}
 * When all results for a mapId arrive, returns true and the Reducer
 * connects TO Master (masterHost:masterPort) to send the final result.
 */
public class ReducerStore {

    private final HashMap<String, List<JSONArray>> results;
    private final HashMap<String, Integer> expectedCounts;
    private final HashMap<String, String> reduceTypes;
    private final HashMap<String, String> masterHosts;
    private final HashMap<String, Integer> masterPorts;

    public ReducerStore() {
        this.results = new HashMap<>();
        this.expectedCounts = new HashMap<>();
        this.reduceTypes = new HashMap<>();
        this.masterHosts = new HashMap<>();
        this.masterPorts = new HashMap<>();
    }

    /**
     * Called by Worker connection threads.
     * Returns true if ALL results for this mapId are complete.
     */
    public synchronized boolean addResult(String mapId, JSONArray workerResult,
                                          int numWorkers, String reduceType,
                                          String masterHost, int masterPort) {
        if (!expectedCounts.containsKey(mapId)) {
            expectedCounts.put(mapId, numWorkers);
            reduceTypes.put(mapId, reduceType);
            masterHosts.put(mapId, masterHost);
            masterPorts.put(mapId, masterPort);
        }

        List<JSONArray> list = results.get(mapId);
        if (list == null) {
            list = new ArrayList<>();
            results.put(mapId, list);
        }
        list.add(workerResult);

        System.out.println("[ReducerStore] Added result for mapId=" + mapId
                + " | Have: " + list.size() + " | Need: " + numWorkers);

        return list.size() >= numWorkers;
    }

    public synchronized JSONArray[] getResults(String mapId) {
        List<JSONArray> list = results.remove(mapId);
        expectedCounts.remove(mapId);
        return list.toArray(new JSONArray[0]);
    }

    public synchronized String getReduceType(String mapId) {
        return reduceTypes.remove(mapId);
    }

    public synchronized String getMasterHost(String mapId) {
        return masterHosts.remove(mapId);
    }

    public synchronized int getMasterPort(String mapId) {
        return masterPorts.remove(mapId);
    }
}