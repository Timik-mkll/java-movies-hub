package ru.yandex.practicum.movies.server;

import com.google.gson.JsonSyntaxException;
import com.sun.net.httpserver.HttpExchange;
import ru.yandex.practicum.movies.model.ErrorResponse;
import ru.yandex.practicum.movies.model.Movie;
import ru.yandex.practicum.movies.model.MovieCreateRequest;
import ru.yandex.practicum.movies.store.MovieStore;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

public class MoviesHandler extends BaseHttpHandler {
    private final MovieStore store;

    public MoviesHandler(MovieStore store) {
        this.store = store;
    }

    @Override
    public void handle(HttpExchange ex) throws IOException {
        String method = ex.getRequestMethod();
        String path = ex.getRequestURI().getPath();

        if ("/movies".equals(path)) {
            if ("GET".equalsIgnoreCase(method)) {
                handleGetMovies(ex);
                return;
            }
            if ("POST".equalsIgnoreCase(method)) {
                handleCreateMovie(ex);
                return;
            }
            sendJson(ex, 405, gson.toJson(new ErrorResponse("Метод не поддерживается", List.of(method))));
            return;
        }

        if (path.startsWith("/movies/")) {
            String rawId = path.substring("/movies/".length());
            if (rawId.isEmpty() || rawId.contains("/")) {
                sendJson(ex, 400, gson.toJson(new ErrorResponse("Некорректный ID", List.of("ID должен быть числом"))));
                return;
            }

            if ("GET".equalsIgnoreCase(method)) {
                handleGetMovieById(ex, rawId);
                return;
            }
            if ("DELETE".equalsIgnoreCase(method)) {
                handleDeleteMovie(ex, rawId);
                return;
            }
            sendJson(ex, 405, gson.toJson(new ErrorResponse("Метод не поддерживается", List.of(method))));
            return;
        }

        sendJson(ex, 404, gson.toJson(new ErrorResponse("Не найдено", List.of("Путь не поддерживается"))));
    }

    private void handleGetMovieById(HttpExchange ex, String rawId) throws IOException {
        int id;
        try {
            id = Integer.parseInt(rawId);
        } catch (NumberFormatException e) {
            sendJson(ex, 400, gson.toJson(new ErrorResponse("Некорректный ID", List.of("ID должен быть целым числом"))));
            return;
        }

        Movie movie = store.findById(id);
        if (movie == null) {
            sendJson(ex, 404, gson.toJson(new ErrorResponse("Фильм не найден", List.of("id=" + id))));
            return;
        }

        sendJson(ex, 200, gson.toJson(movie));
    }

    private void handleDeleteMovie(HttpExchange ex, String rawId) throws IOException {
        int id;
        try {
            id = Integer.parseInt(rawId);
        } catch (NumberFormatException e) {
            sendJson(ex, 400, gson.toJson(new ErrorResponse("Некорректный ID", List.of("ID должен быть целым числом"))));
            return;
        }

        boolean removed = store.deleteById(id);
        if (!removed) {
            sendJson(ex, 404, gson.toJson(new ErrorResponse("Фильм не найден", List.of("id=" + id))));
            return;
        }

        sendNoContent(ex);
    }

    private void handleGetMovies(HttpExchange ex) throws IOException {
        String query = ex.getRequestURI().getQuery();

        if (query == null) {
            sendJson(ex, 200, gson.toJson(store.findAll()));
            return;
        }

        if (!query.startsWith("year=")) {
            sendJson(ex, 400, gson.toJson(new ErrorResponse("Некорректный параметр запроса - 'year'", List.of())));
            return;
        }

        String rawYear = query.substring("year=".length());
        int year;
        try {
            year = Integer.parseInt(rawYear);
        } catch (NumberFormatException e) {
            sendJson(ex, 400, gson.toJson(new ErrorResponse("Некорректный параметр запроса - 'year'", List.of())));
            return;
        }

        List<Movie> result = new ArrayList<>();
        for (Movie movie : store.findAll()) {
            if (movie.getYear() == year) {
                result.add(movie);
            }
        }

        sendJson(ex, 200, gson.toJson(result));
    }

    private void handleCreateMovie(HttpExchange ex) throws IOException {
        String contentType = ex.getRequestHeaders().getFirst("Content-Type");
        if (contentType == null || !contentType.toLowerCase().startsWith("application/json")) {
            sendJson(ex, 415, gson.toJson(new ErrorResponse(
                    "Неподдерживаемый тип контента",
                    List.of("Ожидается application/json")
            )));
            return;
        }

        String rawBody = new String(ex.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
        if (rawBody.isBlank()) {
            sendJson(ex, 422, gson.toJson(new ErrorResponse(
                    "Ошибка валидации",
                    List.of("тело запроса не должно быть пустым")
            )));
            return;
        }

        MovieCreateRequest request;
        try {
            request = gson.fromJson(rawBody, MovieCreateRequest.class);
        } catch (JsonSyntaxException e) {
            sendJson(ex, 400, gson.toJson(new ErrorResponse(
                    "Некорректный JSON",
                    List.of("Не удалось прочитать тело запроса")
            )));
            return;
        }

        List<String> details = validateCreateRequest(request);
        if (!details.isEmpty()) {
            sendJson(ex, 422, gson.toJson(new ErrorResponse("Ошибка валидации", details)));
            return;
        }

        Movie created = store.add(request.getTitle().trim(), request.getYear());
        sendJson(ex, 201, gson.toJson(created));
    }

    private List<String> validateCreateRequest(MovieCreateRequest request) {
        List<String> details = new ArrayList<>();
        int maxYear = LocalDate.now().getYear() + 1;

        if (request == null) {
            details.add("тело запроса не должно быть пустым");
            return details;
        }

        String title = request.getTitle();
        if (title == null || title.isBlank()) {
            details.add("название не должно быть пустым");
        } else if (title.trim().length() > 100) {
            details.add("название должно быть не длиннее 100 символов");
        }

        Integer year = request.getYear();
        if (year == null || year < 1888 || year > maxYear) {
            details.add("год должен быть между 1888 и " + maxYear);
        }

        return details;
    }
}