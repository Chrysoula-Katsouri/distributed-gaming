package common.protocol;
import org.json.JSONObject;

public class Message {
    private MessageType type;
    private JSONObject payload;

    public Message(MessageType type, JSONObject payload) {
        this.type = type;
        this.payload = payload;
    }

    public MessageType getType() { return type; }
    public JSONObject getPayload() { return payload; }

    // Serialize to string for sending over TCP
    public String toJson() {
        JSONObject obj = new JSONObject();
        obj.put("type", type.name());
        obj.put("payload", payload);
        return obj.toString();
    }

    // Deserialize from string received over TCP
    public static Message fromJson(String json) {
        JSONObject obj = new JSONObject(json);
        MessageType type = MessageType.valueOf(obj.getString("type"));
        JSONObject payload = obj.getJSONObject("payload");
        return new Message(type, payload);
    }

}
