import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.net.InetSocketAddress;

public class AgentServer {
    public void start() throws IOException {
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 9795), 0);

        server.createContext("/ping", exchange -> {
            byte[] reply = "agent is up and running".getBytes();
            exchange.sendResponseHeaders(200, reply.length);
            exchange.getResponseBody().write(reply);
            exchange.close();
        });

        server.setExecutor(null);
        server.start();
    }
}
