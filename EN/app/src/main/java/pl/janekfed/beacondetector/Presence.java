package pl.janekfed.beacondetector;

/** No Android dependencies. All inputs are elapsed-realtime milliseconds. */
final class Presence {
    enum State { UNKNOWN, PRESENT, ABSENT }
    enum Wifi { UNCONFIGURED, HOME, AWAY, UNKNOWN }
    static final long NONE = -1;
    State confirmed = State.UNKNOWN;
    long selectedAt = NONE, firstAt = NONE, monitoringAt = NONE;
    long rescueAt = NONE, otherAt = NONE, awayAt = NONE;
    boolean rescueRequested;
    boolean healthy;
    String decision="";
    void reset(long now) {
        confirmed = State.UNKNOWN; decision="";
        selectedAt = firstAt = rescueAt = otherAt = awayAt = NONE;
        monitoringAt = now;
        rescueRequested = false;
        healthy = false;
    }
    void unavailable() {
        healthy = false;
        rescueAt = NONE;
        otherAt = NONE;
        firstAt = NONE;
        rescueRequested = false;
    }
    void started(long now, boolean rescue) {
        healthy = true;
        otherAt = NONE; firstAt = NONE;
        if (rescue) { rescueAt = now; rescueRequested = true; }
        else { rescueAt = NONE; rescueRequested = false; }
    }
    void selected(long at, long maxGap) {
        if (!healthy || at < monitoringAt || at <= selectedAt) return;
        if (selectedAt == NONE || firstAt == NONE || at - selectedAt > maxGap) firstAt = at;
        selectedAt = at;
        rescueAt = NONE; rescueRequested = false;
    }
    void other(long at) { if (healthy && at > otherAt) otherAt = at; }
    void wifi(Wifi value, long now) {
        if (value == Wifi.AWAY) { if (awayAt == NONE) awayAt = now; }
        else awayAt = NONE;
    }
    long silence(long now) { return now - Math.max(monitoringAt, selectedAt); }
    boolean shouldVerify(long now, long exit) {
        return healthy && confirmed != State.ABSENT && !rescueRequested &&
            silence(now) >= Math.min(40_000L, Math.max(5_000L, exit / 2));
    }
    void requestVerification() { rescueRequested = true; }
    State evaluate(long now, long enter, long exit, long gap, Wifi wifi) {
        return evaluate(now,enter,exit,gap,wifi,true);
    }
    State evaluate(long now, long enter, long exit, long gap, Wifi wifi, boolean allowLoss) {
        if (!healthy) return null;
        if (selectedAt != NONE && now - selectedAt <= gap &&
            firstAt != NONE && now - firstAt >= enter) {
            if (confirmed != State.PRESENT) { confirmed = State.PRESENT; decision="fresh packet from selected beacon"; return confirmed; }
            return null;
        }
        // Never announce loss just because a scanner stopped delivering.
        // Require an explicit verification scan and either a fresh different iBeacon
        // or a configured home Wi-Fi that has been disconnected for at least 30 s.
        if (!allowLoss || confirmed == State.ABSENT || silence(now) < exit ||
            rescueAt == NONE || now - rescueAt < 30_000L) return null;
        boolean otherFresh = otherAt >= rescueAt && now - otherAt <= 30_000L;
        boolean awayStable = wifi == Wifi.AWAY && awayAt != NONE && now - awayAt >= 30_000L;
        boolean corroborated = otherFresh && (wifi == Wifi.UNCONFIGURED || awayStable);
        if (!corroborated) return null;
        confirmed = State.ABSENT;
        decision="selected beacon missing="+silence(now)/1000+"s; verification="+(now-rescueAt)/1000+"s; other iBeacon="+(now-otherAt)/1000+"s; Wi-Fi="+wifi+(awayAt==NONE?"":" for "+(now-awayAt)/1000+"s");
        return confirmed;
    }
    String status(long now, long gap) {
        if (!healthy) return "WAITING";
        if (confirmed == State.ABSENT) return "ABSENT";
        if (selectedAt != NONE && now - selectedAt <= gap && confirmed == State.PRESENT) return "PRESENT";
        return rescueRequested || confirmed == State.PRESENT ? "VERIFY" : "WAITING";
    }
}
