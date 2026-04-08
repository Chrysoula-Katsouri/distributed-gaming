package srg;

import java.util.LinkedList;

/**
 * Thread-safe bounded buffer for random numbers.
 *
 * Producer (SecureRandomProducer) fills this buffer with pre-generated
 * random numbers. Consumer (Worker via GameGeneratorHandler) takes
 * numbers out when a bet needs to be resolved.
 *
 * Uses synchronized + wait/notify as required by the assignment.
 * No java.util.concurrent allowed.
 */
public class RandomNumberBuffer {
    private final LinkedList<int[]> buffer; // Each entry: [randomNumber]
    private final int capacity;

    public RandomNumberBuffer(int capacity) {
        this.buffer = new LinkedList<>();
        this.capacity = capacity;
    }

    /**
     * Producer calls this to add a random number.
     * If buffer is full, producer waits until consumer takes one.
     */
    public synchronized void put(int number) throws InterruptedException {
        // Wait while buffer is full
        while (buffer.size() >= capacity) {
            wait();
        }
        buffer.add(new int[]{number});
        // Notify consumer that a number is available
        notifyAll();
    }

    /**
     * Consumer calls this to take a random number.
     * If buffer is empty, consumer waits until producer adds one.
     */
    public synchronized int take() throws InterruptedException {
        // Wait while buffer is empty
        while (buffer.isEmpty()) {
            wait();
        }
        int[] entry = buffer.removeFirst();
        // Notify producer that there's space now
        notifyAll();
        return entry[0];
    }

    public synchronized int size() {
        return buffer.size();
    }
}
