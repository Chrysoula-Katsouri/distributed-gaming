package common.utils;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;


public class HashUtils {
    public static int getWorkerIndex(String gameName, int numWorkers) {
        return Math.abs(gameName.hashCode()) % numWorkers;
    }

    public static String sha256(String input) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] hash = md.digest(input.getBytes());
            StringBuilder sb = new StringBuilder();
            for (byte b : hash) {
                sb.append(String.format("%02x", b));
            }
            return sb.toString();
        } catch (NoSuchAlgorithmException e) {
            throw new RuntimeException(e);
        }
    }

    public static boolean verifySHA256(int number, String secret, String receivedHash) {
        String computed = sha256(number + secret);
        return computed.equals(receivedHash);
    }
}
