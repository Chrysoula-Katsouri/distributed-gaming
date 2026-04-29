package srg;

import common.protocol.Message;
import common.protocol.MessageType;
import common.protocol.Protocol;
import common.utils.HashUtils;

import org.json.JSONObject;

import java.io.IOException;
import java.net.Socket;
import java.util.Map;

/**
 * Χειρίζεται μία TCP σύνδεση (Master ή Worker) στον SRGServer.
 *
 * Υποστηρίζει δύο τύπους μηνυμάτων:
 *
 * SRG_ADD_GAME (από Master):
 *   Payload: { "gameName": "...", "secret": "..." }
 *   → Δημιουργεί GameEntry (ουρά + producer) για το παιχνίδι
 *   → Response: { "status": "OK" }
 *
 * SRG_REQUEST (από Worker):
 *   Payload: { "gameName": "..." }
 *   → Βρίσκει την ουρά του παιχνιδιού από το gameRegistry
 *   → Παίρνει αριθμό από την ουρά (blocks αν κενή)
 *   → Υπολογίζει sha256(αριθμός + secret)
 *   → Response: { "randomNumber": N, "hash": "sha256..." }
 */
public class SRGConnectionHandler implements Runnable {

    private final Socket clientSocket;
    private final Map<String, GameEntry> gameRegistry;

    public SRGConnectionHandler(Socket clientSocket,
                                Map<String, GameEntry> gameRegistry) {
        this.clientSocket = clientSocket;
        this.gameRegistry = gameRegistry;
    }

    @Override
    public void run() {
        try {
            while (!clientSocket.isClosed()) {
                Message request = Protocol.receiveMessage(clientSocket);
                Message response = handleRequest(request);
                if (response != null) {
                    Protocol.sendMessage(clientSocket, response);
                }
            }
        } catch (IOException e) {
            System.out.println("[SRG] Connection closed: " + e.getMessage());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } finally {
            try { clientSocket.close(); } catch (IOException ignored) {}
        }
    }

    private Message handleRequest(Message request)
            throws IOException, InterruptedException {

        switch (request.getType()) {
            case SRG_ADD_GAME: return handleAddGame(request.getPayload());
            case SRG_REQUEST:  return handleSrgRequest(request.getPayload());
            default:
                System.out.println("[SRG] Unknown type: " + request.getType());
                return null;
        }
    }

    /**
     * Master → SRG: καταχώρηση νέου παιχνιδιού.
     * Δημιουργεί ουρά + producer για το παιχνίδι.
     */
    private Message handleAddGame(JSONObject payload) {
        String gameName = payload.getString("gameName");
        String secret   = payload.getString("secret");

        synchronized (gameRegistry) {
            if (!gameRegistry.containsKey(gameName)) {
                gameRegistry.put(gameName, new GameEntry(gameName, secret));
                System.out.println("[SRG] Registered game: '" + gameName + "'");
            } else {
                System.out.println("[SRG] Game already registered: '" + gameName + "'");
            }
        }

        JSONObject resp = new JSONObject();
        resp.put("status", "OK");
        resp.put("gameName", gameName);
        return new Message(MessageType.SRG_RESPONSE, resp);
    }

    /**
     * Worker → SRG: αίτηση τυχαίου αριθμού για συγκεκριμένο παιχνίδι.
     * Παίρνει αριθμό από την ουρά και επιστρέφει αριθμό + sha256(αριθμός+secret).
     */
    private Message handleSrgRequest(JSONObject payload)
            throws InterruptedException {

        String gameName = payload.getString("gameName");

        GameEntry entry;
        synchronized (gameRegistry) {
            entry = gameRegistry.get(gameName);
        }

        if (entry == null) {
            System.out.println("[SRG] ERROR: Unknown game '" + gameName + "'");
            JSONObject err = new JSONObject();
            err.put("status", "ERROR");
            err.put("message", "Game not registered: " + gameName);
            return new Message(MessageType.SRG_RESPONSE, err);
        }

        // Παίρνει από την ουρά — blocks αν είναι κενή
        int randomNumber = entry.getBuffer().take();

        // sha256(αριθμός + secret)
        String hash = HashUtils.sha256(randomNumber + entry.getSecret());

        JSONObject resp = new JSONObject();
        resp.put("randomNumber", randomNumber);
        resp.put("hash", hash);
        return new Message(MessageType.SRG_RESPONSE, resp);
    }
}
