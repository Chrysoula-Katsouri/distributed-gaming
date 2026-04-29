package worker;

import java.io.IOException;
import java.util.HashMap;
import java.util.Map;

/**
 * Shared registry: gameName → SRGClient
 *
 * Κοινό για όλα τα MasterRequestHandler threads του ίδιου Worker.
 * Διασφαλίζει ότι το SRGClient ενός παιχνιδιού είναι προσβάσιμο
 * από οποιοδήποτε thread, ακόμα και αν το ADD_GAME και το PLAY_REQUEST
 * έρθουν σε διαφορετικές TCP συνδέσεις.
 */
public class SRGClientRegistry {

    private final Map<String, SRGClient> clients;
    private final String srgHost;
    private final int srgPort;

    public SRGClientRegistry(String srgHost, int srgPort) {
        this.clients = new HashMap<>();
        this.srgHost = srgHost;
        this.srgPort = srgPort;
    }

    /** Δημιουργεί και καταχωρεί SRGClient για νέο παιχνίδι. */
    public synchronized void register(String gameName, String hashKey) {
        SRGClient old = clients.get(gameName);
        if (old != null) old.close();

        SRGClient client = new SRGClient(srgHost, srgPort, gameName, hashKey);
        try {
            client.connect();
            clients.put(gameName, client);
            System.out.println("[SRGRegistry] Registered '" + gameName + "'");
        } catch (IOException e) {
            System.out.println("[SRGRegistry] Failed to connect SRG for '"
                    + gameName + "': " + e.getMessage());
        }
    }

    public synchronized SRGClient get(String gameName) {
        return clients.get(gameName);
    }

    public synchronized void remove(String gameName) {
        SRGClient c = clients.remove(gameName);
        if (c != null) c.close();
    }
}
