package reducer;

import java.io.IOException;
import java.net.ServerSocket;
import java.net.Socket;

/**
 * Reducer Server - accepts connections from Master and performs
 * the reduce phase of MapReduce.
 *
 * Usage: java reducer.ReducerServer <port>
 * Example: java reducer.ReducerServer 7000
 */
public class ReducerServer {

    private final int port;

    public ReducerServer(int port) {
        this.port = port;
    }

    public void start() {
        try {
            ServerSocket serverSocket = new ServerSocket(port);
            System.out.println("[Reducer] Listening on port " + port);

            while (true) {
                Socket masterSocket = serverSocket.accept();
                System.out.println("[Reducer] Master connected from "
                        + masterSocket.getInetAddress());

                // Handle each connection in a separate thread
                WorkerResultHandler handler = new WorkerResultHandler(masterSocket);
                Thread handlerThread = new Thread(handler);
                handlerThread.start();
            }
        } catch (IOException e) {
            System.out.println("[Reducer] Error: " + e.getMessage());
        }
    }

    public static void main(String[] args) {
        int port = 7000;
        if (args.length > 0) {
            port = Integer.parseInt(args[0]);
        }

        ReducerServer server = new ReducerServer(port);
        server.start();
    }
}
