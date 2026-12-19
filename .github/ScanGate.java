package pl.janekfed.beacondetector;
import java.util.ArrayDeque;
final class ScanGate {
    private final ArrayDeque<Long> times = new ArrayDeque<>();
    boolean allow(long now) {
        while (!times.isEmpty() && now-times.peekFirst() >= 30_000) times.removeFirst();
        return times.size() < 4 && (times.isEmpty() || now-times.peekLast() >= 8_000);
    }
    void record(long now) { times.addLast(now); }
}
