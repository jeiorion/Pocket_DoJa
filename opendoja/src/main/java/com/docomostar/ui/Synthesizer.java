package com.docomostar.ui;

/**
 * Star real-time synthesizer. openDoJa has no synthesizer to drive, so this one accepts the
 * sound data and messages a game sends and stays silent; the game runs on without that sound.
 */
public class Synthesizer {
    private static final int MESSAGE_NUM = 256;
    private static final int UCS_DATA_NUM = 16;
    private static final int UCS_DATA_SIZE = 64 * 1024;

    private static Synthesizer instance;
    private boolean playing;

    protected Synthesizer() {
    }

    /**
     * @param type the kind of synthesizer; every kind gets the same silent one
     */
    public static synchronized Synthesizer getSynthesizer(int type) {
        if (instance == null) {
            instance = new Synthesizer();
        }
        return instance;
    }

    public static int getAvailableMessageNum() {
        return MESSAGE_NUM;
    }

    public static int getAvailableUCSDataNum() {
        return UCS_DATA_NUM;
    }

    public static int getAvailableUCSDataSize() {
        return UCS_DATA_SIZE;
    }

    /** Accepts the custom sound data; nothing is played from it. */
    public static void setUCSData(byte[][] data, byte[] info) {
        if (data == null) {
            throw new NullPointerException("data");
        }
    }

    public void play() {
        playing = true;
    }

    public void stop() {
        playing = false;
    }

    /** Accepts a synthesizer message; nothing is played from it. */
    public void sendMessage(byte[] message, int offset, int length) {
        if (message == null) {
            throw new NullPointerException("message");
        }
        if (offset < 0 || length < 0 || offset + length > message.length) {
            throw new ArrayIndexOutOfBoundsException("offset/length");
        }
    }

    boolean isPlaying() {
        return playing;
    }
}
