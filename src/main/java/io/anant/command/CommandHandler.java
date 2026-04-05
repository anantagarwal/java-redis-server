package io.anant.command;

import io.anant.store.InMemoryStore;

/**
 * Contract for all Redis command handlers.
 *
 * To add a new command:
 *   1. Create a class that implements {@code CommandHandler}.
 *   2. Register it in {@link CommandRegistry}:
 *      {@code registry.register("MYCOMMAND", new MyCommandHandler());}
 *
 * That's it — the server picks it up automatically.
 */
public interface CommandHandler {

    /**
     * Handles the command.
     *
     * @param args  the tokenised command arguments (args[0] is the command name,
     *              args[1..] are the parameters)
     * @param store the shared in-memory key-value store
     * @return a fully formed RESP-encoded response string
     */
    String handle(String[] args, InMemoryStore store);
}
