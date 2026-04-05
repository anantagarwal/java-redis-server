package io.anant;

import io.anant.command.CommandRegistry;
import io.anant.store.InMemoryStore;

/**
 * Entry point for the Java Redis Server.
 *
 * Usage:
 *   ./gradlew run                  (default port 6379)
 *   ./gradlew run --args="6380"    (custom port)
 */
public class Main {

    public static void main(String[] args) {
        int port = 6379;

        if (args.length >= 1) {
            try {
                port = Integer.parseInt(args[0]);
            } catch (NumberFormatException e) {
                System.err.println("[WARN] Invalid port '" + args[0] + "', using default 6379");
            }
        }

        CommandRegistry registry = CommandRegistry.defaultRegistry();
        InMemoryStore store = new InMemoryStore();
        RedisServer server = new RedisServer(port, registry, store);

        try {
            server.start();
        } catch (Exception e) {
            System.err.println("[FATAL] Server crashed: " + e.getMessage());
            e.printStackTrace();
            System.exit(1);
        }
    }
}