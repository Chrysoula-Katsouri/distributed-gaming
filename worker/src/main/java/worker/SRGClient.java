package worker;

import common.protocol.Message;
import common.protocol.MessageType;
import common.protocol.Protocol;
import common.utils.HashUtils;

import org.json.JSONObject;

import java.io.IOException;
import java.net.Socket;

/**
 * TCP client that connects to the Secure Random Generator server.
 *
 * Each game has its own SRGClient instance with a persistent TCP connection.
 * When a bet is placed, this client requests a random number,
 * receives it along with a hash, and verifies the hash using the game's secret.
 */
public class SRGClient {
    private final String srgHost;
    private final int srgPort;
    private final String gameName;
    private final String hashKey; // shared secret
    private Socket socket;

    public SRGClient(String srgHost, int srgPort, String gameName, String hashKey) {
        this.srgHost = srgHost;
        this.srgPort = srgPort;
        this.gameName = gameName;
        this.hashKey = hashKey;
    }

    /**
     * Connect to SRG and send initial handshake with game info.
     */
    public void connect() throws IOException {
        socket = new Socket(srgHost, srgPort);

        // Send initial message with game name and secret key
        JSONObject initPayload = new JSONObject();
        initPayload.put("gameName", gameName);
        initPayload.put("hashKey", hashKey);
        Message initMessage = new Message(MessageType.SRG_REQUEST, initPayload);
        Protocol.sendMessage(socket, initMessage);

        System.out.println("[SRGClient] Connected for game: " + gameName);
    }

    /**
     * Request a random number from the SRG.
     * Verifies the SHA-256 hash before returning.
     *
     * @return the verified random number
     * @throws IOException if connection fails
     * @throws SecurityException if hash verification fails
     */
    public synchronized int getRandomNumber() throws IOException {
        // Send request for a number
        JSONObject requestPayload = new JSONObject();
        requestPayload.put("gameName", gameName);
        Message request = new Message(MessageType.SRG_REQUEST, requestPayload);
        Protocol.sendMessage(socket, request);

        // Receive response with number and hash
        Message response = Protocol.receiveMessage(socket);
        JSONObject payload = response.getPayload();
        int randomNumber = payload.getInt("randomNumber");
        String receivedHash = payload.getString("hash");

        // Verify hash: sha256(number + secret) must match
        boolean valid = HashUtils.verifySHA256(randomNumber, hashKey, receivedHash);
        if (!valid) {
            throw new SecurityException("[SRGClient] Hash verification FAILED for game "
                    + gameName + " | Number: " + randomNumber);
        }

        return randomNumber;
    }

    public void close() {
        try {
            if (socket != null && !socket.isClosed()) {
                socket.close();
            }
        } catch (IOException e) {
            // ignore
        }
    }
}
