package gr.softeng.myapplication;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import gr.softeng.myapplication.common.protocol.Message;

import org.json.JSONObject;

/**
 * Αρχική οθόνη της εφαρμογής.
 * Ο χρήστης βάζει IP/Port του Master + PlayerID,
 * συνδέεται και μπορεί να κάνει: Add Balance, Search Games, Rate Game.
 *
 * Όλη η επικοινωνία TCP γίνεται σε background threads ώστε
 * το UI να παραμένει responsive (όπως ζητάει η εκφώνηση).
 */
public class MainActivity extends AppCompatActivity {

    // Static για να το μοιραζόμαστε με την SearchActivity
    public static MasterClient masterClient;
    public static String currentPlayerId;

    private EditText editIp, editPort, editPlayerId, editAmount, editRateGame, editRating;
    private TextView textStatus;
    private Button btnConnect, btnAddBalance, btnSearch, btnRate;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        editIp        = findViewById(R.id.editIp);
        editPort      = findViewById(R.id.editPort);
        editPlayerId  = findViewById(R.id.editPlayerId);
        editAmount    = findViewById(R.id.editAmount);
        editRateGame  = findViewById(R.id.editRateGame);
        editRating    = findViewById(R.id.editRating);
        textStatus    = findViewById(R.id.textStatus);
        btnConnect    = findViewById(R.id.btnConnect);
        btnAddBalance = findViewById(R.id.btnAddBalance);
        btnSearch     = findViewById(R.id.btnSearch);
        btnRate       = findViewById(R.id.btnRate);

        // Default IP/Port (αλλάζει)
        editIp.setText("10.100.134.226");
        editPort.setText("5000");

        btnConnect.setOnClickListener(v -> connectToMaster());
        btnAddBalance.setOnClickListener(v -> addBalance());
        btnSearch.setOnClickListener(v -> openSearch());
        btnRate.setOnClickListener(v -> rateGame());
    }

    private void connectToMaster() {
        String ip = editIp.getText().toString().trim();
        int port = Integer.parseInt(editPort.getText().toString().trim());
        currentPlayerId = editPlayerId.getText().toString().trim();

        if (currentPlayerId.isEmpty()) {
            Toast.makeText(this, "Βάλε PlayerID", Toast.LENGTH_SHORT).show();
            return;
        }

        // Background thread για το connect
        new Thread(() -> {
            try {
                masterClient = new MasterClient(ip, port);
                masterClient.connect();
                runOnUiThread(() -> {
                    textStatus.setText("Connected as " + currentPlayerId);
                    Toast.makeText(this, "Συνδέθηκε!", Toast.LENGTH_SHORT).show();
                });
            } catch (Exception e) {
                runOnUiThread(() -> {
                    textStatus.setText("Connection failed: " + e.getMessage());
                });
            }
        }).start();
    }

    private void addBalance() {
        if (masterClient == null) {
            Toast.makeText(this, "Συνδέσου πρώτα!", Toast.LENGTH_SHORT).show();
            return;
        }
        double amount;
        try {
            amount = Double.parseDouble(editAmount.getText().toString().trim());
        } catch (NumberFormatException e) {
            Toast.makeText(this, "Λάθος ποσό", Toast.LENGTH_SHORT).show();
            return;
        }

        new Thread(() -> {
            try {
                Message response = masterClient.addBalance(currentPlayerId, amount);
                JSONObject payload = response.getPayload();
                double newBalance = payload.optDouble("newBalance", 0);
                runOnUiThread(() ->
                        textStatus.setText("Balance: " + newBalance + " FUN"));
            } catch (Exception e) {
                runOnUiThread(() ->
                        textStatus.setText("Error: " + e.getMessage()));
            }
        }).start();
    }

    private void openSearch() {
        if (masterClient == null) {
            Toast.makeText(this, "Συνδέσου πρώτα!", Toast.LENGTH_SHORT).show();
            return;
        }
        startActivity(new Intent(this, SearchActivity.class));
    }

    private void rateGame() {
        if (masterClient == null) {
            Toast.makeText(this, "Συνδέσου πρώτα!", Toast.LENGTH_SHORT).show();
            return;
        }
        String gameName = editRateGame.getText().toString().trim();
        int rating;
        try {
            rating = Integer.parseInt(editRating.getText().toString().trim());
        } catch (NumberFormatException e) {
            Toast.makeText(this, "Λάθος rating", Toast.LENGTH_SHORT).show();
            return;
        }
        if (rating < 1 || rating > 5) {
            Toast.makeText(this, "Rating 1-5", Toast.LENGTH_SHORT).show();
            return;
        }

        new Thread(() -> {
            try {
                Message response = masterClient.rateGame(gameName, rating);
                runOnUiThread(() ->
                        textStatus.setText("Rated " + gameName + " with " + rating + " stars"));
            } catch (Exception e) {
                runOnUiThread(() ->
                        textStatus.setText("Error: " + e.getMessage()));
            }
        }).start();
    }
}