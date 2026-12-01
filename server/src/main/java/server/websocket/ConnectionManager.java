package server.websocket;

import com.google.gson.Gson;
import io.javalin.websocket.WsContext;

import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

public class ConnectionManager {
    private final Map<String, Set<WsContext>> games = new ConcurrentHashMap<>();
    private final Gson gson = new Gson();

    public void join(String game, WsContext context) {
        games.computeIfAbsent(game, key -> ConcurrentHashMap.newKeySet()).add(context);
    }

    public void leave(String game, WsContext context) {
        Set<WsContext> players = games.get(game);
        if (players != null) {
            players.remove(context);
        }
    }
}
