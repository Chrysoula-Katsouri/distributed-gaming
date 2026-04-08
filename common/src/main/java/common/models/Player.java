package common.models;

import org.json.JSONArray;
import org.json.JSONObject;
import java.util.ArrayList;
import java.util.List;

public class Player {
    private String playerId;
    private double balance;
    private List<BetResult> betHistory;

    public Player(String playerId) {
        this.playerId = playerId;
        this.balance = 0;
        this.betHistory = new ArrayList<>();
    }

    public String getPlayerId() { return playerId; }

    public synchronized double getBalance() {
        return balance;
    }

    public synchronized void addBalance(double amount) {
        this.balance += amount;
    }

    // Place a bet: deduct bet amount, add payout, record history
    public synchronized boolean placeBet(double betAmount) {
        if (balance < betAmount) {
            return false; // Not enough balance
        }
        balance -= betAmount;
        return true;
    }

    public synchronized void receivePayout(double payout) {
        balance += payout;
    }

    public synchronized void addBetResult(BetResult result) {
        betHistory.add(result);
    }

    // Total profit/loss for this player across all games
    public synchronized double getTotalProfitLoss() {
        double total = 0;
        for (BetResult result : betHistory) {
            total += result.getNetResult();
        }
        return total;
    }

    // Get bet history as JSON
    public synchronized JSONArray getBetHistoryJson() {
        JSONArray arr = new JSONArray();
        for (BetResult result : betHistory) {
            arr.put(result.toJson());
        }
        return arr;
    }

    public JSONObject toJson() {
        JSONObject obj = new JSONObject();
        obj.put("playerId", playerId);
        obj.put("balance", balance);
        obj.put("totalProfitLoss", getTotalProfitLoss());
        return obj;
    }
}