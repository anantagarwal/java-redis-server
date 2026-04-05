package io.anant.command;

import io.anant.resp.RespEncoder;
import io.anant.store.InMemoryStore;

/**
 * Handles the SET command.
 *
 * Usage:
 *   SET key value → +OK
 *
 * This implementation supports only the basic form.
 * To add options like EX/PX/NX/XX, extend this handler.
 */
public class SetHandler implements CommandHandler {

    @Override
    public String handle(String[] args, InMemoryStore store) {
        if (args.length < 3) {
            return RespEncoder.error("wrong number of arguments for 'SET' command");
        }
        store.set(args[1], args[2]);
        return RespEncoder.simpleString("OK");
    }
}
