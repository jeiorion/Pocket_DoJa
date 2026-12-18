package com.nttdocomo.opt.device;

/**
 * The optional code reader of early handsets (before {@link com.nttdocomo.device.CodeReader}
 * became part of DoJa), used by games such as Chibiwan Friends. It works like the standard
 * code reader, which it passes every call to.
 */
public class CodeReader {
    public static final int CODE_AUTO = com.nttdocomo.device.CodeReader.CODE_AUTO;
    public static final int CODE_JAN8 = com.nttdocomo.device.CodeReader.CODE_JAN8;
    public static final int CODE_JAN13 = com.nttdocomo.device.CodeReader.CODE_JAN13;
    public static final int CODE_QR = com.nttdocomo.device.CodeReader.CODE_QR;
    public static final int CODE_UNKNOWN = com.nttdocomo.device.CodeReader.CODE_UNKNOWN;
    public static final int TYPE_BINARY = com.nttdocomo.device.CodeReader.TYPE_BINARY;
    public static final int TYPE_NUMBER = com.nttdocomo.device.CodeReader.TYPE_NUMBER;
    public static final int TYPE_ASCII = com.nttdocomo.device.CodeReader.TYPE_ASCII;
    public static final int TYPE_STRING = com.nttdocomo.device.CodeReader.TYPE_STRING;
    public static final int TYPE_UNKNOWN = com.nttdocomo.device.CodeReader.TYPE_UNKNOWN;

    private static final java.util.Map<Integer, CodeReader> READERS = new java.util.HashMap<>();

    private final com.nttdocomo.device.CodeReader reader;

    private CodeReader(com.nttdocomo.device.CodeReader reader) {
        this.reader = reader;
    }

    public static CodeReader getCodeReader(int id) {
        synchronized (READERS) {
            CodeReader existing = READERS.get(id);
            if (existing == null) {
                existing = new CodeReader(com.nttdocomo.device.CodeReader.getCodeReader(id));
                READERS.put(id, existing);
            }
            return existing;
        }
    }

    public int[] getAvailableCodes() {
        return reader.getAvailableCodes();
    }

    public void setCode(int code) {
        reader.setCode(code);
    }

    public void read() throws com.nttdocomo.system.InterruptedOperationException {
        reader.read();
    }

    public int getResultCode() {
        return reader.getResultCode();
    }

    public int getResultType() {
        return reader.getResultType();
    }

    public byte[] getBytes() {
        return reader.getBytes();
    }

    public String getString() {
        return reader.getString();
    }
}
