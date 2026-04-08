package srg;

import java.io.IOException;
import java.net.ServerSocket;
import java.net.Socket;

/**
 * Secure Random Generator Server.
 *
 * A separate TCP server that Workers connect to when they need
 * random numbers for betting. Each game gets its own connection
 * and its own producer-consumer buffer.
 *
 * Usage: java srg.SRGServer <port>
 * Example: java srg.SRGServer 8000
 */
public class SRGServer {

    private final int port;
    private ServerSocket serverSocket;

    public SRGServer(int port) {
        this.port = port;
    }

    public void start() {
        try {
            serverSocket = new ServerSocket(port);
            System.out.println("[SRG Server] Listening on port " + port);

            while (true) {
                // Accept a new Worker connection (one per game)
                Socket workerSocket = serverSocket.accept();
                System.out.println("[SRG Server] New worker connected from "
                        + workerSocket.getInetAddress());

                // Each game gets its own handler thread with its own buffer
                GameGeneratorHandler handler = new GameGeneratorHandler(workerSocket);
                Thread handlerThread = new Thread(handler);
                handlerThread.start();
            }
        } catch (IOException e) {
            System.out.println("[SRG Server] Error: " + e.getMessage());
        }
    }

    public static void main(String[] args) {
        int port = 8000; // default
        if (args.length > 0) {
            port = Integer.parseInt(args[0]);
        }

        SRGServer server = new SRGServer(port);
        server.start();
    }
}
