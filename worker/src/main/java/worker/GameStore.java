package worker;

import common.models.BetResult;
import common.models.Game;
import common.models.Player;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * In-memory storage for games and player data on this Worker.
 *
 * All methods are synchronized because multiple threads
 * (Master requests) can access the same data concurrently.
 *
 * No database allowed — everything lives in memory.
 */
public class GameStore {

    // gameName -> Game object
    private final HashMap<String, Game> games;

    // playerId -> Player object (tracks balance and bet history)
    private final HashMap<String, Player> players;

    public GameStore() {
        this.games = new HashMap<>();
        this.players = new HashMap<>();
    }

    // ==================== Game Operations ====================

    public synchronized void addGame(Game game) {
        games.put(game.getGameName(), game);
        System.out.println("[GameStore] Added game: " + game.getGameName());
    }

    public synchronized void removeGame(String gameName) {
        Game game = games.get(gameName);
        if (game != null) {
            game.setActive(false); // Don't delete, just deactivate
            System.out.println("[GameStore] Deactivated game: " + gameName);
        }
    }

    public synchronized Game getGame(String gameName) {
        return games.get(gameName);
    }

    public synchronized void modifyGameRisk(String gameName, String newRiskLevel) {
        Game game = games.get(gameName);
        if (game != null) {
            game.setRiskLevel(newRiskLevel);
            System.out.println("[GameStore] Modified risk for " + gameName + " to " + newRiskLevel);
        }
    }

    // ==================== Search (Map Function) ====================

    /**
     * The MAP function for search: filters games based on criteria
     * and returns matching games as a JSON array.
     *
     * Only returns active games.
     */
    public synchronized JSONArray searchGames(JSONObject filters) {
        JSONArray results = new JSONArray();

        for (Game game : games.values()) {
            if (!game.isActive()) continue; // Skip deactivated games

            boolean matches = true;

            // Filter by minimum stars
            if (filters.has("minStars")) {
                int minStars = filters.getInt("minStars");
                if (game.getStars() < minStars) matches = false;
            }

            // Filter by bet category ($, $$, $$$)
            if (filters.has("betCategory") && matches) {
                String betCat = filters.getString("betCategory");
                if (!betCat.isEmpty() && !game.getBetCategory().equals(betCat)) {
                    matches = false;
                }
            }

            // Filter by risk level (low, medium, high)
            if (filters.has("riskLevel") && matches) {
                String risk = filters.getString("riskLevel");
                if (!risk.isEmpty() && !game.getRiskLevel().equalsIgnoreCase(risk)) {
                    matches = false;
                }
            }

            if (matches) {
                results.put(game.toJson());
            }
        }

        return results;
    }

    // ==================== Player Operations ====================

    /**
     * Gets or creates a player. Thread-safe.
     */
    public synchronized Player getOrCreatePlayer(String playerId) {
        Player player = players.get(playerId);
        if (player == null) {
            player = new Player(playerId);
            players.put(playerId, player);
        }
        return player;
    }

    public synchronized void addPlayerBalance(String playerId, double amount) {
        Player player = getOrCreatePlayer(playerId);
        player.addBalance(amount);
        System.out.println("[GameStore] Added " + amount + " to player " + playerId
                + " | New balance: " + player.getBalance());
    }

    // ==================== Rating ====================

    public synchronized void rateGame(String gameName, int rating) {
        Game game = games.get(gameName);
        if (game != null) {
            // Recalculate average: (oldAvg * oldCount + newRating) / (oldCount + 1)
            int oldVotes = game.getNoOfVotes();
            int oldStars = game.getStars();
            int newVotes = oldVotes + 1;
            int newStars = (int) Math.round(((double) oldStars * oldVotes + rating) / newVotes);
            game.setStars(newStars);
            game.setNoOfVotes(newVotes);
            System.out.println("[GameStore] Rated " + gameName + ": " + rating
                    + " stars | New avg: " + newStars);
        }
    }

    // ==================== Profit Queries (Map Functions) ====================

    /**
     * MAP function for profit by provider:
     * Returns (gameName, profit) for all games of a given provider.
     */
    public synchronized JSONArray getProfitByProvider(String providerName) {
        JSONArray results = new JSONArray();
        for (Game game : games.values()) {
            if (game.getProviderName().equals(providerName)) {
                JSONObject entry = new JSONObject();
                entry.put("gameName", game.getGameName());
                entry.put("profit", game.getProfit());
                results.put(entry);
            }
        }
        return results;
    }

    /**
     * MAP function for profit by player:
     * Returns total profit/loss for a specific player on this worker.
     */
    public synchronized JSONObject getProfitByPlayer(String playerId) {
        JSONObject result = new JSONObject();
        Player player = players.get(playerId);
        if (player != null) {
            result.put("playerId", playerId);
            result.put("totalProfitLoss", player.getTotalProfitLoss());
            result.put("bets", player.getBetHistoryJson());
        }
        return result;
    }

    /**
     * Returns all games (including inactive) for manager viewing.
     */
    public synchronized JSONArray getAllGames() {
        JSONArray results = new JSONArray();
        for (Game game : games.values()) {
            results.put(game.toJson());
        }
        return results;
    }
}
