package com.example.addon.modules;

import com.example.addon.AddonTemplate;
import com.example.addon.utils.FileUtils;
import meteordevelopment.meteorclient.events.game.ReceiveMessageEvent;
import meteordevelopment.meteorclient.systems.modules.Module;
import meteordevelopment.orbit.EventHandler;
import com.sun.net.httpserver.HttpServer;
import org.java_websocket.WebSocket;
import org.java_websocket.handshake.ClientHandshake;
import org.java_websocket.server.WebSocketServer;

import java.io.*;
import java.net.InetSocketAddress;
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;

public class ChatWeb extends Module {
    private HttpServer httpServer;
    private ChatWebSocketServer wsServer;

    public ChatWeb() {
        super(AddonTemplate.CATEGORY, "chat-web", "View and send chat from a browser");
    }

    @Override
    public void onActivate() {
        // start websocket server on 8081
        wsServer = new ChatWebSocketServer(8081);
        wsServer.start();

        // start HTTP server on 8080
        try {
            httpServer = HttpServer.create(new InetSocketAddress(8080), 0);
            httpServer.createContext("/", exchange -> {
                String html = """
                    <!DOCTYPE html>
                    <html>
                    <head>
                        <title>Minecraft Chat</title>
                        <style>
                            * { box-sizing: border-box; margin: 0; padding: 0; }
                            body { background: #1a1a1a; color: #fff; font-family: monospace; display: flex; flex-direction: column; height: 100vh; }
                            #log { flex: 1; overflow-y: auto; padding: 10px; display: flex; flex-direction: column; gap: 4px; }
                            .msg { padding: 4px 8px; background: #2a2a2a; border-radius: 4px; word-break: break-all; }
                            #input-area { display: flex; padding: 10px; gap: 8px; background: #111; }
                            #msg-input { flex: 1; padding: 8px; background: #2a2a2a; border: 1px solid #444; color: #fff; border-radius: 4px; font-family: monospace; }
                            #send-btn { padding: 8px 16px; background: #4a9eff; border: none; color: #fff; border-radius: 4px; cursor: pointer; }
                        </style>
                    </head>
                    <body>
                        <div id="log"></div>
                        <div id="input-area">
                            <input id="msg-input" type="text" placeholder="Type a message..." maxlength="256"/>
                            <button id="send-btn">Send</button>
                        </div>
                        <script>
                            const log = document.getElementById('log');
                            const input = document.getElementById('msg-input');
                            const btn = document.getElementById('send-btn');
                            const ws = new WebSocket('ws://localhost:8081');

                            ws.onmessage = e => {
                                const div = document.createElement('div');
                                div.className = 'msg';
                                div.textContent = e.data;
                                log.appendChild(div);
                                log.scrollTop = log.scrollHeight;
                            };

                            function send() {
                                const text = input.value.trim();
                                if (text && ws.readyState === WebSocket.OPEN) {
                                    ws.send(text);
                                    input.value = '';
                                }
                            }

                            btn.onclick = send;
                            input.onkeydown = e => { if (e.key === 'Enter') send(); };
                        </script>
                    </body>
                    </html>
                    """;
                byte[] bytes = html.getBytes();
                exchange.sendResponseHeaders(200, bytes.length);
                exchange.getResponseBody().write(bytes);
                exchange.getResponseBody().close();
            });
            httpServer.start();
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    @EventHandler
    private void onChat(ReceiveMessageEvent event) {
        if (wsServer == null) return;
        String msg = event.getMessage().getString();
        wsServer.broadcast(msg);
    }

    @Override
    public void onDeactivate() {
        if (wsServer != null) try { wsServer.stop(); } catch (Exception e) { e.printStackTrace(); }
        if (httpServer != null) httpServer.stop(0);
    }

    // WebSocket server inner class
    private class ChatWebSocketServer extends WebSocketServer {
        private final Set<WebSocket> clients = Collections.synchronizedSet(new HashSet<>());

        public ChatWebSocketServer(int port) {
            super(new InetSocketAddress(port));
        }

        @Override
        public void onOpen(WebSocket conn, ClientHandshake handshake) {
            clients.add(conn);
        }

        @Override
        public void onClose(WebSocket conn, int code, String reason, boolean remote) {
            clients.remove(conn);
        }

        @Override
        public void onMessage(WebSocket conn, String message) {
            // browser sent a message, type it in game
            if (mc.player != null) {
                String trimmedMessage = message.trim();

                if (trimmedMessage.startsWith("/") || trimmedMessage.startsWith("\\")) {
                    mc.execute(() -> mc.player.networkHandler.sendChatCommand(trimmedMessage));
                }else{
                    mc.execute(() -> mc.player.networkHandler.sendChatMessage(trimmedMessage));
                }
            }
        }

        @Override
        public void onError(WebSocket conn, Exception e) {
            e.printStackTrace();
        }

        @Override
        public void onStart() {}

        public void broadcast(String msg) {
            synchronized (clients) {
                for (WebSocket client : clients) {
                    if (client.isOpen()) client.send(msg);
                }
            }
        }
    }
}
