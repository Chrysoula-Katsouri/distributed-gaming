package reducer;

import org.json.JSONArray;
import org.json.JSONObject;

/**
 * The REDUCE function implementations.
 *
 * Takes partial results from multiple Workers and combines them
 * into a single final result.
 */
public class ReduceEngine {

    /**
     * Merges game lists from multiple workers (for search results).
     * Simply concatenates all games into one list.
     */
    public static JSONArray mergeGameLists(JSONArray[] workerResults) {
        JSONArray merged = new JSONArray();
        for (JSONArray workerGames : workerResults) {
            if (workerGames != null) {
                for (int i = 0; i < workerGames.length(); i++) {
                    merged.put(workerGames.getJSONObject(i));
                }
            }
        }
        return merged;
    }

    /**
     * Reduces profit-by-provider results from multiple workers.
     * Aggregates: (gameName -> profit) across all workers,
     * and computes a total.
     *
     * Output format:
     * {
     *   "games": [{"gameName": "game1", "profit": 100}, ...],
     *   "total": 950
     * }
     */
    public static JSONObject reduceProfitByProvider(JSONArray[] workerResults) {
        // Merge all game profits
        JSONArray allGames = new JSONArray();
        double total = 0;

        for (JSONArray workerProfits : workerResults) {
            if (workerProfits != null) {
                for (int i = 0; i < workerProfits.length(); i++) {
                    JSONObject entry = workerProfits.getJSONObject(i);
                    allGames.put(entry);
                    total += entry.getDouble("profit");
                }
            }
        }

        JSONObject result = new JSONObject();
        result.put("games", allGames);
        result.put("total", total);
        return result;
    }

    /**
     * Reduces profit-by-player results from multiple workers.
     * Sums up the player's total profit/loss across all workers.
     *
     * Output format:
     * {
     *   "playerId": "user123",
     *   "totalProfitLoss": -200
     * }
     */
    public static JSONObject reduceProfitByPlayer(JSONArray[] workerResults) {
        double totalProfitLoss = 0;
        String playerId = "";

        for (JSONArray workerData : workerResults) {
            if (workerData != null) {
                for (int i = 0; i < workerData.length(); i++) {
                    JSONObject entry = workerData.getJSONObject(i);
                    if (entry.has("totalProfitLoss")) {
                        totalProfitLoss += entry.getDouble("totalProfitLoss");
                    }
                    if (entry.has("playerId") && !entry.getString("playerId").isEmpty()) {
                        playerId = entry.getString("playerId");
                    }
                }
            }
        }

        JSONObject result = new JSONObject();
        result.put("playerId", playerId);
        result.put("totalProfitLoss", totalProfitLoss);
        return result;
    }
}
