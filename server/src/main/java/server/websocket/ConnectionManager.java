package server.websocket;

import com.google.gson.Gson;
import io.javalin.websocket.WsContext;

import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

public class ConnectionManager {
    private final Map<Integer, Set<WsContext>> games = new ConcurrentHashMap<>();
    private final Gson gson = new Gson();

    public void join(Integer game, WsContext context) {
        games.computeIfAbsent(game, key -> ConcurrentHashMap.newKeySet()).add(context);
    }

    public void leave(WsContext context) {
        for (Set<WsContext> players : games.values()) {
            players.remove(context);
        }
    }

    public void sendTo(WsContext context, Object message) {
        if (context.session.isOpen()) {
            context.send(gson.toJson(message));
        }
    }
    public void broadcast(Integer game, Object message, WsContext exclude) {
        for (WsContext player : games.getOrDefault(game, Set.of())) {
            if (exclude == null || player.session != exclude.session) {
                sendTo(player, message);
            }
        }
    }
}
