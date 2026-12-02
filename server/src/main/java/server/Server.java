package server;

import com.google.gson.Gson;
import dataaccess.*;
import dataaccess.sql.MySqlAuthDAO;
import dataaccess.sql.MySqlGameDAO;
import dataaccess.sql.MySqlUserDAO;
import io.javalin.Javalin;
import model.*;
import server.websocket.WebSocketHandler;
import service.*;

import java.util.Map;

public class Server {

    private final Javalin javalin;
    private final UserService userService;
    private final GameService gameService;
    private final ClearService clearService;
    private final Gson gson = new Gson();
    private final WebSocketHandler webSocketHandler;

    public Server() {

        try {
            DatabaseInitializer.initialize();
        } catch (DataAccessException e) {
            throw new RuntimeException("Unable to initialize database", e);
        }

        UserDAO userDAO = new MySqlUserDAO();
        GameDAO gameDAO = new MySqlGameDAO();
        AuthDAO authDAO = new MySqlAuthDAO();

        webSocketHandler = new WebSocketHandler(authDAO, gameDAO);

        userService = new UserService(userDAO, authDAO);
        gameService = new GameService(gameDAO, authDAO);
        clearService = new ClearService(userDAO, gameDAO, authDAO);

        javalin = Javalin.create(config -> config.staticFiles.add("web"));
        registerRoutes();
        registerExceptionHandlers();
    }
    private void registerRoutes() {
        javalin.delete("/db", ctx -> { clearService.clear(); ctx.result("{}"); });
        javalin.post("/user", ctx -> {
            RegisterRequest request = gson.fromJson(ctx.body(), RegisterRequest.class);
            RegisterResult result = userService.register(request);
            ctx.result(gson.toJson(result));
        });
        javalin.post("/session", ctx -> {
            LoginRequest request = gson.fromJson(ctx.body(), LoginRequest.class);
            LoginResult result = userService.login(request);
            ctx.result(gson.toJson(result));
        });
        javalin.delete("/session", ctx -> {
            String token = ctx.header("authorization");
            userService.logout(token);
            ctx.result("{}");
        });
        javalin.get("/game", ctx -> {
            String token = ctx.header("authorization");
            ctx.result(gson.toJson(gameService.listGames(token)));
        });
        javalin.post("/game", ctx -> {
            String token = ctx.header("authorization");
            CreateGameRequest request = gson.fromJson(ctx.body(), CreateGameRequest.class);
            CreateGameResult game =  gameService.createGame(request, token);
            ctx.result(gson.toJson(game));
        });
        javalin.put("/game", ctx -> {
            String token = ctx.header("authorization");
            JoinGameRequest request = gson.fromJson(ctx.body(), JoinGameRequest.class);
            gameService.joinGame(request, token);
            ctx.result("{}");
        });
        javalin.ws("/ws", ws -> {
            ws.onConnect(webSocketHandler::handleConnect);
            ws.onMessage(webSocketHandler::handleMessage);
            ws.onClose(webSocketHandler::handleClose);
        });
    }

    private void registerExceptionHandlers() {
        javalin.exception(BadRequestException.class, (e, ctx) -> {
            ctx.status(400);
            ctx.result(gson.toJson(Map.of("message", e.getMessage())));
        });
        javalin.exception(UnauthorizedException.class, (e, ctx) -> {
            ctx.status(401);
            ctx.result(gson.toJson(Map.of("message", e.getMessage())));
        });
        javalin.exception(AlreadyTakenException.class, (e, ctx) -> {
            ctx.status(403);
            ctx.result(gson.toJson(Map.of("message", e.getMessage())));
        });
        javalin.exception(Exception.class, (e, ctx) -> {
            ctx.status(500);
            ctx.result(gson.toJson(Map.of("message", "Error: " + e.getMessage())));
        });

    }








    public int run(int desiredPort) {
        javalin.start(desiredPort);
        return javalin.port();
    }

    public void stop() {
        javalin.stop();
    }
}
