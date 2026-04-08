package master;

import common.protocol.Message;
import common.protocol.Protocol;

import java.io.IOException;
import java.net.Socket;

/**
 * Wraps a persistent TCP connection to the Reducer.
 * Synchronized for thread safety.
 */
public class ReducerConnection {
    private final String host;
    private final int port;
    private Socket socket;

    public ReducerConnection(String host, int port) {
        this.host = host;
        this.port = port;
    }

    public void connect() throws IOException {
        socket = new Socket(host, port);
        System.out.println("[Master] Connected to Reducer at " + host + ":" + port);
    }

    public synchronized Message sendAndReceive(Message request) throws IOException {
        Protocol.sendMessage(socket, request);
        return Protocol.receiveMessage(socket);
    }

    public void close() {
        try {
            if (socket != null) socket.close();
        } catch (IOException e) {
            // ignore
        }
    }
}
