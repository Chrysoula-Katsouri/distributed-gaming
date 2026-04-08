package worker;

import common.models.BetResult;
import common.models.Game;
import common.models.Player;

import java.io.IOException;

/**
 * Handles the entire betting process:
 * 1. Validates bet amount is within game limits
 * 2. Checks player has enough balance
 * 3. Gets random number from SRG
 * 4. Computes payout based on risk table
 * 5. Updates game stats and player balance
 *
 * Risk tables (from assignment):
 * Low:    [0.0, 0.0, 0.0, 0.1, 0.5, 1.0, 1.1, 1.3, 2.0, 2.5]  Jackpot: 10x
 * Medium: [0.0, 0.0, 0.0, 0.0, 0.0, 0.5, 1.0, 1.5, 2.5, 3.5]  Jackpot: 20x
 * High:   [0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 1.0, 2.0, 6.5]  Jackpot: 40x
 */
public class BetProcessor {

    // Risk multiplier tables
    private static final double[] LOW_RISK =
            {0.0, 0.0, 0.0, 0.1, 0.5, 1.0, 1.1, 1.3, 2.0, 2.5};
    private static final double[] MEDIUM_RISK =
            {0.0, 0.0, 0.0, 0.0, 0.0, 0.5, 1.0, 1.5, 2.5, 3.5};
    private static final double[] HIGH_RISK =
            {0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0, 1.0, 2.0, 6.5};

    private final GameStore gameStore;

    public BetProcessor(GameStore gameStore) {
        this.gameStore = gameStore;
    }

    /**
     * Process a bet for a player on a specific game.
     *
     * @param gameName   the game to bet on
     * @param playerId   the player placing the bet
     * @param betAmount  how much to bet
     * @param srgClient  TCP client to get random number
     * @return BetResult with the outcome, or null if bet is invalid
     */
    public BetResult processBet(String gameName, String playerId,
                                double betAmount, SRGClient srgClient) {
        // Get the game
        Game game = gameStore.getGame(gameName);
        if (game == null || !game.isActive()) {
            System.out.println("[BetProcessor] Game not found or inactive: " + gameName);
            return null;
        }

        // Validate bet amount is within limits
        if (betAmount < game.getMinBet() || betAmount > game.getMaxBet()) {
            System.out.println("[BetProcessor] Bet amount " + betAmount
                    + " outside limits [" + game.getMinBet() + ", " + game.getMaxBet() + "]");
            return null;
        }

        // Check player balance
        Player player = gameStore.getOrCreatePlayer(playerId);
        synchronized (player) {
            if (!player.placeBet(betAmount)) {
                System.out.println("[BetProcessor] Player " + playerId
                        + " insufficient balance. Has: " + player.getBalance()
                        + " Needs: " + betAmount);
                return null;
            }
        }

        try {
            // Get random number from SRG (via TCP)
            int randomNumber = srgClient.getRandomNumber();

            // Compute payout
            double multiplier;
            double payout;

            if (randomNumber % 100 == 0) {
                // JACKPOT! Multiply bet by jackpot value
                multiplier = game.getJackpot();
                payout = betAmount * multiplier;
                System.out.println("[BetProcessor] JACKPOT! Player " + playerId
                        + " wins " + payout + " on " + gameName);
            } else {
                // Normal: use risk table
                int index = randomNumber % 10;
                double[] riskTable = getRiskTable(game.getRiskLevel());
                multiplier = riskTable[index];
                payout = betAmount * multiplier;
            }

            // Update player balance with payout
            synchronized (player) {
                player.receivePayout(payout);
            }

            // Create result
            BetResult result = new BetResult(gameName, playerId, betAmount, multiplier, payout);

            // Update game stats (synchronized inside Game.addBet)
            game.addBet(betAmount, payout);

            // Record in player's bet history
            synchronized (player) {
                player.addBetResult(result);
            }

            System.out.println("[BetProcessor] " + playerId + " bet " + betAmount
                    + " on " + gameName + " | Multiplier: " + multiplier
                    + "x | Payout: " + payout
                    + " | Net: " + (payout - betAmount));

            return result;

        } catch (IOException e) {
            // SRG connection failed — refund the bet
            System.out.println("[BetProcessor] SRG error, refunding bet: " + e.getMessage());
            synchronized (player) {
                player.receivePayout(betAmount); // refund
            }
            return null;
        }
    }

    /**
     * Returns the appropriate risk multiplier table for the given risk level.
     */
    private double[] getRiskTable(String riskLevel) {
        switch (riskLevel.toLowerCase()) {
            case "medium":
                return MEDIUM_RISK;
            case "high":
                return HIGH_RISK;
            case "low":
            default:
                return LOW_RISK;
        }
    }
}
