package com.example.blebeacondetector

/** All timestamps use elapsedRealtime (not wall clock). Called only from the service's main looper. */
internal class PresenceTracker {
    enum class State { UNKNOWN, PRESENT, ABSENT }
    var state = State.UNKNOWN
        private set
    var lastSeen: Long? = null
        private set
    private var candidateSince: Long? = null
    private var observedSince: Long? = null

    fun reset(now: Long) {
        state = State.UNKNOWN
        lastSeen = null
        candidateSince = null
        observedSince = now
    }

    /** A known scan failure is not evidence that the beacon left. */
    fun suspendObservation() {
        observedSince = null
        candidateSince = null
        lastSeen = null
    }

    fun resumeObservation(now: Long) {
        if (observedSince == null) observedSince = now
    }

    fun see(at: Long, gap: Long) {
        val start = observedSince ?: return
        if (at < start) return
        val previous = lastSeen
        if (previous != null && at <= previous) return
        if (previous == null || at - previous > gap) candidateSince = at
        if (candidateSince == null) candidateSince = at
        lastSeen = at
    }

    /** Return a transition only once; UNKNOWN never publishes an absence before its full timeout. */
    fun evaluate(now: Long, enter: Long, exit: Long, gap: Long): State? {
        val start = observedSince ?: return null
        val seen = lastSeen
        if (seen != null && now - seen <= gap) {
            val since = candidateSince ?: now
            if (state != State.PRESENT && now - since >= enter) {
                state = State.PRESENT
                return state
            }
        } else {
            candidateSince = null
            val lastEvidence = maxOf(start, seen ?: start)
            if (state != State.ABSENT && now - lastEvidence >= exit) {
                state = State.ABSENT
                return state
            }
        }
        return null
    }
}
