package worker;

import common.protocol.Message;
import common.protocol.MessageType;
import common.protocol.Protocol;
import common.utils.HashUtils;

import org.json.JSONObject;

import java.io.IOException;
import java.net.Socket;

/**
 * TCP client που επικοινωνεί με τον SRG server.
 *
 * Νέα αρχιτεκτονική:
 *   - Δεν υπάρχει init handshake (ο SRG ξέρει ήδη το secret από το SRG_ADD_GAME)
 *   - connect(): ανοίγει απλώς TCP socket
 *   - getRandomNumber(): στέλνει SRG_REQUEST { gameName }
 *                        λαμβάνει { randomNumber, hash }
 *                        επαληθεύει hash τοπικά με το hashKey
 */
public class SRGClient {

    private final String srgHost;
    private final int srgPort;
    private final String gameName;
    private final String hashKey; // για τοπική επαλήθευση hash
    private Socket socket;

    public SRGClient(String srgHost, int srgPort, String gameName, String hashKey) {
        this.srgHost = srgHost;
        this.srgPort = srgPort;
        this.gameName = gameName;
        this.hashKey = hashKey;
    }

    /** Ανοίγει TCP σύνδεση με τον SRG. Δεν απαιτείται handshake. */
    public void connect() throws IOException {
        socket = new Socket(srgHost, srgPort);
        System.out.println("[SRGClient] Connected for game: " + gameName);
    }

    /**
     * Στέλνει SRG_REQUEST { gameName } και λαμβάνει τυχαίο αριθμό + hash.
     * Επαληθεύει: sha256(randomNumber + hashKey) == receivedHash
     */
    public synchronized int getRandomNumber() throws IOException {
        // Αποστολή: μόνο gameName
        JSONObject req = new JSONObject();
        req.put("gameName", gameName);
        Protocol.sendMessage(socket, new Message(MessageType.SRG_REQUEST, req));

        // Λήψη απόκρισης
        Message response = Protocol.receiveMessage(socket);
        JSONObject payload = response.getPayload();

        if ("ERROR".equals(payload.optString("status"))) {
            throw new IOException("[SRGClient] SRG error: "
                    + payload.optString("message", "unknown"));
        }

        int randomNumber = payload.getInt("randomNumber");
        String receivedHash = payload.getString("hash");

        // Τοπική επαλήθευση
        if (!HashUtils.verifySHA256(randomNumber, hashKey, receivedHash)) {
            throw new SecurityException(
                    "[SRGClient] Hash FAILED for '" + gameName
                            + "' number=" + randomNumber);
        }
        return randomNumber;
    }

    public void close() {
        try {
            if (socket != null && !socket.isClosed()) socket.close();
        } catch (IOException ignored) {}
    }
}