package com.example.sudoku;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.SystemClock;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.widget.*;
import org.json.JSONObject;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class GameActivity extends Activity {
    private static final int BG = NeriTheme.BACKGROUND, INK = NeriTheme.INK, ACCENT = NeriTheme.LINK,
            MUTED = NeriTheme.MUTED, WHITE = Color.WHITE;
    private final Handler handler = new Handler();
    private final ExecutorService network = Executors.newSingleThreadExecutor();
    private SharedPreferences prefs;
    private SudokuGame game;
    private SudokuBoard board;
    private TextView stats, status;
    private Button notesButton, undoButton, hintButton, eraseButton, newButton;
    private final Button[] digits = new Button[9];
    private int selected = -1;
    private boolean notesMode, loading, active, destroyed;
    private long lastTick;
    private final Runnable tick = new Runnable() {
        public void run() {
            updateClock();
            if (active) handler.postDelayed(this, 1000);
        }
    };

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        NeriTheme.init(this);
        prefs = getSharedPreferences("sudoku", MODE_PRIVATE);
        try {
            String saved = prefs.getString("game", "");
            if (!saved.isEmpty()) game = SudokuGame.restore(new JSONObject(saved));
        } catch (Exception ignored) { game = null; }
        if (state != null) {
            selected = state.getInt("selected", -1);
            notesMode = state.getBoolean("notes");
        }
        buildUi();
        refresh();
        if (game == null) {
            if (key().isEmpty()) handler.post(this::settings);
            else handler.post(() -> load("easy"));
        }
    }
    private int dp(float n) { return Math.round(n * getResources().getDisplayMetrics().density); }
    private GradientDrawable shape(int color, int radius, int stroke) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color); d.setCornerRadius(dp(radius));
        if (stroke != 0) d.setStroke(dp(1), stroke);
        return d;
    }
    private TextView label(String s, int size, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(s); t.setTextSize(size); t.setTextColor(color);
        t.setTypeface(NeriTheme.font(size >= 20, bold));
        return t;
    }
    private Button button(String text, boolean primary, Runnable action) {
        Button b = new Button(this);
        b.setText(text); b.setTextSize(13); b.setAllCaps(false);
        b.setTextColor(primary ? WHITE : INK);
        b.setTypeface(NeriTheme.font(false, true));
        b.setBackground(primary ? NeriTheme.gradient(dp(12)) : shape(NeriTheme.SURFACE, 12, NeriTheme.BORDER));
        b.setStateListAnimator(null);
        b.setPadding(dp(4), 0, dp(4), 0);
        b.setOnClickListener(v -> action.run());
        return b;
    }
    private void addButton(LinearLayout row, Button b) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, dp(46), 1);
        p.setMargins(dp(3), 0, dp(3), 0); row.addView(b, p);
    }
    private LinearLayout column() {
        LinearLayout l = new LinearLayout(this); l.setOrientation(LinearLayout.VERTICAL); return l;
    }
    private LinearLayout row() {
        LinearLayout l = new LinearLayout(this); l.setGravity(Gravity.CENTER_VERTICAL); return l;
    }
    private void gap(LinearLayout l, int height) {
        l.addView(new View(this), new LinearLayout.LayoutParams(1, dp(height)));
    }
    private void buildUi() {
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true); scroll.setBackgroundColor(BG);
        if (android.os.Build.VERSION.SDK_INT >= 35) {
            scroll.setOnApplyWindowInsetsListener((v, insets) -> {
                android.graphics.Insets bars = insets.getInsets(android.view.WindowInsets.Type.systemBars()
                        | android.view.WindowInsets.Type.displayCutout());
                v.setPadding(bars.left, bars.top, bars.right, bars.bottom);
                return insets;
            });
        }
        LinearLayout root = column();
        root.setPadding(dp(16), dp(16), dp(16), dp(20));
        root.setGravity(Gravity.TOP | Gravity.CENTER_HORIZONTAL);
        scroll.addView(root);
        LinearLayout content = column();
        int width = Math.min(getResources().getDisplayMetrics().widthPixels - dp(32), dp(520));
        root.addView(content, new LinearLayout.LayoutParams(width, -2));
        LinearLayout header = row();
        LinearLayout titles = column();
        titles.addView(label("NERI  /  SUDOKU", 11, ACCENT, true));
        titles.addView(label("Sudoku", 34, INK, true));
        header.addView(titles, new LinearLayout.LayoutParams(0, -2, 1));
        Button home = button("Inicio", false, this::finish);
        header.addView(home, new LinearLayout.LayoutParams(dp(68), dp(42)));
        header.addView(new View(this), new LinearLayout.LayoutParams(dp(6), 1));
        Button settings = button("Ajustes", false, this::settings);
        header.addView(settings, new LinearLayout.LayoutParams(dp(78), dp(42)));
        content.addView(header);
        gap(content, 12);
        stats = label("", 15, INK, true);
        stats.setPadding(dp(12), dp(10), dp(12), dp(10));
        stats.setBackground(shape(NeriTheme.PALE, 12, 0));
        content.addView(stats);
        gap(content, 14);
        board = new SudokuBoard(this, i -> {
            if (!loading && game != null) { selected = i; refresh(); }
        });
        content.addView(board, new LinearLayout.LayoutParams(-1, -2));
        gap(content, 10);
        status = label("", 13, MUTED, false);
        status.setGravity(Gravity.CENTER);
        content.addView(status);
        gap(content, 10);
        LinearLayout actions = row();
        notesButton = button("Notas", false, () -> { notesMode = !notesMode; refresh(); });
        undoButton = button("Deshacer", false, () -> { game.undo(); changed(); });
        hintButton = button("Pista", false, this::hint);
        eraseButton = button("Borrar", false, () -> { game.enter(selected, 0, false); changed(); });
        addButton(actions, notesButton); addButton(actions, undoButton);
        addButton(actions, hintButton); addButton(actions, eraseButton);
        content.addView(actions);
        gap(content, 10);
        LinearLayout keypad = row();
        for (int i = 0; i < 9; i++) {
            final int n = i + 1;
            digits[i] = button(String.valueOf(n), false, () -> {
                game.enter(selected, n, notesMode); changed();
            });
            digits[i].setTextSize(19);
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, dp(44), 1);
            p.setMargins(dp(2), 0, dp(2), 0); keypad.addView(digits[i], p);
        }
        content.addView(keypad);
        gap(content, 16);
        newButton = button("Nueva partida", true, this::chooseDifficulty);
        content.addView(newButton, new LinearLayout.LayoutParams(-1, dp(50)));
        setContentView(scroll);
    }
    private String key() { return prefs.getString("key", BuildConfig.YDS_API_KEY).trim(); }
    private void settings() {
        if (destroyed) return;
        EditText field = new EditText(this);
        field.setSingleLine(true);
        field.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        field.setHint("Clave API de YouDoSudoku");
        field.setText(key());
        new AlertDialog.Builder(this).setTitle("Configuración de API")
                .setMessage("Introduce tu clave de YouDoSudoku para generar partidas.")
                .setView(field).setNegativeButton("Cancelar", null)
                .setPositiveButton("Guardar", (d, w) -> {
                    prefs.edit().putString("key", field.getText().toString().trim()).apply();
                    if (game == null && !key().isEmpty()) load("easy");
                }).show();
    }
    private void chooseDifficulty() {
        String[] labels = {"Fácil", "Medio", "Difícil"};
        String[] ids = {"easy", "medium", "hard"};
        new AlertDialog.Builder(this).setTitle("Dificultad")
                .setItems(labels, (d, which) -> load(ids[which]))
                .setNegativeButton("Cancelar", null).show();
    }
    private void load(String difficulty) {
        if (loading || destroyed) return;
        String apiKey = key();
        if (apiKey.isEmpty()) { settings(); return; }
        loading = true; refresh();
        network.execute(() -> {
            try {
                SudokuGame next = SudokuApi.generate(apiKey, difficulty);
                runOnUiThread(() -> {
                    if (destroyed) return;
                    game = next; selected = -1; notesMode = false; loading = false;
                    lastTick = SystemClock.elapsedRealtime(); save(); refresh();
                });
            } catch (Exception e) {
                runOnUiThread(() -> {
                    if (destroyed) return;
                    loading = false; refresh();
                    if (active) new AlertDialog.Builder(this).setTitle("No se pudo cargar")
                            .setMessage(e.getMessage() == null ? "Revisa la conexión y la clave API." : e.getMessage())
                            .setPositiveButton("Reintentar", (d, w) -> load(difficulty))
                            .setNegativeButton("Cerrar", null).show();
                });
            }
        });
    }
    private void hint() {
        if (game == null || game.completed) return;
        int i = selected;
        if (i < 0 || game.values[i] == game.solution[i]) {
            i = 0;
            while (i < 81 && game.values[i] == game.solution[i]) i++;
        }
        if (i < 81) { selected = i; game.hint(i); changed(); }
    }
    private void changed() {
        save(); refresh();
        if (game.completed) new AlertDialog.Builder(this).setTitle("¡Sudoku completado!")
                .setMessage("Tiempo: " + formatTime(game.elapsed))
                .setPositiveButton("Nueva partida", (d, w) -> chooseDifficulty())
                .setNegativeButton("Cerrar", null).show();
    }
    private String formatTime(long ms) {
        long s = ms / 1000;
        return String.format(Locale.US, "%02d:%02d", s / 60, s % 60);
    }
    private String difficultyLabel() {
        if (game == null) return "";
        switch (game.difficulty) {
            case "medium": return "Medio";
            case "hard": return "Difícil";
            default: return "Fácil";
        }
    }
    private void refresh() {
        board.update(game, selected);
        boolean play = game != null && !game.completed && !loading;
        boolean editable = play && selected >= 0 && game.givens[selected] == 0;
        notesButton.setEnabled(play);
        notesButton.setText(notesMode ? "Notas ✓" : "Notas");
        notesButton.setBackground(notesMode ? NeriTheme.gradient(dp(12)) : shape(NeriTheme.SURFACE, 12, NeriTheme.BORDER));
        notesButton.setTextColor(notesMode ? WHITE : INK);
        undoButton.setEnabled(game != null && game.canUndo() && !loading);
        hintButton.setEnabled(play); eraseButton.setEnabled(editable);
        newButton.setEnabled(!loading);
        for (Button b : digits) b.setEnabled(editable);
        status.setText(loading ? "Generando tablero…" : game == null ? "Crea una partida para comenzar" :
                game.completed ? "Partida completada" : notesMode ? "Modo notas activo" : "Selecciona una celda y un número");
        updateStats();
    }
    private void updateStats() {
        stats.setText(game == null ? "Sin partida" :
                difficultyLabel() + "     ·     " + formatTime(game.elapsed) + "     ·     Errores: " + game.mistakes);
    }
    private void updateClock() {
        long now = SystemClock.elapsedRealtime();
        if (active && game != null && !game.completed && lastTick > 0) game.elapsed += now - lastTick;
        lastTick = now;
        updateStats();
    }
    private void save() {
        if (game == null) return;
        try { prefs.edit().putString("game", game.save().toString()).apply(); }
        catch (Exception ignored) { }
    }
    @Override protected void onResume() {
        super.onResume(); active = true; lastTick = SystemClock.elapsedRealtime(); handler.post(tick);
    }
    @Override protected void onPause() {
        updateClock(); active = false; handler.removeCallbacks(tick); save(); super.onPause();
    }
    @Override protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out); out.putInt("selected", selected); out.putBoolean("notes", notesMode);
    }
    @Override protected void onDestroy() {
        destroyed = true; handler.removeCallbacksAndMessages(null); network.shutdownNow(); super.onDestroy();
    }
}
