package master;

import java.io.BufferedReader;
import java.io.FileReader;
import java.io.IOException;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.ArrayList;
import java.util.List;

/**
 * Master Server - the central hub of the distributed system.
 *
 * On startup:
 * 1. Reads workers.config to find all Worker addresses
 * 2. Connects to each Worker via TCP
 * 3. Connects to the Reducer via TCP
 * 4. Starts listening for client connections (Manager, Player)
 *
 * Routes every request to the appropriate Worker(s) and handles
 * MapReduce coordination for search and aggregation queries.
 *
 * Usage: java master.MasterServer <port> <configFile> <reducerHost> <reducerPort>
 * Example: java master.MasterServer 5000 config/workers.config localhost 7000
 */
public class MasterServer {

    private final int port;
    private final String configFile;
    private final String reducerHost;
    private final int reducerPort;
    private List<WorkerConnection> workers;
    private ReducerConnection reducerConnection;
    private MapReduceCoordinator mapReduceCoordinator;

    public MasterServer(int port, String configFile,
                        String reducerHost, int reducerPort) {
        this.port = port;
        this.configFile = configFile;
        this.reducerHost = reducerHost;
        this.reducerPort = reducerPort;
        this.workers = new ArrayList<>();
    }

    public void start() {
        try {
            // Step 1: Read worker config and connect to all workers
            loadAndConnectWorkers();

            // Step 2: Connect to Reducer
            reducerConnection = new ReducerConnection(reducerHost, reducerPort);
            reducerConnection.connect();

            // Step 3: Create MapReduce coordinator
            mapReduceCoordinator = new MapReduceCoordinator(workers, reducerConnection);

            // Step 4: Start accepting client connections
            ServerSocket serverSocket = new ServerSocket(port);
            System.out.println("[Master] Listening on port " + port);
            System.out.println("[Master] Connected to " + workers.size()
                    + " workers and reducer");
            System.out.println("[Master] Ready to accept clients!");

            while (true) {
                Socket clientSocket = serverSocket.accept();
                ClientHandler handler = new ClientHandler(
                        clientSocket, workers, mapReduceCoordinator);
                Thread clientThread = new Thread(handler);
                clientThread.start();
            }
        } catch (IOException e) {
            System.out.println("[Master] Error: " + e.getMessage());
            e.printStackTrace();
        }
    }

    /**
     * Reads workers.config file and opens TCP connections to each Worker.
     * Format: one "host:port" per line.
     */
    private void loadAndConnectWorkers() throws IOException {
        BufferedReader reader = new BufferedReader(new FileReader(configFile));
        String line;
        int index = 0;

        while ((line = reader.readLine()) != null) {
            line = line.trim();
            if (line.isEmpty()) continue;

            String[] parts = line.split(":");
            String host = parts[0];
            int workerPort = Integer.parseInt(parts[1]);

            WorkerConnection worker = new WorkerConnection(host, workerPort, index);
            worker.connect();
            workers.add(worker);
            index++;
        }
        reader.close();

        System.out.println("[Master] Loaded " + workers.size()
                + " workers from " + configFile);
    }

    public static void main(String[] args) {
        int port = 5000;
        String configFile = "config/workers.config";
        String reducerHost = "localhost";
        int reducerPort = 7000;

        if (args.length >= 1) port = Integer.parseInt(args[0]);
        if (args.length >= 2) configFile = args[1];
        if (args.length >= 3) reducerHost = args[2];
        if (args.length >= 4) reducerPort = Integer.parseInt(args[3]);

        MasterServer server = new MasterServer(port, configFile,
                reducerHost, reducerPort);
        server.start();
    }
}
