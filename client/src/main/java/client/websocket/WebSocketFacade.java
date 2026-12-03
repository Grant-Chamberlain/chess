package client.websocket;


import chess.ChessGame;
import chess.ChessMove;
import jakarta.websocket.*;
import com.google.gson.Gson;
import com.google.gson.JsonObject;
import websocket.commands.MakeMoveCommand;
import websocket.commands.UserGameCommand;
import websocket.messages.*;

import java.io.IOException;
import java.net.URI;
import java.util.function.Consumer;

public class WebSocketFacade extends Endpoint {

    private Session session;
    private final Gson gson = new Gson();
    private ChessGame currentGame;
    private Consumer<ChessGame> gameUpdateListener;
    private volatile boolean gameOver = false;

    public WebSocketFacade(String url) throws IOException, DeploymentException {
        WebSocketContainer container = ContainerProvider.getWebSocketContainer();
        this.session = container.connectToServer(this, URI.create(url));

    }

    @Override
    public void onOpen(Session session, EndpointConfig config) {
        this.session = session;

        session.addMessageHandler(new MessageHandler.Whole<String>() {
            @Override
            public void onMessage(String message) {
                JsonObject json = gson.fromJson(message, JsonObject.class);

                ServerMessage.ServerMessageType type =
                        gson.fromJson(json.get("serverMessageType"),
                                ServerMessage.ServerMessageType.class);


                switch (type) {
                    case LOAD_GAME:
                        LoadGameMessage loadGame = gson.fromJson(message, LoadGameMessage.class);



                        boolean updateCheck = currentGame != null;
                        currentGame = loadGame.getGame();

                        synchronized (WebSocketFacade.this) {
                            WebSocketFacade.this.notifyAll();
                        }

                        if (updateCheck && gameUpdateListener != null) {
                            gameUpdateListener.accept(currentGame);
                        }

                        break;

                    case NOTIFICATION:
                        NotificationMessage notification = gson.fromJson(message, NotificationMessage.class);

                        String text = notification.getNotification();
                        System.out.println(text);

                        if (text.contains("resigned")) {
                            gameOver = true;
                            System.out.println("Game over. No more moves can be made.");
                        }
                        break;

                    case ERROR:
                        ErrorMessage error = gson.fromJson(message, ErrorMessage.class);
                        System.out.println("Error: " + error.getError());
                        break;
                }
            }
        });

    }

    public void send(Object message) throws IOException {
        session.getBasicRemote().sendText(gson.toJson(message));
        }

    public void connect(String authToken, Integer gameID) throws IOException {
        UserGameCommand cmd = new UserGameCommand(
            UserGameCommand.CommandType.CONNECT,
            authToken,
            gameID
        );
        send(cmd);
    }

    public ChessGame getCurrentGame() {
        return currentGame;
    }

    public synchronized ChessGame waitForGame() throws InterruptedException {
        while (currentGame == null) {
            wait();
        }
        return currentGame;
    }

    public void makeMove(String authToken, Integer gameID, ChessMove move) throws IOException {
        if (gameOver) {
            throw new IllegalStateException("The game is over. You cannot make another move.");
        }

        MakeMoveCommand cmd = new MakeMoveCommand(authToken, gameID, move);
        send(cmd);
    }

    public void setGameUpdateListener(Consumer<ChessGame> listener) {
        this.gameUpdateListener = listener;
    }

    public void leave(String authToken, Integer gameID) throws IOException {
        UserGameCommand cmd = new UserGameCommand(
            UserGameCommand.CommandType.LEAVE,
            authToken,
            gameID
        );
        send(cmd);
    }

    public void close() throws IOException {
        if (session != null && session.isOpen()) {
            session.close();
        }
    }

    public void resign(String authToken, Integer gameID) throws IOException {
        UserGameCommand cmd = new UserGameCommand(
            UserGameCommand.CommandType.RESIGN,
            authToken,
            gameID
        );
        send(cmd);
    }
}
