package common.models;
import org.json.JSONObject;

public class Game {
    private String gameName;
    private String providerName;
    private int stars;
    private int noOfVotes;
    private String gameLogo;
    private double minBet;
    private double maxBet;
    private String riskLevel;
    private String hashKey;
    private String betCategory;
    private int jackpot;
    private boolean active;

    // Track financials
    private double totalBetsReceived;
    private double totalPayouts;

    public Game(JSONObject json) {
        this.gameName = json.getString("GameName");
        this.providerName = json.getString("ProviderName");
        this.stars = json.getInt("Stars");
        this.noOfVotes = json.getInt("NoOfVotes");
        this.gameLogo = json.getString("GameLogo");
        this.minBet = json.getDouble("MinBet");
        this.maxBet = json.getDouble("MaxBet");
        this.riskLevel = json.getString("RiskLevel");
        this.hashKey = json.getString("HashKey");
        this.active = true;
        this.totalBetsReceived = 0;
        this.totalPayouts = 0;

        // Auto-compute bet category
        if (minBet >= 5) betCategory = "$$$";
        else if (minBet >= 1) betCategory = "$$";
        else betCategory = "$";

        // Auto-compute jackpot from risk level
        switch (riskLevel.toLowerCase()) {
            case "low": jackpot = 10; break;
            case "medium": jackpot = 20; break;
            case "high": jackpot = 40; break;
        }
    }

    // Convert back to JSON for sending over network
    public JSONObject toJson() {
        JSONObject obj = new JSONObject();
        obj.put("GameName", gameName);
        obj.put("ProviderName", providerName);
        obj.put("Stars", stars);
        obj.put("NoOfVotes", noOfVotes);
        obj.put("GameLogo", gameLogo);
        obj.put("MinBet", minBet);
        obj.put("MaxBet", maxBet);
        obj.put("RiskLevel", riskLevel);
        obj.put("HashKey", hashKey);
        obj.put("BetCategory", betCategory);
        obj.put("Jackpot", jackpot);
        obj.put("Active", active);
        return obj;
    }

    // All getters and setters
    public String getGameName() { return gameName; }
    public String getProviderName() { return providerName; }
    public int getStars() { return stars; }
    public int getNoOfVotes() { return noOfVotes; }
    public String getRiskLevel() { return riskLevel; }
    public String getBetCategory() { return betCategory; }
    public double getMinBet() { return minBet; }
    public double getMaxBet() { return maxBet; }
    public int getJackpot() { return jackpot; }
    public String getHashKey() { return hashKey; }
    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }
    public void setRiskLevel(String riskLevel) {
        this.riskLevel = riskLevel;
        switch (riskLevel.toLowerCase()) {
            case "low": jackpot = 10; break;
            case "medium": jackpot = 20; break;
            case "high": jackpot = 40; break;
        }
    }
    public void setStars(int stars) { this.stars = stars; }
    public void setNoOfVotes(int noOfVotes) { this.noOfVotes = noOfVotes; }

    public synchronized void addBet(double betAmount, double payout) {
        this.totalBetsReceived += betAmount;
        this.totalPayouts += payout;
    }

    public synchronized double getProfit() {
        return totalBetsReceived - totalPayouts;
    }
}