package io.anant.resp;

import java.util.ArrayList;
import java.util.List;

/**
 * Parses RESP (Redis Serialization Protocol) frames from raw bytes.
 *
 * RESP format:
 *   *<count>\r\n          — array
 *   $<len>\r\n<data>\r\n  — bulk string
 *   +<text>\r\n           — simple string
 *   -<text>\r\n           — error
 *   :<num>\r\n            — integer
 */
public class RespParser {

    /**
     * Attempts to parse a complete RESP array (the standard command format) from
     * the given buffer. Returns a {@link ParseResult} with the parsed tokens and
     * the number of bytes consumed, or {@code null} if the buffer does not yet
     * hold a complete frame.
     */
    public ParseResult parse(byte[] buffer, int length) {
        if (length == 0) return null;

        String raw = new String(buffer, 0, length);
        if (!raw.startsWith("*")) return null;

        try {
            int pos = 0;
            int crlfPos = raw.indexOf("\r\n", pos);
            if (crlfPos < 0) return null;

            int arrayLen = Integer.parseInt(raw.substring(1, crlfPos));
            pos = crlfPos + 2;

            List<String> args = new ArrayList<>();
            for (int i = 0; i < arrayLen; i++) {
                if (pos >= raw.length()) return null;
                char type = raw.charAt(pos);
                if (type == '$') {
                    // Bulk string
                    crlfPos = raw.indexOf("\r\n", pos);
                    if (crlfPos < 0) return null;
                    int bulkLen = Integer.parseInt(raw.substring(pos + 1, crlfPos));
                    pos = crlfPos + 2;
                    if (pos + bulkLen + 2 > raw.length()) return null;
                    args.add(raw.substring(pos, pos + bulkLen));
                    pos = pos + bulkLen + 2; // skip data + \r\n
                } else {
                    // Inline (not standard for redis-cli but handle gracefully)
                    crlfPos = raw.indexOf("\r\n", pos);
                    if (crlfPos < 0) return null;
                    args.add(raw.substring(pos, crlfPos));
                    pos = crlfPos + 2;
                }
            }
            return new ParseResult(args.toArray(new String[0]), pos);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    public record ParseResult(String[] args, int bytesConsumed) {}
}
