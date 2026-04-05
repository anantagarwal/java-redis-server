package io.anant.command;

import io.anant.resp.RespEncoder;
import io.anant.store.InMemoryStore;

/**
 * Handles the PING command.
 *
 * Usage:
 *   PING        → +PONG
 *   PING hello  → +hello
 */
public class PingHandler implements CommandHandler {

    @Override
    public String handle(String[] args, InMemoryStore store) {
        if (args.length >= 2) {
            return RespEncoder.simpleString(args[1]);
        }
        return RespEncoder.simpleString("PONG");
    }
}
