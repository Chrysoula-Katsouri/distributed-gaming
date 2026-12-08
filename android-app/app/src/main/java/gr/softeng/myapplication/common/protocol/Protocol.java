package gr.softeng.myapplication.common.protocol;

import org.json.JSONException;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.net.Socket;

public class Protocol {
    public static void sendMessage(Socket socket, Message message) throws IOException, JSONException {
        DataOutputStream out = new DataOutputStream(socket.getOutputStream());
        String json = message.toJson();
        byte[] bytes = json.getBytes("UTF-8");
        out.writeInt(bytes.length);
        out.write(bytes);
        out.flush();
    }

    public static Message receiveMessage(Socket socket) throws IOException, JSONException {
        DataInputStream in = new DataInputStream(socket.getInputStream());
        int length = in.readInt();
        byte[] bytes = new byte[length];
        in.readFully(bytes);
        String json = new String(bytes, "UTF-8");
        return Message.fromJson(json);
    }
}
