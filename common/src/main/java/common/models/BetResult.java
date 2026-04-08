package common.models;

import org.json.JSONObject;

public class BetResult {
    private String gameName;
    private String playerId;
    private double betAmount;
    private double multiplier;
    private double payout;

    public BetResult(String gameName, String playerId, double betAmount,
                     double multiplier, double payout) {
        this.gameName = gameName;
        this.playerId = playerId;
        this.betAmount = betAmount;
        this.multiplier = multiplier;
        this.payout = payout;
    }

    // Create from JSON received over network
    public BetResult(JSONObject json) {
        this.gameName = json.getString("gameName");
        this.playerId = json.getString("playerId");
        this.betAmount = json.getDouble("betAmount");
        this.multiplier = json.getDouble("multiplier");
        this.payout = json.getDouble("payout");
    }

    // Convert to JSON for sending over network
    public JSONObject toJson() {
        JSONObject obj = new JSONObject();
        obj.put("gameName", gameName);
        obj.put("playerId", playerId);
        obj.put("betAmount", betAmount);
        obj.put("multiplier", multiplier);
        obj.put("payout", payout);
        obj.put("netResult", getNetResult());
        return obj;
    }

    // Getters
    public String getGameName() { return gameName; }
    public String getPlayerId() { return playerId; }
    public double getBetAmount() { return betAmount; }
    public double getMultiplier() { return multiplier; }
    public double getPayout() { return payout; }

    // Player's net result: positive = player won, negative = player lost
    public double getNetResult() {
        return payout - betAmount;
    }

    @Override
    public String toString() {
        return String.format("Game: %s | Bet: %.2f | Multiplier: %.1fx | Payout: %.2f | Net: %+.2f",
                gameName, betAmount, multiplier, payout, getNetResult());
    }
}
