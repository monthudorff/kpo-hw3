package vysh.gateway;

import org.junit.jupiter.api.Test;
import vysh.Http;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class GatewayTest {
    @Test void malformedMultipartReturnsBadRequest() throws Exception {
        var app = Gateway.app().start("127.0.0.1", 0);
        try (var client = HttpClient.newHttpClient()) {
            var url = URI.create("http://127.0.0.1:" + app.port() + "/submissions");
            for (var type : List.of("multipart/form-data", "multipart/form-data; boundary=missing")) {
                var request = HttpRequest.newBuilder(url)
                        .timeout(Duration.ofSeconds(5))
                        .header("Content-Type", type)
                        .POST(HttpRequest.BodyPublishers.ofString("abc")).build();
                var response = client.send(request, HttpResponse.BodyHandlers.ofString());
                assertEquals(400, response.statusCode(), type);
                assertFalse(Http.JSON.readTree(response.body()).path("error").asText().isBlank());
            }
        } finally {
            app.stop();
        }
    }
}
