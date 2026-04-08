package worker;

import java.io.IOException;
import java.net.ServerSocket;
import java.net.Socket;

/**
 * Worker Server - stores games assigned by Master and processes bets.
 *
 * Each Worker runs on its own port and holds a subset of all games
 * (determined by H(GameName) mod NumberOfWorkers).
 *
 * Usage: java worker.WorkerServer <port> <srgHost> <srgPort>
 * Example: java worker.WorkerServer 6001 localhost 8000
 */
public class WorkerServer {

    private final int port;
    private final String srgHost;
    private final int srgPort;
    private final GameStore gameStore;
    private final BetProcessor betProcessor;

    public WorkerServer(int port, String srgHost, int srgPort) {
        this.port = port;
        this.srgHost = srgHost;
        this.srgPort = srgPort;
        this.gameStore = new GameStore();
        this.betProcessor = new BetProcessor(gameStore);
    }

    public void start() {
        try {
            ServerSocket serverSocket = new ServerSocket(port);
            System.out.println("[Worker] Listening on port " + port);
            System.out.println("[Worker] SRG Server at " + srgHost + ":" + srgPort);

            while (true) {
                // Accept connection from Master
                Socket masterSocket = serverSocket.accept();
                System.out.println("[Worker] New connection from "
                        + masterSocket.getInetAddress());

                // Handle each Master connection in a separate thread
                MasterRequestHandler handler = new MasterRequestHandler(
                        masterSocket, gameStore, betProcessor, srgHost, srgPort);
                Thread handlerThread = new Thread(handler);
                handlerThread.start();
            }
        } catch (IOException e) {
            System.out.println("[Worker] Error: " + e.getMessage());
        }
    }

    public static void main(String[] args) {
        int port = 6001;
        String srgHost = "localhost";
        int srgPort = 8000;

        if (args.length >= 1) port = Integer.parseInt(args[0]);
        if (args.length >= 2) srgHost = args[1];
        if (args.length >= 3) srgPort = Integer.parseInt(args[2]);

        WorkerServer server = new WorkerServer(port, srgHost, srgPort);
        server.start();
    }
}
