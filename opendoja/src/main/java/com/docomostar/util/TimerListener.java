package com.docomostar.util;

/**
 * Receives the events of a Star {@link Timer}.
 */
public interface TimerListener {
    /**
     * Called when the timer expires.
     *
     * @param timer the timer that expired
     */
    void timerExpired(Timer timer);
}
