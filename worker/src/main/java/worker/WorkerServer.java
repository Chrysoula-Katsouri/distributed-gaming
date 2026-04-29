package worker;

import java.io.IOException;
import java.net.ServerSocket;
import java.net.Socket;

/**
 * Worker Server.
 * Shared SRGClientRegistry για όλα τα handler threads.
 *
 * Usage: java worker.WorkerServer <port> <srgHost> <srgPort>
 */
public class WorkerServer {

    private final int port;
    private final GameStore gameStore;
    private final BetProcessor betProcessor;
    private final SRGClientRegistry srgRegistry;

    public WorkerServer(int port, String srgHost, int srgPort) {
        this.port = port;
        this.gameStore = new GameStore();
        this.betProcessor = new BetProcessor(gameStore);
        this.srgRegistry = new SRGClientRegistry(srgHost, srgPort);
    }

    public void start() {
        try {
            ServerSocket serverSocket = new ServerSocket(port);
            System.out.println("[Worker] Listening on port " + port);

            while (true) {
                Socket masterSocket = serverSocket.accept();
                System.out.println("[Worker] New connection from "
                        + masterSocket.getInetAddress());
                new Thread(new MasterRequestHandler(
                        masterSocket, gameStore, betProcessor, srgRegistry))
                        .start();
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

        new WorkerServer(port, srgHost, srgPort).start();
    }
}