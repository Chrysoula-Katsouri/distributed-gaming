package master;

import java.io.BufferedReader;
import java.io.FileReader;
import java.io.IOException;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.ArrayList;
import java.util.List;

public class MasterServer {

    private final int port;
    private final String configFile;
    private final String reducerHost;
    private final int reducerPort;
    private final String srgHost;
    private final int srgPort;

    private List<WorkerConnection> workers;
    private MapReduceCoordinator mapReduceCoordinator;
    private MapReduceResultStore resultStore;

    public MasterServer(int port, String configFile,
                        String reducerHost, int reducerPort,
                        String srgHost, int srgPort) {
        this.port = port;
        this.configFile = configFile;
        this.reducerHost = reducerHost;
        this.reducerPort = reducerPort;
        this.srgHost = srgHost;
        this.srgPort = srgPort;
        this.workers = new ArrayList<>();
    }

    public void start() {
        try {
            loadAndConnectWorkers();

            // ResultStore: αποθηκεύει τα αποτελέσματα του Reducer
            resultStore = new MapReduceResultStore();

            // Coordinator: γνωρίζει masterPort για να το στείλει στους Workers
            mapReduceCoordinator = new MapReduceCoordinator(
                    workers, reducerHost, reducerPort, port, resultStore);

            ServerSocket serverSocket = new ServerSocket(port);
            System.out.println("[Master] Listening on port " + port);
            System.out.println("[Master] Connected to " + workers.size() + " workers");
            System.out.println("[Master] Reducer at " + reducerHost + ":" + reducerPort);
            System.out.println("[Master] SRG at " + srgHost + ":" + srgPort);
            System.out.println("[Master] Ready!");

            while (true) {
                Socket clientSocket = serverSocket.accept();
                // Κάθε client (Manager, Player, ή Reducer που στέλνει αποτέλεσμα)
                ClientHandler handler = new ClientHandler(
                        clientSocket, workers, mapReduceCoordinator,
                        srgHost, srgPort, resultStore);
                new Thread(handler).start();
            }
        } catch (IOException e) {
            System.out.println("[Master] Error: " + e.getMessage());
            e.printStackTrace();
        }
    }

    private void loadAndConnectWorkers() throws IOException {
        BufferedReader reader = new BufferedReader(new FileReader(configFile));
        String line;
        int index = 0;
        while ((line = reader.readLine()) != null) {
            line = line.trim();
            if (line.isEmpty()) continue;
            String[] parts = line.split(":");
            WorkerConnection worker = new WorkerConnection(
                    parts[0], Integer.parseInt(parts[1]), index++);
            worker.connect();
            workers.add(worker);
        }
        reader.close();
        System.out.println("[Master] Loaded " + workers.size() + " workers from " + configFile);
    }

    public static void main(String[] args) {
        int port = 5000;
        String configFile = "config/workers.config";
        String reducerHost = "localhost";
        int reducerPort = 7000;
        String srgHost = "localhost";
        int srgPort = 8000;

        if (args.length >= 1) port = Integer.parseInt(args[0]);
        if (args.length >= 2) configFile = args[1];
        if (args.length >= 3) reducerHost = args[2];
        if (args.length >= 4) reducerPort = Integer.parseInt(args[3]);
        if (args.length >= 5) srgHost = args[4];
        if (args.length >= 6) srgPort = Integer.parseInt(args[5]);

        new MasterServer(port, configFile, reducerHost, reducerPort, srgHost, srgPort).start();
    }
}