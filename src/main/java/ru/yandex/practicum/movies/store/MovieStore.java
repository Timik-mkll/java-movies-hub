package ru.yandex.practicum.movies.store;

import ru.yandex.practicum.movies.model.Movie;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class MovieStore {
    private final Map<Integer, Movie> movies = new HashMap<>();
    private int nextId = 1;

    public Movie add(String title, int year) {
        int id = nextId++;
        Movie movie = new Movie(title, year, id);
        movies.put(id, movie);
        return movie;
    }

    public List<Movie> findAll() {
        return new ArrayList<>(movies.values());
    }

    public Movie findById(int id) {
        return movies.get(id);
    }

    public boolean deleteById(int id) {
        return movies.remove(id) != null;
    }

    public void clear() {
        movies.clear();
        nextId = 1;
    }
}
