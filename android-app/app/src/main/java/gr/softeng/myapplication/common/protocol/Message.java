package gr.softeng.myapplication.common.protocol;

import org.json.JSONException; // Προσθήκη αυτού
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

    // Προσθήκη "throws JSONException" εδώ
    public String toJson() throws JSONException {
        JSONObject obj = new JSONObject();
        obj.put("type", type.name());
        obj.put("payload", payload);
        return obj.toString();
    }

    // Προσθήκη "throws JSONException" εδώ[cite: 1]
    public static Message fromJson(String json) throws JSONException {
        JSONObject obj = new JSONObject(json);
        MessageType type = MessageType.valueOf(obj.getString("type"));
        JSONObject payload = obj.getJSONObject("payload");
        return new Message(type, payload);
    }
}