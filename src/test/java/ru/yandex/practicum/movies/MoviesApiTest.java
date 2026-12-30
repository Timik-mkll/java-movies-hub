package ru.yandex.practicum.movies;

import com.google.gson.Gson;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import ru.yandex.practicum.movies.model.Movie;
import ru.yandex.practicum.movies.server.MoviesServer;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.*;

public class MoviesApiTest {
    private static final String BASE = "http://localhost:8080";
    private static final String CT_JSON = "application/json; charset=UTF-8";
    private static MoviesServer server;
    private static HttpClient client;
    private final Gson gson = new Gson();

    @BeforeAll
    static void beforeAll() {
        client = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(2))
                .build();
        server = new MoviesServer();
        server.start();
    }

    @AfterAll
    static void afterAll() {
        server.stop();
    }

    @BeforeEach
    void beforeEach() {
        server.clearStore();
    }

    @Test
    void getMovies_whenEmpty_returnsEmptyArray() throws Exception {
        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create(BASE + "/movies"))
                .GET()
                .build();

        HttpResponse<String> resp =
                client.send(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));

        assertEquals(200, resp.statusCode(), "GET /movies должен вернуть 200");

        String contentTypeHeaderValue =
                resp.headers().firstValue("Content-Type").orElse("");
        assertEquals("application/json; charset=UTF-8", contentTypeHeaderValue,
                "Content-Type должен содержать формат данных и кодировку");

        String body = resp.body().trim();
        assertTrue(body.startsWith("[") && body.endsWith("]"),
                "Ожидается JSON-массив");
    }

    @Test
    void createMovie_whenValid_returns201WithId() throws Exception {
        String json = """
                {"title":"Dark Knight","year":2010}
                """;

        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create(BASE + "/movies"))
                .header("Content-Type", CT_JSON)
                .POST(HttpRequest.BodyPublishers.ofString(json, StandardCharsets.UTF_8))
                .build();

        HttpResponse<String> response = client.send(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));

        assertEquals(201, response.statusCode());

        String contentType = response.headers().firstValue("Content-Type").orElse("");
        assertEquals("application/json; charset=UTF-8", contentType);

        Movie created = gson.fromJson(response.body(), Movie.class);
        assertTrue(created.getId() > 0);
        assertEquals("Dark Knight", created.getTitle());
        assertEquals(2010, created.getYear());
    }

    @Test
    void getMovies_whenFilterByYear_returnsMatchingMovies() throws Exception {
        String body1 = "{\"title\":\"Dark Knight\",\"year\":2008}";
        String body2 = "{\"title\":\"PixeLand\",\"year\":2010}";

        HttpRequest req1 = HttpRequest.newBuilder()
                .uri(URI.create(BASE + "/movies"))
                .header("Content-Type", CT_JSON)
                .POST(HttpRequest.BodyPublishers.ofString(body1, StandardCharsets.UTF_8))
                .build();
        HttpRequest req2 = HttpRequest.newBuilder()
                .uri(URI.create(BASE + "/movies"))
                .header("Content-Type", CT_JSON)
                .POST(HttpRequest.BodyPublishers.ofString(body2, StandardCharsets.UTF_8))
                .build();

        client.send(req1, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        client.send(req2, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));

        HttpRequest filterReq = HttpRequest.newBuilder()
                .uri(URI.create(BASE + "/movies?year=2008"))
                .GET()
                .build();

        HttpResponse<String> resp = client.send(filterReq, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        assertEquals(200, resp.statusCode());
        assertEquals(CT_JSON, resp.headers().firstValue("Content-Type").orElse(""));

        Movie[] movies = gson.fromJson(resp.body(), Movie[].class);
        assertEquals(1, movies.length);
        assertEquals("Dark Knight", movies[0].getTitle());
    }

    @Test
    void getMovies_whenYearIsNotNumber_returns400() throws Exception {
        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create(BASE + "/movies?year=abc"))
                .GET()
                .build();

        HttpResponse<String> resp = client.send(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        assertEquals(400, resp.statusCode());
        assertTrue(resp.body().contains("error"));
    }

    @Test
    void getMovieById_whenExists_returns200_andWhenMissing_returns404() throws Exception {
        String createJson = "{\"title\":\"Start\",\"year\":2010}";
        HttpRequest createReq = HttpRequest.newBuilder()
                .uri(URI.create(BASE + "/movies"))
                .header("Content-Type", CT_JSON)
                .POST(HttpRequest.BodyPublishers.ofString(createJson, StandardCharsets.UTF_8))
                .build();

        HttpResponse<String> createResp = client.send(createReq,
                HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        Movie created = gson.fromJson(createResp.body(), Movie.class);

        HttpRequest getReq = HttpRequest.newBuilder()
                .uri(URI.create(BASE + "/movies/" + created.getId()))
                .GET()
                .build();
        HttpResponse<String> getResp = client.send(getReq, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        assertEquals(200, getResp.statusCode());
        assertEquals("Start", gson.fromJson(getResp.body(), Movie.class).getTitle());

        HttpRequest missingReq = HttpRequest.newBuilder()
                .uri(URI.create(BASE + "/movies/999999"))
                .GET()
                .build();
        HttpResponse<String> missingResp = client.send(missingReq,
                HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        assertEquals(404, missingResp.statusCode());
    }

    @Test
    void deleteMovie_whenExists_returns204_andWhenMissing_returns404() throws Exception {
        String createJson = "{\"title\":\"Memento\",\"year\":2000}";
        HttpRequest createReq = HttpRequest.newBuilder()
                .uri(URI.create(BASE + "/movies"))
                .header("Content-Type", CT_JSON)
                .POST(HttpRequest.BodyPublishers.ofString(createJson, StandardCharsets.UTF_8))
                .build();
        Movie created = gson.fromJson(
                client.send(createReq, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8)).body(),
                Movie.class
        );

        HttpRequest delReq = HttpRequest.newBuilder()
                .uri(URI.create(BASE + "/movies/" + created.getId()))
                .DELETE()
                .build();
        HttpResponse<String> delResp = client.send(delReq, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        assertEquals(204, delResp.statusCode());

        HttpResponse<String> againResp = client.send(delReq,
                HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        assertEquals(404, againResp.statusCode());
    }

    @Test
    void createMovie_negativeCases_returnExpectedStatuses() throws Exception {
        int tooLate = LocalDate.now().getYear() + 2;

        assertEquals(415, post("/movies", "text/plain; charset=UTF-8", "{\"title\":\"A\",\"year\":2020}").statusCode());
        assertEquals(400, post("/movies", CT_JSON, "{broken").statusCode());
        assertEquals(422, post("/movies", CT_JSON, "{\"title\":\"  \",\"year\":2020}").statusCode());
        assertEquals(422, post("/movies",
                CT_JSON, "{\"title\":\"" + "a".repeat(101) + "\",\"year\":2020}").statusCode());
        assertEquals(422, post("/movies", CT_JSON, "{\"title\":\"Old\",\"year\":1887}").statusCode());
        assertEquals(422, post("/movies", CT_JSON, "{\"title\":\"New\",\"year\":" + tooLate + "}").statusCode());
    }

    @Test
    void idAndYear_edgeCases_handled() throws Exception {
        assertEquals(400, get("/movies/abc").statusCode());
        assertEquals(400, delete("/movies/abc").statusCode());

        HttpResponse<String> emptyYear = get("/movies?year=1999");
        assertEquals(200, emptyYear.statusCode());
        assertEquals("[]", emptyYear.body().trim());
    }

    @Test
    void unsupportedMethod_returns405() throws Exception {
        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create(BASE + "/movies"))
                .PUT(HttpRequest.BodyPublishers.noBody())
                .build();
        HttpResponse<String> resp = client.send(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        assertEquals(405, resp.statusCode());
    }

    private HttpResponse<String> get(String path) throws Exception {
        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create(BASE + path))
                .GET()
                .build();
        return client.send(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
    }

    private HttpResponse<String> post(String path, String contentType, String body) throws Exception {
        HttpRequest.Builder builder = HttpRequest.newBuilder()
                .uri(URI.create(BASE + path))
                .POST(HttpRequest.BodyPublishers.ofString(body, StandardCharsets.UTF_8));
        if (contentType != null) {
            builder.header("Content-Type", contentType);
        }
        return client.send(builder.build(), HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
    }

    private HttpResponse<String> delete(String path) throws Exception {
        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create(BASE + path))
                .DELETE()
                .build();
        return client.send(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
    }
}