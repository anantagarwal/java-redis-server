package io.anant.resp;

/**
 * Encodes responses into RESP (Redis Serialization Protocol) format.
 */
public class RespEncoder {

    private static final String CRLF = "\r\n";

    /** +OK\r\n */
    public static String simpleString(String value) {
        return "+" + value + CRLF;
    }

    /** -ERR message\r\n */
    public static String error(String message) {
        return "-ERR " + message + CRLF;
    }

    /** $<len>\r\n<data>\r\n, or $-1\r\n for null */
    public static String bulkString(String value) {
        if (value == null) {
            return "$-1" + CRLF;
        }
        return "$" + value.length() + CRLF + value + CRLF;
    }

    /** :<number>\r\n */
    public static String integer(long value) {
        return ":" + value + CRLF;
    }

    /** *0\r\n — empty array (used to satisfy COMMAND / COMMAND DOCS) */
    public static String emptyArray() {
        return "*0" + CRLF;
    }
}
