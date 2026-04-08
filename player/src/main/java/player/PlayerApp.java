package player;

import common.protocol.Message;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.IOException;
import java.util.Scanner;

/**
 * Player Dummy Application (Phase A - replaces Android app).
 *
 * CLI menu for:
 * 1. Add balance (tokens)
 * 2. Search games (with filters)
 * 3. Play a game (place a bet)
 * 4. Rate a game
 * 5. Exit
 *
 * Usage: java player.PlayerApp <masterHost> <masterPort>
 * Example: java player.PlayerApp localhost 5000
 */
public class PlayerApp {

    private final MasterClient client;
    private final Scanner scanner;
    private String playerId;

    // Store last search results so player can pick from them
    private JSONArray lastSearchResults;

    public PlayerApp(MasterClient client) {
        this.client = client;
        this.scanner = new Scanner(System.in);
        this.lastSearchResults = new JSONArray();
    }

    public void run() {
        System.out.println("========================================");
        System.out.println("   PLAYER APP - Online Gaming Platform");
        System.out.println("========================================");

        System.out.print("Enter your Player ID: ");
        playerId = scanner.nextLine().trim();
        System.out.println("Welcome, " + playerId + "!");

        while (true) {
            printMenu();
            String choice = scanner.nextLine().trim();

            try {
                switch (choice) {
                    case "1":
                        addBalance();
                        break;
                    case "2":
                        searchGames();
                        break;
                    case "3":
                        playGame();
                        break;
                    case "4":
                        rateGame();
                        break;
                    case "5":
                        System.out.println("Goodbye, " + playerId + "!");
                        client.close();
                        return;
                    default:
                        System.out.println("Invalid choice. Try again.");
                }
            } catch (IOException e) {
                System.out.println("Error: " + e.getMessage());
            }
        }
    }

    private void printMenu() {
        System.out.println("\n--- Player Menu ---");
        System.out.println("1. Add balance (tokens)");
        System.out.println("2. Search games");
        System.out.println("3. Play a game (place a bet)");
        System.out.println("4. Rate a game");
        System.out.println("5. Exit");
        System.out.print("Choice: ");
    }

    private void addBalance() throws IOException {
        System.out.print("Enter amount to add: ");
        double amount = Double.parseDouble(scanner.nextLine().trim());

        Message response = client.addBalance(playerId, amount);
        JSONObject payload = response.getPayload();
        System.out.println("Balance added! New balance: "
                + payload.optDouble("newBalance", 0) + " FUN");
    }

    private void searchGames() throws IOException {
        System.out.println("\n--- Search Filters (press Enter to skip) ---");

        System.out.print("Risk level (low/medium/high): ");
        String riskLevel = scanner.nextLine().trim();

        System.out.print("Bet category ($, $$, $$$): ");
        String betCategory = scanner.nextLine().trim();

        System.out.print("Minimum stars (1-5): ");
        String starsStr = scanner.nextLine().trim();
        int minStars = starsStr.isEmpty() ? 0 : Integer.parseInt(starsStr);

        Message response = client.searchGames(riskLevel, betCategory, minStars);
        JSONObject payload = response.getPayload();

        if (payload.has("games")) {
            lastSearchResults = payload.getJSONArray("games");
            displayGames(lastSearchResults);
        } else {
            System.out.println("No games found.");
            lastSearchResults = new JSONArray();
        }
    }

    private void displayGames(JSONArray games) {
        if (games.length() == 0) {
            System.out.println("No games found matching your filters.");
            return;
        }

        System.out.println("\n=== Available Games ===");
        System.out.printf("%-4s %-20s %-15s %-8s %-10s %-8s %-10s%n",
                "#", "Game Name", "Provider", "Stars", "Risk", "Bet Cat", "Jackpot");
        System.out.println("-".repeat(80));

        for (int i = 0; i < games.length(); i++) {
            JSONObject game = games.getJSONObject(i);
            System.out.printf("%-4d %-20s %-15s %-8s %-10s %-8s %-10s%n",
                    (i + 1),
                    game.getString("GameName"),
                    game.getString("ProviderName"),
                    game.getInt("Stars") + " stars",
                    game.getString("RiskLevel"),
                    game.getString("BetCategory"),
                    game.getInt("Jackpot") + "x");
            System.out.printf("     Bet range: %.2f - %.2f FUN%n",
                    game.getDouble("MinBet"),
                    game.getDouble("MaxBet"));
        }
        System.out.println("Total: " + games.length() + " games found.");
    }

    private void playGame() throws IOException {
        if (lastSearchResults.length() == 0) {
            System.out.println("No games in your search results. Search first!");
            return;
        }

        System.out.print("Enter game number from search results (1-"
                + lastSearchResults.length() + "): ");
        int gameIndex = Integer.parseInt(scanner.nextLine().trim()) - 1;

        if (gameIndex < 0 || gameIndex >= lastSearchResults.length()) {
            System.out.println("Invalid game number.");
            return;
        }

        JSONObject selectedGame = lastSearchResults.getJSONObject(gameIndex);
        String gameName = selectedGame.getString("GameName");

        System.out.println("Selected: " + gameName);
        System.out.printf("Bet range: %.2f - %.2f FUN%n",
                selectedGame.getDouble("MinBet"),
                selectedGame.getDouble("MaxBet"));

        System.out.print("Enter bet amount: ");
        double betAmount = Double.parseDouble(scanner.nextLine().trim());

        Message response = client.play(gameName, playerId, betAmount);
        JSONObject payload = response.getPayload();

        if ("OK".equals(payload.optString("status"))) {
            JSONObject result = payload.getJSONObject("result");
            double multiplier = result.getDouble("multiplier");
            double payout = result.getDouble("payout");
            double net = result.getDouble("netResult");

            System.out.println("\n*** BET RESULT ***");
            System.out.printf("Game:       %s%n", gameName);
            System.out.printf("Bet:        %.2f FUN%n", betAmount);
            System.out.printf("Multiplier: %.1fx%n", multiplier);
            System.out.printf("Payout:     %.2f FUN%n", payout);

            if (net > 0) {
                System.out.printf("YOU WON:    +%.2f FUN!%n", net);
            } else if (net < 0) {
                System.out.printf("YOU LOST:   %.2f FUN%n", net);
            } else {
                System.out.println("BREAK EVEN!");
            }

            if (multiplier >= 10) {
                System.out.println("*** JACKPOT!!! ***");
            }
        } else {
            System.out.println("Bet failed: "
                    + payload.optString("message", "Unknown error"));
        }
    }

    private void rateGame() throws IOException {
        System.out.print("Enter game name to rate: ");
        String gameName = scanner.nextLine().trim();

        System.out.print("Enter rating (1-5 stars): ");
        int rating = Integer.parseInt(scanner.nextLine().trim());

        if (rating < 1 || rating > 5) {
            System.out.println("Rating must be between 1 and 5.");
            return;
        }

        Message response = client.rateGame(gameName, rating);
        JSONObject payload = response.getPayload();
        System.out.println("Rating submitted: " + payload.getString("status"));
    }

    public static void main(String[] args) {
        String host = "localhost";
        int port = 5000;

        if (args.length >= 1) host = args[0];
        if (args.length >= 2) port = Integer.parseInt(args[1]);

        MasterClient client = new MasterClient(host, port);
        try {
            client.connect();
            PlayerApp app = new PlayerApp(client);
            app.run();
        } catch (IOException e) {
            System.out.println("Failed to connect to Master: " + e.getMessage());
        }
    }
}
