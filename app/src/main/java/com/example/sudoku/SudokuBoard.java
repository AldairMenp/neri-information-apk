package com.example.sudoku;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.view.View;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.LinearLayout;

final class SudokuBoard extends LinearLayout {
    interface Listener { void select(int index); }
    private final Cell[] cells = new Cell[81];
    private final Listener listener;
    private SudokuGame game;
    private int selected = -1;
    static final int INK = NeriTheme.INK, ACCENT = NeriTheme.LINK;
    SudokuBoard(Context context, Listener listener) {
        super(context);
        this.listener = listener;
        setOrientation(VERTICAL);
        for (int r = 0; r < 9; r++) {
            LinearLayout row = new LinearLayout(context);
            addView(row, new LayoutParams(LayoutParams.MATCH_PARENT, 0, 1));
            for (int c = 0; c < 9; c++) {
                Cell cell = new Cell(context, r * 9 + c);
                cells[r * 9 + c] = cell;
                row.addView(cell, new LayoutParams(0, LayoutParams.MATCH_PARENT, 1));
            }
        }
    }
    @Override protected void onMeasure(int widthSpec, int heightSpec) {
        int width = MeasureSpec.getSize(widthSpec);
        super.onMeasure(MeasureSpec.makeMeasureSpec(width, MeasureSpec.EXACTLY),
                MeasureSpec.makeMeasureSpec(width, MeasureSpec.EXACTLY));
    }
    void update(SudokuGame game, int selected) {
        this.game = game; this.selected = selected;
        for (Cell cell : cells) {
            int i = cell.index;
            String value = game == null || game.values[i] == 0 ? "vacía" : String.valueOf(game.values[i]);
            cell.setContentDescription("Fila " + (i / 9 + 1) + ", columna " + (i % 9 + 1)
                    + ", " + value + (game != null && game.givens[i] != 0 ? ", fija" : ""));
            cell.setSelected(i == selected);
            cell.invalidate();
        }
    }
    private final class Cell extends View {
        final int index;
        final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        Cell(Context context, int index) {
            super(context); this.index = index;
            setFocusable(true);
            setOnClickListener(v -> listener.select(index));
        }
        @Override public void onInitializeAccessibilityNodeInfo(AccessibilityNodeInfo info) {
            super.onInitializeAccessibilityNodeInfo(info);
            info.setClassName("android.widget.Button");
        }
        @Override protected void onDraw(Canvas c) {
            int w = getWidth(), h = getHeight(), r = index / 9, col = index % 9;
            int value = game == null ? 0 : game.values[index];
            int bg = NeriTheme.SURFACE;
            if (selected >= 0 && SudokuGame.peer(index, selected)) bg = NeriTheme.PALE;
            if (game != null && selected >= 0 && game.values[selected] != 0 && value == game.values[selected])
                bg = 0xff40325e;
            if (index == selected) bg = 0xff294a79;
            boolean wrong = game != null && value != 0 && value != game.solution[index];
            if (wrong) bg = 0xff492625;
            c.drawColor(bg);
            p.setColor(INK);
            p.setStrokeWidth(0);
            float top = r % 3 == 0 ? 2 : 0.7f, left = col % 3 == 0 ? 2 : 0.7f;
            p.setColor(0xff555968);
            c.drawRect(0, 0, w, top, p); c.drawRect(0, 0, left, h, p);
            if (r == 8) c.drawRect(0, h - 2, w, h, p);
            if (col == 8) c.drawRect(w - 2, 0, w, h, p);
            if (game == null) return;
            p.setTextAlign(Paint.Align.CENTER);
            if (value != 0) {
                p.setColor(wrong ? 0xffff9188 : game.givens[index] != 0 ? INK : ACCENT);
                p.setTypeface(NeriTheme.font(false, game.givens[index] != 0));
                p.setTextSize(Math.min(w, h) * .56f);
                c.drawText(String.valueOf(value), w / 2f, h / 2f - (p.ascent() + p.descent()) / 2, p);
            } else if (game.notes[index] != 0) {
                p.setColor(ACCENT); p.setTypeface(NeriTheme.font(false, false));
                p.setTextSize(Math.min(w, h) * .23f);
                for (int n = 1; n <= 9; n++) if ((game.notes[index] & (1 << n)) != 0) {
                    float x = ( (n - 1) % 3 + .5f) * w / 3;
                    float y = ( (n - 1) / 3 + .5f) * h / 3 - (p.ascent() + p.descent()) / 2;
                    c.drawText(String.valueOf(n), x, y, p);
                }
            }
        }
    }
}
