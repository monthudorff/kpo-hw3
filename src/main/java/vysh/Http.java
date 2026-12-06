package vysh;

import com.fasterxml.jackson.databind.ObjectMapper;
import io.javalin.Javalin;
import io.javalin.http.HttpResponseException;

import java.io.IOException;
import java.net.URI;
import java.net.http.*;
import java.time.Duration;
import java.util.Map;

public final class Http {
    public static final ObjectMapper JSON = new ObjectMapper();
    private static final HttpClient CLIENT = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(2)).build();

    public static Javalin server() {
        return Javalin.create(config -> config.http.maxRequestSize = 16 * 1024 * 1024)
                .exception(HttpResponseException.class, (e, ctx) ->
                        ctx.status(e.getStatus()).json(Map.of("error", e.getMessage())))
                .exception(Exception.class, (e, ctx) -> {
                    e.printStackTrace();
                    ctx.status(500).json(Map.of("error", "Внутренняя ошибка сервиса"));
                });
    }

    public static <T> T call(String service, String method, String path, Object body, Class<T> type) {
        try {
            var payload = body == null ? HttpRequest.BodyPublishers.noBody()
                    : HttpRequest.BodyPublishers.ofByteArray(JSON.writeValueAsBytes(body));
            var request = HttpRequest.newBuilder(URI.create("http://" + service + ":8080" + path))
                    .timeout(Duration.ofSeconds(service.equals("store") ? 5 : 10))
                    .header("Content-Type", "application/json").method(method, payload).build();
            var response = CLIENT.send(request, HttpResponse.BodyHandlers.ofByteArray());
            if (response.statusCode() >= 400) {
                String error = JSON.readTree(response.body()).path("error").asText("Ошибка сервиса");
                int code = response.statusCode() == 500 ? 502 : response.statusCode();
                throw new HttpResponseException(code, service + ": " + error);
            }
            return JSON.readValue(response.body(), type);
        } catch (HttpTimeoutException e) {
            throw new HttpResponseException(504, service + " не ответил вовремя");
        } catch (IOException e) {
            throw new HttpResponseException(503, service + " недоступен или вернул некорректный ответ");
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new HttpResponseException(503, "Запрос к " + service + " прерван");
        }
    }
}
