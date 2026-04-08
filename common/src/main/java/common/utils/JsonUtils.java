package common.utils;

import common.models.Game;
import org.json.JSONObject;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Paths;

public class JsonUtils {

    /**
     * Reads a game JSON file from disk and creates a Game object.
     * @param filePath path to the .json file (e.g., "sample_games/game1/game1.json")
     * @return Game object with betCategory and jackpot auto-computed
     */
    public static Game loadGameFromFile(String filePath) throws IOException {
        String content = new String(Files.readAllBytes(Paths.get(filePath)));
        JSONObject json = new JSONObject(content);
        return new Game(json);
    }

    /**
     * Creates a Game object from a JSON string (received over network).
     */
    public static Game loadGameFromString(String jsonString) {
        JSONObject json = new JSONObject(jsonString);
        return new Game(json);
    }
}