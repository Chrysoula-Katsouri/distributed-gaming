package reducer;

import common.protocol.Message;
import common.protocol.MessageType;
import common.protocol.Protocol;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.IOException;
import java.net.Socket;

/**
 * Handles a single reduce request from the Master.
 *
 * The Master sends:
 * - The type of reduce operation (search, profitByProvider, profitByPlayer)
 * - The number of worker results to expect
 * - The worker results one by one
 *
 * This handler collects all results, runs the reduce function,
 * and sends the final result back to Master.
 */
public class WorkerResultHandler implements Runnable {
    private final Socket masterSocket;

    public WorkerResultHandler(Socket masterSocket) {
        this.masterSocket = masterSocket;
    }

    @Override
    public void run() {
        try {
            // Keep processing reduce requests on this connection
            while (!masterSocket.isClosed()) {
                // Receive the reduce request from Master
                Message request = Protocol.receiveMessage(masterSocket);
                JSONObject payload = request.getPayload();

                String reduceType = payload.getString("reduceType");
                int numWorkers = payload.getInt("numWorkers");
                JSONArray allWorkerResults = payload.getJSONArray("workerResults");

                // Split worker results into array
                JSONArray[] workerResults = new JSONArray[numWorkers];
                for (int i = 0; i < numWorkers; i++) {
                    workerResults[i] = allWorkerResults.getJSONArray(i);
                }

                // Run the appropriate reduce function
                JSONObject response = new JSONObject();

                switch (reduceType) {
                    case "search":
                        JSONArray merged = ReduceEngine.mergeGameLists(workerResults);
                        response.put("games", merged);
                        break;

                    case "profitByProvider":
                        JSONObject providerResult = ReduceEngine.reduceProfitByProvider(workerResults);
                        response.put("result", providerResult);
                        break;

                    case "profitByPlayer":
                        JSONObject playerResult = ReduceEngine.reduceProfitByPlayer(workerResults);
                        response.put("result", playerResult);
                        break;

                    default:
                        response.put("error", "Unknown reduce type: " + reduceType);
                }

                // Send result back to Master
                Message responseMsg = new Message(MessageType.REDUCE_RESPONSE, response);
                Protocol.sendMessage(masterSocket, responseMsg);
            }
        } catch (IOException e) {
            System.out.println("[Reducer] Connection closed: " + e.getMessage());
        } finally {
            try {
                masterSocket.close();
            } catch (IOException e) {
                // ignore
            }
        }
    }
}
