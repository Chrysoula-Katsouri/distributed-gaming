package master;

import common.protocol.Message;
import common.protocol.MessageType;

import org.json.JSONObject;

import java.io.IOException;
import java.net.InetAddress;
import java.util.List;
import java.util.UUID;

public class MapReduceCoordinator {
    private final List<WorkerConnection> workers;
    private final String reducerHost;
    private final int reducerPort;
    private final int masterPort;
    private final MapReduceResultStore resultStore;
    private final String masterHost; // Auto-detected local IP

    public MapReduceCoordinator(List<WorkerConnection> workers,
                                String reducerHost, int reducerPort,
                                int masterPort,
                                MapReduceResultStore resultStore) {
        this.workers = workers;
        this.reducerHost = reducerHost;
        this.reducerPort = reducerPort;
        this.masterPort = masterPort;
        this.resultStore = resultStore;

        // Auto-detect local IP so Reducer can connect back from another machine
        String detectedHost = "localhost";
        try {
            detectedHost = InetAddress.getLocalHost().getHostAddress();
        } catch (Exception e) {
            System.out.println("[MapReduce] Could not detect local IP, using localhost");
        }
        this.masterHost = detectedHost;
        System.out.println("[MapReduce] Master host for Reducer: " + this.masterHost);
    }

    public JSONObject executeMapReduce(Message mapRequest, String reduceType)
            throws IOException, InterruptedException {

        int numWorkers = workers.size();
        String mapId = UUID.randomUUID().toString();

        System.out.println("[MapReduce] Starting mapId=" + mapId
                + " | type=" + reduceType + " | workers=" + numWorkers);

        JSONObject mapPayload = mapRequest.getPayload();
        mapPayload.put("mapId", mapId);
        mapPayload.put("reducerHost", reducerHost);
        mapPayload.put("reducerPort", reducerPort);
        mapPayload.put("numWorkers", numWorkers);
        mapPayload.put("reduceType", reduceType);
        mapPayload.put("masterPort", masterPort);
        mapPayload.put("masterHost", masterHost);  // ✅ Auto-detected, not hardcoded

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

        for (Thread t : mapThreads) {
            t.join();
        }
        System.out.println("[MapReduce] All workers done. Waiting for Reducer result...");

        JSONObject result = resultStore.waitForResult(mapId);

        System.out.println("[MapReduce] Complete for mapId=" + mapId);
        return result;
    }
}