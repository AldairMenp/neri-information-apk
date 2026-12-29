package com.example.sudoku;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import java.util.ArrayDeque;

final class SudokuGame {
    final int[] givens = new int[81], solution = new int[81], values = new int[81], notes = new int[81];
    String difficulty;
    long elapsed;
    int mistakes;
    boolean completed;
    private final ArrayDeque<String> history = new ArrayDeque<>();

    static SudokuGame fromApi(JSONObject json, String requested) throws JSONException {
        SudokuGame game = new SudokuGame();
        String puzzle = json.getString("puzzle"), answer = json.getString("solution");
        if (!puzzle.matches("[0-9]{81}") || !answer.matches("[1-9]{81}"))
            throw new JSONException("Formato de tablero inválido");
        game.difficulty = requested;
        for (int i = 0; i < 81; i++) {
            game.givens[i] = game.values[i] = puzzle.charAt(i) - '0';
            game.solution[i] = answer.charAt(i) - '0';
            if (game.givens[i] != 0 && game.givens[i] != game.solution[i])
                throw new JSONException("La solución no coincide con el tablero");
        }
        for (int i = 0; i < 81; i++) {
            for (int j = i + 1; j < 81; j++) {
                if (peer(i, j) && game.solution[i] == game.solution[j])
                    throw new JSONException("Solución inválida");
            }
        }
        return game;
    }

    static boolean peer(int a, int b) {
        return a / 9 == b / 9 || a % 9 == b % 9 ||
                (a / 27 == b / 27 && a % 9 / 3 == b % 9 / 3);
    }

    private String snapshot() { return encode(values) + ":" + encode(notes); }
    private void remember() {
        if (history.size() >= 100) history.removeFirst();
        history.addLast(snapshot());
    }
    void enter(int index, int number, boolean noteMode) {
        if (index < 0 || index >= 81 || givens[index] != 0 || completed) return;
        if (noteMode && number != 0) {
            if (values[index] != 0) return;
            remember();
            notes[index] ^= 1 << number;
            return;
        }
        if (values[index] == number && notes[index] == 0) return;
        remember();
        values[index] = number;
        notes[index] = 0;
        if (number != 0 && number != solution[index]) mistakes++;
        if (number == solution[index]) {
            for (int i = 0; i < 81; i++) if (peer(index, i)) notes[i] &= ~(1 << number);
        }
        completed = true;
        for (int i = 0; i < 81; i++) if (values[i] != solution[i]) completed = false;
    }
    void hint(int index) {
        if (index >= 0 && index < 81 && values[index] != solution[index])
            enter(index, solution[index], false);
    }
    void undo() {
        if (history.isEmpty()) return;
        String[] parts = history.removeLast().split(":");
        decode(parts[0], values); decode(parts[1], notes);
        completed = false;
    }
    boolean canUndo() { return !history.isEmpty(); }
    private static String encode(int[] data) {
        StringBuilder s = new StringBuilder();
        for (int n : data) s.append(n).append(',');
        return s.toString();
    }
    private static void decode(String s, int[] target) {
        String[] parts = s.split(",");
        if (parts.length != 81) throw new IllegalArgumentException("Datos inválidos");
        for (int i = 0; i < 81; i++) target[i] = Integer.parseInt(parts[i]);
    }
    JSONObject save() throws JSONException {
        JSONObject o = new JSONObject();
        o.put("givens", encode(givens)); o.put("solution", encode(solution));
        o.put("values", encode(values)); o.put("notes", encode(notes));
        o.put("difficulty", difficulty); o.put("elapsed", elapsed);
        o.put("mistakes", mistakes); o.put("completed", completed);
        JSONArray h = new JSONArray();
        for (String entry : history) h.put(entry);
        o.put("history", h);
        return o;
    }
    static SudokuGame restore(JSONObject o) throws JSONException {
        SudokuGame g = new SudokuGame();
        decode(o.getString("givens"), g.givens); decode(o.getString("solution"), g.solution);
        decode(o.getString("values"), g.values); decode(o.getString("notes"), g.notes);
        g.difficulty = o.getString("difficulty"); g.elapsed = o.optLong("elapsed");
        g.mistakes = o.optInt("mistakes"); g.completed = o.optBoolean("completed");
        JSONArray h = o.optJSONArray("history");
        if (h != null) for (int i = 0; i < h.length(); i++) g.history.addLast(h.getString(i));
        return g;
    }
}
