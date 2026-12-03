package server.websocket;

import chess.ChessGame;
import chess.ChessMove;
import chess.InvalidMoveException;
import com.google.gson.Gson;
import dataaccess.AuthDAO;
import dataaccess.DataAccessException;
import dataaccess.GameDAO;
import io.javalin.websocket.*;
import model.AuthData;
import model.GameData;
import service.GameService;
import websocket.commands.MakeMoveCommand;
import websocket.commands.UserGameCommand;
import websocket.messages.ErrorMessage;
import websocket.messages.LoadGameMessage;
import websocket.messages.NotificationMessage;

import javax.xml.crypto.Data;

public class WebSocketHandler implements WsConnectHandler, WsMessageHandler, WsCloseHandler {
    private final Gson gson = new Gson();
    private final ConnectionManager manager = new ConnectionManager();
    private final GameDAO gameDAO;
    private final AuthDAO authDAO;

    public WebSocketHandler(AuthDAO authDAO, GameDAO gameDAO) {
        this.authDAO = authDAO;
        this.gameDAO = gameDAO;
    }

    @Override
    public void handleConnect(WsConnectContext context) {
        context.enableAutomaticPings();
    }

    @Override
    public void handleMessage(WsMessageContext context) {
        UserGameCommand cmd = gson.fromJson(context.message(), UserGameCommand.class);
        switch (cmd.getCommandType()) {
            case MAKE_MOVE -> makeMove(gson.fromJson(context.message(), MakeMoveCommand.class), context);
            case CONNECT -> connect(cmd, context);
            case LEAVE -> leave(cmd, context);
            case RESIGN -> resign(cmd, context);
        }
    }

    private void makeMove(MakeMoveCommand cmd, WsMessageContext context) {
        try {
            String token = cmd.getAuthToken();
            if (token == null) {
                manager.sendTo(context, new ErrorMessage("Error: unauthorized"));
                return;
            }

            AuthData auth = authDAO.getAuth(token);
            if (auth == null) {
                manager.sendTo(context, new ErrorMessage("Error: unauthorized"));
                return;
            }

            Integer gameID = cmd.getGameID();
            if (gameID == null) {
                manager.sendTo(context, new ErrorMessage("Error: bad request"));
                return;
            }
            GameData game = gameDAO.getGame(gameID);
            if (game == null) {
                manager.sendTo(context, new ErrorMessage("Error: bad request"));
                return;
            }
            String username = auth.username();
            if (!(username.equals(game.blackUsername()) || username.equals(game.whiteUsername()))) {
                manager.sendTo(context, new ErrorMessage("Error: bad request"));
                return;
            }
            if (game.gameOver()) {
                manager.sendTo(context, new ErrorMessage("Error: game is already over"));
                return;
            }
            System.out.println("Username: " + username);
            System.out.println("White player: " + game.whiteUsername());
            System.out.println("Black player: " + game.blackUsername());
            System.out.println("Current turn: " + game.game().getTeamTurn());
            if (game.game().getTeamTurn() == ChessGame.TeamColor.WHITE
                    && !username.equals(game.whiteUsername())) {
                manager.sendTo(context, new ErrorMessage("Error: not your turn"));
                return;
            }

            if (game.game().getTeamTurn() == ChessGame.TeamColor.BLACK
                    && !username.equals(game.blackUsername())) {
                manager.sendTo(context, new ErrorMessage("Error: not your turn"));
                return;
            }

            ChessMove move = cmd.getMove();
            try {
                game.game().makeMove(move);
            } catch (InvalidMoveException e) {
                manager.sendTo(context, new ErrorMessage("Error: invalid move"));
                return;
            }

            GameData updatedGame = new GameData(
                game.gameID(),
                game.whiteUsername(),
                game.blackUsername(),
                game.gameName(),
                game.game(),
                game.gameOver()
            );
            gameDAO.updateGame(updatedGame);

            manager.broadcast(
                gameID,
                new LoadGameMessage(game.game()),
                null
            );
            boolean checkmate = game.game().isInCheckmate(game.game().getTeamTurn());
            manager.broadcast(
                    gameID,
                    new NotificationMessage(username + " made a move"),
                    context
            );
            if (checkmate) {
                manager.broadcast(
                        gameID,
                        new NotificationMessage("Game over: checkmate"),
                        null
                );
            }


        } catch (DataAccessException e) {
            manager.sendTo(context, new ErrorMessage("Error: database error"));
        }
    }

    private void resign(UserGameCommand cmd, WsMessageContext context) {
        try {
            String token = cmd.getAuthToken();
            if (token == null) {
                manager.sendTo(context, new ErrorMessage("Error: unauthorized"));
                return;
            }

            AuthData auth = authDAO.getAuth(token);
            if (auth == null) {
                manager.sendTo(context, new ErrorMessage("Error: unauthorized"));
                return;
            }

            Integer gameID = cmd.getGameID();
            if (gameID == null) {
                manager.sendTo(context, new ErrorMessage("Error: bad request"));
                return;
            }
            GameData game = gameDAO.getGame(gameID);
            if (game == null) {
                manager.sendTo(context, new ErrorMessage("Error: bad request"));
                return;
            }
            String username = auth.username();
            if (!(username.equals(game.blackUsername()) || username.equals(game.whiteUsername()))) {
                manager.sendTo(context, new ErrorMessage("Error: bad request"));
                return;
            }
            if (game.gameOver()) {
                manager.sendTo(context, new ErrorMessage("Error: game is already over"));
                return;
            }
            GameData updatedGame = new GameData(
                    game.gameID(),
                    game.whiteUsername(),
                    game.blackUsername(),
                    game.gameName(),
                    game.game(),
                    true
            );

            gameDAO.updateGame(updatedGame);

            manager.broadcast(
                gameID,
                new NotificationMessage(username + " resigned"),
                null
            );
        } catch (DataAccessException e) {
            manager.sendTo(context, new ErrorMessage("Error: database error"));
        }



    }

    private void leave(UserGameCommand cmd, WsMessageContext context) {
        try {
            String token = cmd.getAuthToken();
            if (token == null) {
                manager.sendTo(context, new ErrorMessage("Error: unauthorized"));
                return;
            }

            AuthData auth = authDAO.getAuth(token);
            if (auth == null) {
                manager.sendTo(context, new ErrorMessage("Error: unauthorized"));
                return;
            }

            Integer gameID = cmd.getGameID();
            if (gameID == null) {
                manager.sendTo(context, new ErrorMessage("Error: bad request"));
                return;
            }

            GameData game = gameDAO.getGame(gameID);
            if (game == null) {
                manager.sendTo(context, new ErrorMessage("Error: bad request"));
                return;
            }

            String username = auth.username();
            if (username.equals(game.whiteUsername())) {
                GameData updatedGame = new GameData(
                        game.gameID(),
                        null,
                        game.blackUsername(),
                        game.gameName(),
                        game.game(),
                        game.gameOver()
                );
                gameDAO.updateGame(updatedGame);
            } else if (username.equals(game.blackUsername())) {
                GameData updatedGame = new GameData(
                        game.gameID(),
                        game.whiteUsername(),
                        null,
                        game.gameName(),
                        game.game(),
                        game.gameOver()
                        );
                gameDAO.updateGame(updatedGame);
            }
            manager.broadcast(
                    gameID,
                    new NotificationMessage(username + " left the game"),
                    context
            );
            manager.leave(context);

        } catch (DataAccessException e) {
            manager.sendTo(context, new ErrorMessage("Error: database error"));
        }
    }

    private void connect(UserGameCommand cmd, WsMessageContext context) {
        try {
            String token = cmd.getAuthToken();
            AuthData auth = authDAO.getAuth(token);

            if (auth == null) {
                manager.sendTo(context, new ErrorMessage("Error: unauthorized"));
                return;
            }
            Integer gameID = cmd.getGameID();
            if (gameID == null) {
                manager.sendTo(context, new ErrorMessage("Error: bad request"));
                return;
            }

            GameData game = gameDAO.getGame(gameID);
            if (game == null) {
                manager.sendTo(context, new ErrorMessage("Error: bad request"));
                return;
            }

            String username = auth.username();
//            String playerColor;
//
//            if (username.equals(game.whiteUsername())) {
//                playerColor = "WHITE";
//            } else if (username.equals(game.blackUsername())) {
//                playerColor = "BLACK";
//            } else {
//                playerColor = "something_different_need_to_replace";
//            }

            manager.join(gameID, context);
            manager.sendTo(context, new LoadGameMessage(game.game()));
            manager.broadcast(
                gameID,
                new NotificationMessage(username + " joined the game"),
                context
            );
        } catch (DataAccessException e) {
            manager.sendTo(context, new ErrorMessage("Error: database error"));
        }
    }

    @Override
    public void handleClose(WsCloseContext context) {
        manager.leave(context);
    }
}
