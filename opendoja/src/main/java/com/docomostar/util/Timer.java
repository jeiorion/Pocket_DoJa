package com.docomostar.util;

/**
 * Star timer. It runs on the DoJa timer, so it keeps the same interval rules
 * and stops while the game is suspended.
 */
public final class Timer {
    private final com.nttdocomo.util.Timer timer = new com.nttdocomo.util.Timer();

    /**
     * Creates a one-shot timer with a 0 ms interval and no listener.
     */
    public Timer() {
    }

    public int getMinTimeInterval() {
        return timer.getMinTimeInterval();
    }

    public int getResolution() {
        return timer.getResolution();
    }

    public void setRepeat(boolean repeat) {
        timer.setRepeat(repeat);
    }

    public void setTime(int time) {
        timer.setTime(time);
    }

    /**
     * Sets the listener that receives timer events.
     *
     * @param listener the listener, or {@code null} to unregister it
     */
    public void setListener(TimerListener listener) {
        timer.setListener(listener == null ? null : expired -> listener.timerExpired(this));
    }

    public void start() {
        timer.start();
    }

    public void stop() {
        timer.stop();
    }

    public void dispose() {
        timer.dispose();
    }
}
