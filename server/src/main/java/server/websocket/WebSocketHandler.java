package server.websocket;

import com.google.gson.Gson;
import io.javalin.websocket.*;
import websocket.commands.MakeMoveCommand;
import websocket.commands.UserGameCommand;

public class WebSocketHandler implements WsConnectHandler, WsMessageHandler, WsCloseHandler {
    private final Gson gson = new Gson();
    private final ConnectionManager manager = new ConnectionManager();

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

    private void connect(UserGameCommand cmd, WsMessageContext context) {
        Integer gameID = cmd.getGameID();
        manager.join(gameID, context);
    }

    @Override
    public void handleClose(WsCloseContext context) {
        manager.leave(context);
    }
}
