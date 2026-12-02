package client.websocket;


import jakarta.websocket.*;


import java.io.IOException;
import java.net.URI;

public class WebSocketFacade extends Endpoint {

    private Session session;

    public WebSocketFacade(String url) throws IOException, DeploymentException {
        WebSocketContainer container = ContainerProvider.getWebSocketContainer();
        this.session = container.connectToServer(this, URI.create(url));

    }

    @Override
    public void onOpen(Session session, EndpointConfig config) {
        this.session = session;
    }
}
