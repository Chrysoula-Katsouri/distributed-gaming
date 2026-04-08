package srg;

import java.security.SecureRandom;

/**
 * Producer thread: continuously generates secure random numbers
 * and puts them into the buffer.
 *
 * Runs in a loop. When the buffer is full, it automatically waits
 * (handled inside RandomNumberBuffer.put()).
 *
 * Each game has its own producer running on its own thread.
 */
public class SecureRandomProducer implements Runnable {
    private final RandomNumberBuffer buffer;
    private final SecureRandom secureRandom;
    private volatile boolean running;

    public SecureRandomProducer(RandomNumberBuffer buffer) {
        this.buffer = buffer;
        this.secureRandom = new SecureRandom();
        this.running = true;
    }

    @Override
    public void run() {
        System.out.println("[SRG Producer] Started generating random numbers");
        while (running) {
            try {
                // Generate a random positive integer
                int randomNumber = Math.abs(secureRandom.nextInt());
                // Put it in the buffer (blocks if buffer is full)
                buffer.put(randomNumber);

                // Small delay to simulate "secure generation takes time"
                // as mentioned in the assignment
                Thread.sleep(50);
            } catch (InterruptedException e) {
                if (!running) break;
                Thread.currentThread().interrupt();
            }
        }
        System.out.println("[SRG Producer] Stopped");
    }

    public void stop() {
        running = false;
    }
}