package io.anant.command;

import io.anant.resp.RespEncoder;
import io.anant.store.InMemoryStore;

/**
 * Handles the GET command.
 *
 * Usage:
 *   GET key → $<len>\r\n<value>\r\n   (or $-1\r\n if key not found)
 */
public class GetHandler implements CommandHandler {

    @Override
    public String handle(String[] args, InMemoryStore store) {
        if (args.length < 2) {
            return RespEncoder.error("wrong number of arguments for 'GET' command");
        }
        String value = store.get(args[1]);
        return RespEncoder.bulkString(value); // returns $-1\r\n if null
    }
}
