package master;

import common.protocol.Message;
import common.protocol.Protocol;

import java.io.IOException;
import java.net.Socket;

/**
 * Wraps a persistent TCP connection to one Worker node.
 *
 * All send/receive operations are synchronized so multiple
 * threads (handling different clients) can safely use the
 * same Worker connection.
 */
public class WorkerConnection {
    private final String host;
    private final int port;
    private final int workerIndex;
    private Socket socket;

    public WorkerConnection(String host, int port, int workerIndex) {
        this.host = host;
        this.port = port;
        this.workerIndex = workerIndex;
    }

    /**
     * Establish TCP connection to the Worker.
     */
    public void connect() throws IOException {
        socket = new Socket(host, port);
        System.out.println("[Master] Connected to Worker " + workerIndex
                + " at " + host + ":" + port);
    }

    /**
     * Send a message and wait for the response.
     * Synchronized so multiple threads don't interleave messages.
     */
    public synchronized Message sendAndReceive(Message request) throws IOException {
        Protocol.sendMessage(socket, request);
        return Protocol.receiveMessage(socket);
    }

    /**
     * Send a message without waiting for response (fire and forget).
     */
    public synchronized void send(Message request) throws IOException {
        Protocol.sendMessage(socket, request);
    }

    public boolean isConnected() {
        return socket != null && !socket.isClosed();
    }

    public int getWorkerIndex() {
        return workerIndex;
    }

    public void close() {
        try {
            if (socket != null) socket.close();
        } catch (IOException e) {
            // ignore
        }
    }
}
