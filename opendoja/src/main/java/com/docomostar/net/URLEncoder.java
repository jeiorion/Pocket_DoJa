package com.docomostar.net;

/**
 * Star URL encoder.
 */
public final class URLEncoder {
    private URLEncoder() {
    }

    public static String encode(String str) {
        return com.nttdocomo.net.URLEncoder.encode(str);
    }
}
