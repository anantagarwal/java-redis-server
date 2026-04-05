package io.anant;

import io.anant.command.CommandRegistry;
import io.anant.resp.RespParser;
import io.anant.store.InMemoryStore;

import java.io.IOException;
import java.io.PrintStream;
import java.net.InetSocketAddress;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.channels.*;
import java.util.Iterator;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Non-blocking Redis server using Java NIO Selector — the Java equivalent of epoll.
 *
 * Flow (mirrors how epoll works in real Redis):
 *   1. ServerSocketChannel registers READ interest with the Selector
 *   2. Selector.select() blocks until at least one channel is ready (epoll_wait equivalent)
 *   3. For each ready SelectionKey:
 *      - ACCEPT → create client channel, register for READ
 *      - READ   → parse RESP, execute command, write response
 *
 * This demonstrates the IO multiplexing model that makes Redis fast.
 */
public class RedisServer {

    private static final int BUFFER_SIZE = 8192;

    private final int port;
    private final CommandRegistry registry;
    private final InMemoryStore store;
    private final RespParser parser;
    private final AtomicInteger connectedClients = new AtomicInteger(0);

    public RedisServer(int port, CommandRegistry registry, InMemoryStore store) {
        this.port = port;
        this.registry = registry;
        this.store = store;
        this.parser = new RespParser();
    }

    public void start() throws IOException {
        // Open a selector — this is backed by epoll on Linux, kqueue on macOS, IOCP on Windows
        Selector selector = Selector.open();

        // Non-blocking server socket
        ServerSocketChannel serverChannel = ServerSocketChannel.open();
        serverChannel.configureBlocking(false);
        serverChannel.bind(new InetSocketAddress(port));

        // Register the server channel with the selector for ACCEPT events
        serverChannel.register(selector, SelectionKey.OP_ACCEPT);

        // Force UTF-8 output so box-drawing characters render on all platforms
        PrintStream utf8Out = new PrintStream(System.out, true, StandardCharsets.UTF_8);

        utf8Out.println("╔══════════════════════════════════════════════╗");
        utf8Out.println("║    ⚡  Java Redis Server · IO Multiplexing    ║");
        utf8Out.println("╠══════════════════════════════════════════════╣");
        utf8Out.printf( "║  ▶ Listening on port %-24d║%n", port);
        utf8Out.println("║  ▶ Commands : PING · GET · SET               ║");
        utf8Out.printf( "║  ▶ Connect  : redis-cli -p %-18d║%n", port);
        utf8Out.println("╚══════════════════════════════════════════════╝");
        utf8Out.println();

        System.setOut(utf8Out); // all subsequent prints also use UTF-8

        // Event loop — equivalent to Redis's ae (Async Events) loop
        while (true) {
            // Blocks until at least one channel is ready → epoll_wait equivalent
            selector.select();

            Set<SelectionKey> selectedKeys = selector.selectedKeys();
            Iterator<SelectionKey> iter = selectedKeys.iterator();

            while (iter.hasNext()) {
                SelectionKey key = iter.next();
                iter.remove();

                try {
                    if (key.isAcceptable()) {
                        handleAccept(selector, serverChannel);
                    } else if (key.isReadable()) {
                        handleRead(key);
                    }
                } catch (IOException e) {
                    System.err.println("[ERROR] Client error: " + e.getMessage());
                    key.cancel();
                    key.channel().close();
                }
            }
        }
    }

    /**
     * Accept a new client connection and register it for READ events.
     * Analogous to epoll_ctl(epfd, EPOLL_CTL_ADD, clientFd, &event).
     */
    private void handleAccept(Selector selector, ServerSocketChannel serverChannel) throws IOException {
        SocketChannel clientChannel = serverChannel.accept();
        if (clientChannel == null) return;

        clientChannel.configureBlocking(false);
        clientChannel.register(selector, SelectionKey.OP_READ, ByteBuffer.allocate(BUFFER_SIZE));

        int total = connectedClients.incrementAndGet();
        System.out.printf("[CONNECT   ] %s  │  connected clients: %d%n",
                clientChannel.getRemoteAddress(), total);
    }

    /**
     * Read data from a ready client channel, parse RESP, execute command, send response.
     */
    private void handleRead(SelectionKey key) throws IOException {
        SocketChannel clientChannel = (SocketChannel) key.channel();
        ByteBuffer buffer = (ByteBuffer) key.attachment();

        int bytesRead = clientChannel.read(buffer);

        if (bytesRead == -1) {
            // Client disconnected
            int total = connectedClients.decrementAndGet();
            System.out.printf("[DISCONNECT] %s  │  connected clients: %d%n",
                    clientChannel.getRemoteAddress(), total);
            key.cancel();
            clientChannel.close();
            return;
        }

        if (bytesRead == 0) return;

        // Try to parse one or more complete RESP frames from the buffer
        byte[] data = buffer.array();
        int totalRead = buffer.position();
        int offset = 0;

        while (offset < totalRead) {
            byte[] slice = new byte[totalRead - offset];
            System.arraycopy(data, offset, slice, 0, slice.length);

            RespParser.ParseResult result = parser.parse(slice, slice.length);
            if (result == null) break; // incomplete frame, wait for more data

            // ─── Print raw RESP to stdout for the demo ───────────────────────
            String rawResp = new String(slice, 0, result.bytesConsumed())
                    .replace("\r\n", "\\r\\n");
            System.out.println("[RESP IN ] " + rawResp);

            // ─── Execute the command ─────────────────────────────────────────
            String response = registry.execute(result.args(), store);

            // ─── Print response ──────────────────────────────────────────────
            System.out.println("[RESP OUT] " + response.replace("\r\n", "\\r\\n"));
            System.out.println();

            // ─── Send response back to client ────────────────────────────────
            clientChannel.write(ByteBuffer.wrap(response.getBytes()));

            offset += result.bytesConsumed();
        }

        // Shift any unprocessed bytes to the front of the buffer so the next
        // read() appends right after them. compact() is intentionally avoided
        // here: it copies [position..capacity) which includes uninitialised/stale
        // bytes and corrupts subsequent reads.
        int remaining = totalRead - offset;
        if (remaining > 0) {
            System.arraycopy(data, offset, data, 0, remaining);
        }
        buffer.position(remaining); // next read() will append from here
    }
}
