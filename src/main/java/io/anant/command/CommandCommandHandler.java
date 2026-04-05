package io.anant.command;

import io.anant.resp.RespEncoder;
import io.anant.store.InMemoryStore;

/**
 * Handles the COMMAND family used by redis-cli during startup.
 *
 * When redis-cli connects it sends "COMMAND DOCS" (Redis 7+) or just "COMMAND"
 * to fetch command metadata for tab-completion. We return an empty array (*0\r\n)
 * which is a valid response — it tells redis-cli "no documented commands",
 * and the CLI proceeds to show the prompt normally.
 *
 * Handles: COMMAND, COMMAND DOCS, COMMAND COUNT, COMMAND INFO, COMMAND LIST
 */
public class CommandCommandHandler implements CommandHandler {

    @Override
    public String handle(String[] args, InMemoryStore store) {
        // All subcommands (DOCS, COUNT, INFO, LIST) are satisfied by an empty array.
        // redis-cli uses this for tab-completion only; it doesn't need real data.
        return RespEncoder.emptyArray();
    }
}
