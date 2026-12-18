package laundrytrack.api;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;

/** Sends HTTP requests with JSON to the LaundryTrack REST API and keeps the login token (JWT). */
public final class ApiClient {

    /** The API answered with an error: {"error": {"code": "...", "message": "..."}} */
    public static final class ApiException extends IOException {
        public final int status;
        ApiException(int status, String message) { super(message); this.status = status; }
    }

    private static final String BASE_URL =
            System.getenv().getOrDefault("LT_API_URL", "http://localhost:3000/api/v1");

    private static final HttpClient CLIENT =
            HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();

    private static final Gson GSON = new Gson();

    private static volatile String token;

    private ApiClient() {
    }

    public static boolean loggedIn() { return token != null; }

    public static void logout() { token = null; }

    /** Logs in, keeps the token and returns the user. */
    public static JsonObject login(String email, String password) throws IOException, InterruptedException {
        JsonObject body = new JsonObject();
        body.addProperty("email", email);
        body.addProperty("password", password);
        JsonObject result = send("POST", "/auth/login", body, false);
        token = result.get("token").getAsString();
        return result.getAsJsonObject("user");
    }

    public static JsonObject register(JsonObject body) throws IOException, InterruptedException {
        return send("POST", "/auth/register", body, false);
    }

    public static JsonObject get(String path) throws IOException, InterruptedException {
        return send("GET", path, null, true);
    }

    public static JsonObject post(String path, JsonObject body) throws IOException, InterruptedException {
        return send("POST", path, body, true);
    }

    public static JsonObject patch(String path, JsonObject body) throws IOException, InterruptedException {
        return send("PATCH", path, body, true);
    }

    public static JsonObject delete(String path) throws IOException, InterruptedException {
        return send("DELETE", path, null, true);
    }

    private static JsonObject send(String method, String path, JsonObject body, boolean authenticated)
            throws IOException, InterruptedException {

        HttpRequest.Builder builder = HttpRequest.newBuilder()
                .uri(URI.create(BASE_URL + path))
                .timeout(Duration.ofSeconds(20)) // the server itself waits up to 10 seconds for the SMS API
                .header("Accept", "application/json");

        if (authenticated) {
            String t = token;
            if (t == null) throw new ApiException(401, "Please log in first.");
            builder.header("Authorization", "Bearer " + t);
        }
        if (body == null) {
            builder.method(method, HttpRequest.BodyPublishers.noBody());
        } else {
            builder.header("Content-Type", "application/json")
                   .method(method, HttpRequest.BodyPublishers.ofString(GSON.toJson(body)));
        }

        HttpResponse<String> response = CLIENT.send(builder.build(), HttpResponse.BodyHandlers.ofString());
        int status = response.statusCode();
        if (status < 200 || status >= 300) throw new ApiException(status, errorMessage(status, response.body()));
        return JsonParser.parseString(response.body()).getAsJsonObject();
    }

    private static String errorMessage(int status, String body) {
        try {
            JsonElement message = JsonParser.parseString(body).getAsJsonObject().getAsJsonObject("error").get("message");
            return message.getAsString();
        } catch (RuntimeException e) {
            return "The server answered with HTTP " + status + ".";
        }
    }
}
