package common.protocol;
import java.io.*;
import java.net.Socket;


public class Protocol {
    // Send a message: 4-byte length prefix + JSON string
    public static void sendMessage(Socket socket, Message message) throws IOException {
        DataOutputStream out = new DataOutputStream(socket.getOutputStream());
        String json = message.toJson();
        byte[] bytes = json.getBytes("UTF-8");
        out.writeInt(bytes.length);
        out.write(bytes);
        out.flush();
    }

    // Receive a message: read 4-byte length, then read that many bytes
    public static Message receiveMessage(Socket socket) throws IOException {
        DataInputStream in = new DataInputStream(socket.getInputStream());
        int length = in.readInt();
        byte[] bytes = new byte[length];
        in.readFully(bytes);
        String json = new String(bytes, "UTF-8");
        return Message.fromJson(json);
    }
}

