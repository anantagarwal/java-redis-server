package io.anant.command;

import io.anant.resp.RespEncoder;
import io.anant.store.InMemoryStore;

import java.util.HashMap;
import java.util.Map;

/**
 * Registry of all supported Redis commands.
 *
 * Extend the server by calling {@link #register(String, CommandHandler)}
 * with any new command name and handler — no other code changes required.
 */
public class CommandRegistry {

    private final Map<String, CommandHandler> handlers = new HashMap<>();

    /**
     * Register a handler for a command name (case-insensitive).
     */
    public void register(String command, CommandHandler handler) {
        handlers.put(command.toUpperCase(), handler);
    }

    /**
     * Look up and execute the handler for {@code args[0]}.
     * Returns a RESP-encoded error response if the command is unknown.
     */
    public String execute(String[] args, InMemoryStore store) {
        if (args == null || args.length == 0) {
            return RespEncoder.error("empty command");
        }
        String name = args[0].toUpperCase();
        CommandHandler handler = handlers.get(name);
        if (handler == null) {
            return RespEncoder.error("unknown command '" + name + "'");
        }
        try {
            return handler.handle(args, store);
        } catch (Exception e) {
            return RespEncoder.error("ERR " + e.getMessage());
        }
    }

    /**
     * Build and return a default registry with PING, GET, SET registered.
     */
    public static CommandRegistry defaultRegistry() {
        CommandRegistry registry = new CommandRegistry();
        registry.register("PING",    new PingHandler());
        registry.register("GET",     new GetHandler());
        registry.register("SET",     new SetHandler());
        registry.register("COMMAND", new CommandCommandHandler()); // satisfies redis-cli startup
        return registry;
    }
}
