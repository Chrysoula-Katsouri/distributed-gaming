package srg;

/**
 * Κρατάει τα δεδομένα για ένα παιχνίδι στον SRG:
 *   - secret (HashKey): για υπολογισμό sha256(αριθμός+secret)
 *   - RandomNumberBuffer: η ουρά με τους προ-παραγόμενους αριθμούς
 *   - producer thread: γεμίζει συνεχώς την ουρά
 *
 * Δημιουργείται μία φορά per παιχνίδι, όταν ο Master στείλει SRG_ADD_GAME.
 */
public class GameEntry {

    private final String gameName;
    private final String secret;
    private final RandomNumberBuffer buffer;
    private final Thread producerThread;

    private static final int BUFFER_CAPACITY = 20;

    public GameEntry(String gameName, String secret) {
        this.gameName = gameName;
        this.secret = secret;
        this.buffer = new RandomNumberBuffer(BUFFER_CAPACITY);

        SecureRandomProducer producer = new SecureRandomProducer(buffer);
        this.producerThread = new Thread(producer);
        this.producerThread.setDaemon(true);
        this.producerThread.setName("Producer-" + gameName);
        this.producerThread.start();

        System.out.println("[SRG] Queue created for game '" + gameName + "'");
    }

    public String getSecret()              { return secret; }
    public RandomNumberBuffer getBuffer()  { return buffer; }

    public void shutdown() {
        producerThread.interrupt();
    }
}
