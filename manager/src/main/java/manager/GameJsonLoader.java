package manager;

import org.json.JSONObject;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Paths;

/**
 * Loads game JSON files from disk.
 * Used by the Manager to read game definitions before sending to Master.
 */
public class GameJsonLoader {

    /**
     * Reads a JSON file and returns it as a JSONObject.
     * @param filePath path like "sample_games/game1/game1.json"
     */
    public static JSONObject loadFromFile(String filePath) throws IOException {
        String content = new String(Files.readAllBytes(Paths.get(filePath)));
        return new JSONObject(content);
    }
}
