package com.docomostar.io;

/**
 * Star buffered reader.
 */
public class BufferedReader extends com.nttdocomo.io.BufferedReader {
    public BufferedReader(java.io.Reader in) {
        super(in);
    }

    public BufferedReader(java.io.Reader in, int size) {
        super(in, size);
    }
}
