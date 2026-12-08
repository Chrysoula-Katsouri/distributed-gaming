package gr.softeng.myapplication;

import android.app.AlertDialog;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.BaseAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ListView;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import gr.softeng.myapplication.common.protocol.Message;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

public class SearchActivity extends AppCompatActivity {

    private Spinner spinnerRisk, spinnerBetCat;
    private EditText editMinStars;
    private Button btnSearch;
    private ListView listGames;
    private TextView textInfo;

    private final List<JSONObject> games = new ArrayList<>();
    private GameAdapter adapter;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_search);

        spinnerRisk   = findViewById(R.id.spinnerRisk);
        spinnerBetCat = findViewById(R.id.spinnerBetCat);
        editMinStars  = findViewById(R.id.editMinStars);
        btnSearch     = findViewById(R.id.btnSearch);
        listGames     = findViewById(R.id.listGames);
        textInfo      = findViewById(R.id.textInfo);

        spinnerRisk.setAdapter(new ArrayAdapter<>(this,
                android.R.layout.simple_spinner_dropdown_item,
                new String[]{"Any", "low", "medium", "high"}));
        spinnerBetCat.setAdapter(new ArrayAdapter<>(this,
                android.R.layout.simple_spinner_dropdown_item,
                new String[]{"Any", "$", "$$", "$$$"}));

        adapter = new GameAdapter();
        listGames.setAdapter(adapter);

        btnSearch.setOnClickListener(v -> doSearch());

        listGames.setOnItemClickListener((parent, view, position, id) -> {
            JSONObject game = games.get(position);
            showBetDialog(game);
        });
    }

    private void doSearch() {
        String risk = (String) spinnerRisk.getSelectedItem();
        String betCat = (String) spinnerBetCat.getSelectedItem();
        if ("Any".equals(risk)) risk = "";
        if ("Any".equals(betCat)) betCat = "";

        int minStars = 0;
        try {
            String s = editMinStars.getText().toString().trim();
            if (!s.isEmpty()) minStars = Integer.parseInt(s);
        } catch (NumberFormatException ignored) {}

        textInfo.setText("🔍 Searching...");
        final int finalMinStars = minStars;
        final String finalRisk = risk;
        final String finalBetCat = betCat;

        new Thread(() -> {
            try {
                Message response = MainActivity.masterClient.searchGames(
                        finalRisk, finalBetCat, finalMinStars);
                JSONObject payload = response.getPayload();
                JSONArray result = payload.optJSONArray("games");

                games.clear();
                if (result != null) {
                    for (int i = 0; i < result.length(); i++) {
                        games.add(result.getJSONObject(i));
                    }
                }

                runOnUiThread(() -> {
                    adapter.notifyDataSetChanged();
                    textInfo.setText("✨ Found " + games.size() + " games");
                });
            } catch (Exception e) {
                runOnUiThread(() -> textInfo.setText("Error: " + e.getMessage()));
            }
        }).start();
    }

    private void showBetDialog(JSONObject game) {
        String gameName;
        double minBet, maxBet;
        try {
            gameName = game.getString("GameName");
            minBet = game.getDouble("MinBet");
            maxBet = game.getDouble("MaxBet");
        } catch (Exception e) { return; }

        EditText input = new EditText(this);
        input.setHint("Bet (" + minBet + " - " + maxBet + ")");
        input.setInputType(android.text.InputType.TYPE_CLASS_NUMBER
                | android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL);

        new AlertDialog.Builder(this)
                .setTitle("🎰 " + gameName)
                .setView(input)
                .setPositiveButton("BET", (dialog, which) -> {
                    try {
                        double amount = Double.parseDouble(input.getText().toString().trim());
                        playBet(gameName, amount);
                    } catch (NumberFormatException e) {
                        Toast.makeText(this, "Invalid amount", Toast.LENGTH_SHORT).show();
                    }
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void playBet(String gameName, double amount) {
        new Thread(() -> {
            try {
                Message response = MainActivity.masterClient.play(
                        gameName, MainActivity.currentPlayerId, amount);
                JSONObject payload = response.getPayload();

                String resultText;
                if ("OK".equals(payload.optString("status"))) {
                    JSONObject r = payload.getJSONObject("result");
                    double mult = r.getDouble("multiplier");
                    double payout = r.getDouble("payout");
                    double net = r.getDouble("netResult");
                    String emoji = net > 0 ? "🎉 WIN!" : net == 0 ? "😐 PUSH" : "😢 LOSS";
                    resultText = emoji + "\n\nMultiplier: " + mult + "x\nPayout: "
                            + payout + " FUN\nNet: " + (net >= 0 ? "+" : "") + net + " FUN";
                } else {
                    resultText = "❌ Failed: " + payload.optString("message");
                }

                final String finalText = resultText;
                runOnUiThread(() ->
                        new AlertDialog.Builder(this)
                                .setTitle("Bet Result")
                                .setMessage(finalText)
                                .setPositiveButton("OK", null)
                                .show());
            } catch (Exception e) {
                runOnUiThread(() ->
                        Toast.makeText(this, "Error: " + e.getMessage(),
                                Toast.LENGTH_SHORT).show());
            }
        }).start();
    }

    private class GameAdapter extends BaseAdapter {
        @Override public int getCount() { return games.size(); }
        @Override public Object getItem(int position) { return games.get(position); }
        @Override public long getItemId(int position) { return position; }

        @Override
        public View getView(int position, View convertView, ViewGroup parent) {
            if (convertView == null) {
                convertView = LayoutInflater.from(SearchActivity.this)
                        .inflate(R.layout.item_game, parent, false);
            }
            JSONObject g = games.get(position);
            TextView txtName     = convertView.findViewById(R.id.itemName);
            TextView txtProvider = convertView.findViewById(R.id.itemProvider);
            TextView txtInfo     = convertView.findViewById(R.id.itemInfo);
            TextView txtJackpot  = convertView.findViewById(R.id.itemJackpot);
            try {
                txtName.setText(g.getString("GameName"));
                txtProvider.setText("by " + g.getString("ProviderName"));
                txtJackpot.setText("🏆 " + g.getInt("Jackpot") + "x");

                // Stars με emoji
                int stars = g.getInt("Stars");
                StringBuilder starStr = new StringBuilder();
                for (int i = 0; i < stars; i++) starStr.append("⭐");

                String risk = g.getString("RiskLevel");
                String riskEmoji = risk.equals("low") ? "🟢" :
                        risk.equals("medium") ? "🟡" : "🔴";

                txtInfo.setText(
                        starStr + " (" + stars + "/5)\n" +
                                riskEmoji + " " + risk.toUpperCase() + " risk  •  "
                                + g.getString("BetCategory") + "\n" +
                                "Bet range: " + g.getDouble("MinBet")
                                + " - " + g.getDouble("MaxBet") + " FUN");
            } catch (Exception e) {
                txtName.setText("?");
            }
            return convertView;
        }
    }
}