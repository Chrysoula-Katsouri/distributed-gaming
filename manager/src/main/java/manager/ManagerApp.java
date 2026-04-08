package manager;

import common.protocol.Message;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.IOException;
import java.util.Scanner;

/**
 * Manager Console Application.
 *
 * CLI menu for:
 * 1. Add a game (from JSON file)
 * 2. Remove a game
 * 3. Modify game risk level
 * 4. View profit/loss by provider
 * 5. View profit/loss by player
 * 6. Exit
 *
 * Usage: java manager.ManagerApp <masterHost> <masterPort>
 * Example: java manager.ManagerApp localhost 5000
 */
public class ManagerApp {

    private final MasterClient client;
    private final Scanner scanner;

    public ManagerApp(MasterClient client) {
        this.client = client;
        this.scanner = new Scanner(System.in);
    }

    public void run() {
        System.out.println("========================================");
        System.out.println("   MANAGER CONSOLE - Online Gaming Platform");
        System.out.println("========================================");

        while (true) {
            printMenu();
            String choice = scanner.nextLine().trim();

            try {
                switch (choice) {
                    case "1":
                        addGame();
                        break;
                    case "2":
                        removeGame();
                        break;
                    case "3":
                        modifyGame();
                        break;
                    case "4":
                        profitByProvider();
                        break;
                    case "5":
                        profitByPlayer();
                        break;
                    case "6":
                        System.out.println("Goodbye!");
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
        System.out.println("\n--- Manager Menu ---");
        System.out.println("1. Add a game (from JSON file)");
        System.out.println("2. Remove a game");
        System.out.println("3. Modify game risk level");
        System.out.println("4. View profit/loss by provider");
        System.out.println("5. View profit/loss by player");
        System.out.println("6. Exit");
        System.out.print("Choice: ");
    }

    private void addGame() throws IOException {
        System.out.print("Enter path to game JSON file (e.g., sample_games/game1/game1.json): ");
        String filePath = scanner.nextLine().trim();

        try {
            JSONObject gameJson = GameJsonLoader.loadFromFile(filePath);
            System.out.println("Loaded game: " + gameJson.getString("GameName"));

            Message response = client.addGame(gameJson);
            JSONObject payload = response.getPayload();
            System.out.println("Response: " + payload.getString("status")
                    + " - Game: " + payload.optString("gameName", ""));
        } catch (IOException e) {
            System.out.println("Failed to load file: " + e.getMessage());
        }
    }

    private void removeGame() throws IOException {
        System.out.print("Enter game name to remove: ");
        String gameName = scanner.nextLine().trim();

        Message response = client.removeGame(gameName);
        JSONObject payload = response.getPayload();
        System.out.println("Response: " + payload.getString("status"));
    }

    private void modifyGame() throws IOException {
        System.out.print("Enter game name: ");
        String gameName = scanner.nextLine().trim();

        System.out.print("Enter new risk level (low/medium/high): ");
        String riskLevel = scanner.nextLine().trim();

        Message response = client.modifyGameRisk(gameName, riskLevel);
        JSONObject payload = response.getPayload();
        System.out.println("Response: " + payload.getString("status"));
    }

    private void profitByProvider() throws IOException {
        System.out.print("Enter provider name: ");
        String providerName = scanner.nextLine().trim();

        Message response = client.getProfitByProvider(providerName);
        JSONObject payload = response.getPayload();

        if (payload.has("result")) {
            JSONObject result = payload.getJSONObject("result");
            System.out.println("\n=== Profit/Loss for Provider: " + providerName + " ===");

            if (result.has("games")) {
                JSONArray games = result.getJSONArray("games");
                for (int i = 0; i < games.length(); i++) {
                    JSONObject game = games.getJSONObject(i);
                    System.out.printf("  %-20s : %+.2f FUN%n",
                            game.getString("gameName"),
                            game.getDouble("profit"));
                }
            }
            System.out.printf("  %-20s : %+.2f FUN%n", "TOTAL",
                    result.getDouble("total"));
        } else {
            System.out.println("No data found.");
        }
    }

    private void profitByPlayer() throws IOException {
        System.out.print("Enter player ID: ");
        String playerId = scanner.nextLine().trim();

        Message response = client.getProfitByPlayer(playerId);
        JSONObject payload = response.getPayload();

        if (payload.has("result")) {
            JSONObject result = payload.getJSONObject("result");
            System.out.println("\n=== Profit/Loss for Player: " + playerId + " ===");
            System.out.printf("  Total Profit/Loss: %+.2f FUN%n",
                    result.getDouble("totalProfitLoss"));
        } else {
            System.out.println("No data found for player: " + playerId);
        }
    }

    public static void main(String[] args) {
        String host = "localhost";
        int port = 5000;

        if (args.length >= 1) host = args[0];
        if (args.length >= 2) port = Integer.parseInt(args[1]);

        MasterClient client = new MasterClient(host, port);
        try {
            client.connect();
            ManagerApp app = new ManagerApp(client);
            app.run();
        } catch (IOException e) {
            System.out.println("Failed to connect to Master: " + e.getMessage());
        }
    }
}
