package srg;

import java.io.IOException;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.HashMap;
import java.util.Map;

/**
 * Secure Random Generator Server.
 *
 * Κεντρική αρχιτεκτονική:
 *   - Κρατάει ένα shared gameRegistry: gameName → GameEntry (ουρά + secret)
 *   - Κάθε σύνδεση (από Master ή Worker) εξυπηρετείται από SRGConnectionHandler
 *
 * Ροή:
 *   1. Master στέλνει SRG_ADD_GAME {gameName, secret}
 *      → SRG δημιουργεί GameEntry (ουρά + producer) για το παιχνίδι
 *   2. Worker στέλνει SRG_REQUEST {gameName}
 *      → SRG παίρνει αριθμό από την ουρά του παιχνιδιού,
 *        επιστρέφει randomNumber + sha256(αριθμός+secret)
 *
 * Usage: java srg.SRGServer <port>
 */
public class SRGServer {

    private final int port;
    // Shared registry: gameName -> GameEntry
    private final Map<String, GameEntry> gameRegistry;

    public SRGServer(int port) {
        this.port = port;
        this.gameRegistry = new HashMap<>();
    }

    public void start() {
        try {
            ServerSocket serverSocket = new ServerSocket(port);
            System.out.println("[SRG Server] Listening on port " + port);

            while (true) {
                Socket clientSocket = serverSocket.accept();
                System.out.println("[SRG Server] New connection from "
                        + clientSocket.getInetAddress());

                SRGConnectionHandler handler =
                        new SRGConnectionHandler(clientSocket, gameRegistry);
                new Thread(handler).start();
            }
        } catch (IOException e) {
            System.out.println("[SRG Server] Error: " + e.getMessage());
        }
    }

    public static void main(String[] args) {
        int port = 8000;
        if (args.length > 0) port = Integer.parseInt(args[0]);
        new SRGServer(port).start();
    }
}
