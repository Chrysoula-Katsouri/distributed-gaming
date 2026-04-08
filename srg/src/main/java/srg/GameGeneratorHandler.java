package srg;

import common.protocol.Message;
import common.protocol.MessageType;
import common.protocol.Protocol;
import common.utils.HashUtils;

import org.json.JSONObject;

import java.io.IOException;
import java.net.Socket;

/**
 * Handles a single Worker connection for a specific game.
 *
 * Flow:
 * 1. Worker connects and sends SRG_REQUEST with the game's HashKey (secret)
 * 2. This handler starts a producer thread that fills a buffer
 * 3. For each subsequent request, it takes a number from the buffer,
 *    computes sha256(number + secret), and sends both back
 * 4. Worker verifies the hash on its end
 */
public class GameGeneratorHandler implements Runnable {
    private final Socket workerSocket;
    private static final int BUFFER_CAPACITY = 20;

    public GameGeneratorHandler(Socket workerSocket) {
        this.workerSocket = workerSocket;
    }

    @Override
    public void run() {
        SecureRandomProducer producer = null;
        Thread producerThread = null;

        try {
            // First message from Worker contains the game's secret key
            Message initMessage = Protocol.receiveMessage(workerSocket);
            String secret = initMessage.getPayload().getString("hashKey");
            String gameName = initMessage.getPayload().getString("gameName");

            System.out.println("[SRG] New generator for game: " + gameName);

            // Create buffer and start producer thread for this game
            RandomNumberBuffer buffer = new RandomNumberBuffer(BUFFER_CAPACITY);
            producer = new SecureRandomProducer(buffer);
            producerThread = new Thread(producer);
            producerThread.start();

            // Keep serving random numbers until connection closes
            while (!workerSocket.isClosed()) {
                // Wait for a request from Worker
                Message request = Protocol.receiveMessage(workerSocket);

                if (request.getType() == MessageType.SRG_REQUEST) {
                    // Take a number from the buffer (blocks if empty)
                    int randomNumber = buffer.take();

                    // Compute hash: sha256(number + secret)
                    String hash = HashUtils.sha256(randomNumber + secret);

                    // Send response with number and hash
                    JSONObject responsePayload = new JSONObject();
                    responsePayload.put("randomNumber", randomNumber);
                    responsePayload.put("hash", hash);

                    Message response = new Message(MessageType.SRG_RESPONSE, responsePayload);
                    Protocol.sendMessage(workerSocket, response);
                }
            }
        } catch (IOException e) {
            System.out.println("[SRG] Worker disconnected: " + e.getMessage());
        } catch (InterruptedException e) {
            System.out.println("[SRG] Generator interrupted");
            Thread.currentThread().interrupt();
        } finally {
            // Clean up: stop producer and close socket
            if (producer != null) {
                producer.stop();
            }
            if (producerThread != null) {
                producerThread.interrupt();
            }
            try {
                workerSocket.close();
            } catch (IOException e) {
                // ignore
            }
        }
    }
}
