package com.example.sudoku;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import org.json.JSONObject;
import java.text.DateFormat;
import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class MainActivity extends Activity {
    private static final int BG = NeriTheme.BACKGROUND, WHITE = Color.WHITE, INK = NeriTheme.INK,
            MUTED = NeriTheme.MUTED, BLUE = NeriTheme.DEEP_BLUE, ACCENT = NeriTheme.LINK,
            LINE = NeriTheme.BORDER, PALE = NeriTheme.PALE;
    private final Locale locale = new Locale("es", "CO");
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private InformationRepository repo;
    private LinearLayout root, content, nav;
    private ScrollView scroll;
    private ProgressBar progress;
    private TextView updateLabel;
    private String page = "home";
    private boolean loading, destroyed, failed;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        NeriTheme.init(this);
        repo = new InformationRepository(this);
        if (state != null) page = state.getString("page", "home");
        DailyUpdateService.schedule(this);
        buildShell();
        render(false);
    }
    private int dp(float n) { return Math.round(n * getResources().getDisplayMetrics().density); }
    private GradientDrawable shape(int color, int radius, int stroke) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color); d.setCornerRadius(dp(radius));
        if (stroke != 0) d.setStroke(dp(1), stroke);
        return d;
    }
    private LinearLayout column() {
        LinearLayout l = new LinearLayout(this); l.setOrientation(LinearLayout.VERTICAL); return l;
    }
    private LinearLayout row() {
        LinearLayout l = new LinearLayout(this); l.setGravity(Gravity.CENTER_VERTICAL); return l;
    }
    private TextView label(String text, int size, int color, boolean bold) {
        TextView v = new TextView(this); v.setText(text); v.setTextSize(size); v.setTextColor(color);
        v.setTypeface(NeriTheme.font(size >= 20, bold));
        return v;
    }
    private void gap(LinearLayout l, int n) {
        l.addView(new View(this), new LinearLayout.LayoutParams(1, dp(n)));
    }
    private void pad(View v, int n) { v.setPadding(dp(n), dp(n), dp(n), dp(n)); }
    private Button button(String title, boolean primary, Runnable action) {
        Button b = new Button(this); b.setText(title); b.setAllCaps(false); b.setTextSize(13);
        b.setTextColor(primary ? WHITE : ACCENT); b.setStateListAnimator(null);
        b.setTypeface(NeriTheme.font(false, true));
        b.setBackground(primary ? NeriTheme.gradient(dp(12)) : shape(PALE, 12, 0));
        b.setPadding(dp(10), 0, dp(10), 0);
        b.setOnClickListener(v -> action.run()); return b;
    }
    private void buildShell() {
        root = column(); root.setBackgroundColor(BG);
        if (android.os.Build.VERSION.SDK_INT >= 35) {
            root.setOnApplyWindowInsetsListener((v, insets) -> {
                android.graphics.Insets bars = insets.getInsets(android.view.WindowInsets.Type.systemBars()
                        | android.view.WindowInsets.Type.displayCutout());
                v.setPadding(bars.left, bars.top, bars.right, bars.bottom); return insets;
            });
        }
        LinearLayout header = row();
        header.setPadding(dp(16), dp(10), dp(12), dp(10)); header.setBackgroundColor(NeriTheme.SIDEBAR);
        ImageView logo = new ImageView(this); logo.setImageResource(R.drawable.neri_icon);
        logo.setContentDescription("Logo N");
        header.addView(logo, new LinearLayout.LayoutParams(dp(42), dp(42)));
        header.addView(new View(this), new LinearLayout.LayoutParams(dp(10), 1));
        LinearLayout brand = column();
        brand.addView(label("Neri Information", 20, INK, true));
        brand.addView(label("Tu espacio de aprendizaje", 12, MUTED, false));
        header.addView(brand, new LinearLayout.LayoutParams(0, -2, 1));
        header.addView(button("Guardados", false, () -> navigate("saved")), new LinearLayout.LayoutParams(-2, dp(40)));
        root.addView(header);
        progress = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        progress.setIndeterminate(true);
        root.addView(progress, new LinearLayout.LayoutParams(-1, dp(3)));
        scroll = new ScrollView(this); scroll.setFillViewport(true);
        LinearLayout outer = column(); outer.setGravity(Gravity.CENTER_HORIZONTAL);
        outer.setPadding(dp(16), dp(18), dp(16), dp(22));
        content = column();
        int width = Math.min(getResources().getDisplayMetrics().widthPixels - dp(32), dp(620));
        outer.addView(content, new LinearLayout.LayoutParams(width, -2));
        scroll.addView(outer);
        root.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));
        View divider = new View(this); divider.setBackgroundColor(NeriTheme.BORDER);
        root.addView(divider, new LinearLayout.LayoutParams(-1, dp(1)));
        nav = row(); nav.setBackgroundColor(NeriTheme.SIDEBAR);
        nav.setPadding(dp(6), dp(4), dp(6), dp(4));
        root.addView(nav, new LinearLayout.LayoutParams(-1, dp(68)));
        setContentView(root);
    }
    private void navigate(String destination) {
        if (destination.equals("game")) {
            startActivity(new Intent(this, GameActivity.class)); return;
        }
        page = destination; render(false);
    }
    private void render(boolean keepScroll) {
        int y = keepScroll ? scroll.getScrollY() : 0;
        content.removeAllViews();
        progress.setVisibility(loading ? View.VISIBLE : View.GONE);
        if (page.equals("home")) {
            LinearLayout top = row();
            LinearLayout title = column();
            title.addView(label("Tu resumen", 28, INK, true));
            title.addView(label(date(System.currentTimeMillis(), true), 14, MUTED, false));
            top.addView(title, new LinearLayout.LayoutParams(0, -2, 1));
            top.addView(button(loading ? "Actualizando" : "Actualizar", false, () -> refresh(true)),
                    new LinearLayout.LayoutParams(-2, dp(40)));
            content.addView(top);
            gap(content, 8);
            updateLabel = label(updateText(), 12, MUTED, false); content.addView(updateLabel);
            gap(content, 16); heroCard();
            gap(content, 14); rateCard();
            gap(content, 14); gameCard();
            gap(content, 24); section("Noticias de IA", "news"); cards("ai", 3);
            gap(content, 22); section("Ciberseguridad", "news"); cards("cyber", 3);
            gap(content, 22); section("Videos para aprender", "videos"); cards("video", 3);
            gap(content, 10); videoSearch();
        } else if (page.equals("news")) {
            content.addView(label("Noticias", 28, INK, true));
            content.addView(label("Actualidad de inteligencia artificial y ciberseguridad", 14, MUTED, false));
            refreshControl();
            gap(content, 20); section("Inteligencia artificial", null); cards("ai", 15);
            gap(content, 20); section("Ciberseguridad", null); cards("cyber", 15);
        } else if (page.equals("videos")) {
            content.addView(label("Aprender con videos", 28, INK, true));
            content.addView(label("Publicaciones recientes de canales en español", 14, MUTED, false));
            refreshControl();
            gap(content, 12); videoSearch(); gap(content, 16); cards("video", 30);
        } else {
            content.addView(label("Guardados", 28, INK, true));
            content.addView(label("Noticias y videos que marcaste para después", 14, MUTED, false));
            gap(content, 16); showItems(repo.saved(), 100);
        }
        buildNav();
        scroll.post(() -> scroll.scrollTo(0, y));
    }
    private String updateText() {
        long time = repo.lastUpdated();
        if (loading) return "Consultando fuentes…";
        if (failed) return "Algunas fuentes no respondieron. Se muestran los datos guardados.";
        if (time == 0 && repo.bootstrapDate() > 0) return "Contenido inicial del " + date(repo.bootstrapDate(), false);
        return time == 0 ? "Aún no hay datos guardados" : "Datos consultados desde " + date(time, false);
    }
    private void refreshControl() {
        gap(content, 8);
        content.addView(label(updateText(), 12, MUTED, false));
        Button refresh = button(loading ? "Actualizando…" : "Actualizar contenido", false, () -> refresh(true));
        refresh.setEnabled(!loading);
        content.addView(refresh, new LinearLayout.LayoutParams(-2, dp(40)));
    }
    private String date(long time, boolean full) {
        if (time <= 0) return "";
        return full ? DateFormat.getDateInstance(DateFormat.FULL, locale).format(new Date(time))
                : DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT, locale).format(new Date(time));
    }
    private void heroCard() {
        LinearLayout card = row();
        card.setPadding(dp(16), dp(12), dp(8), dp(12));
        card.setBackground(NeriTheme.gradient(dp(20)));
        LinearLayout text = column();
        TextView badge = label("NERI HQ  ·  PERSONAL", 11, WHITE, true);
        text.addView(badge); gap(text, 6);
        text.addView(label("Tu espacio Neri", 25, WHITE, true)); gap(text, 4);
        text.addView(label("Aprende y mantente al día con la IA.", 14, 0xffeef2ff, false));
        card.addView(text, new LinearLayout.LayoutParams(0, -2, 1));
        ImageView mascot = new ImageView(this);
        mascot.setImageResource(R.drawable.neri_mascot);
        mascot.setScaleType(ImageView.ScaleType.FIT_CENTER);
        mascot.setContentDescription("Mascota Neri con portátil");
        card.addView(mascot, new LinearLayout.LayoutParams(dp(126), dp(126)));
        content.addView(card);
    }
    private void rateCard() {
        LinearLayout card = column(); pad(card, 18); card.setBackground(shape(NeriTheme.SURFACE, 20, LINE));
        String code = repo.currency();
        LinearLayout top = row();
        top.addView(label("DÓLAR ESTADOUNIDENSE", 12, ACCENT, true),
                new LinearLayout.LayoutParams(0, -2, 1));
        TextView change = label("Cambiar moneda", 12, ACCENT, true);
        change.setPadding(dp(8), dp(6), dp(8), dp(6));
        change.setBackground(shape(PALE, 10, 0));
        change.setOnClickListener(v -> chooseCurrency()); change.setFocusable(true);
        top.addView(change); card.addView(top);
        gap(card, 10);
        double rate = repo.rate(code);
        NumberFormat nf = NumberFormat.getNumberInstance(locale); nf.setMaximumFractionDigits(2);
        card.addView(label(rate > 0 ? nf.format(rate) + " " + code : "Sin cotización", 30, INK, true));
        card.addView(label("1 USD · Tipo de cambio de referencia", 14, MUTED, false));
        if (repo.rateDate() > 0) card.addView(label("Fuente actualizada  " + date(repo.rateDate(), false),
                12, MUTED, false));
        TextView source = label("ExchangeRate-API", 12, ACCENT, false);
        source.setOnClickListener(v -> open("https://www.exchangerate-api.com")); card.addView(source);
        content.addView(card);
    }
    private void chooseCurrency() {
        String[] codes = {"COP", "MXN", "EUR", "PEN", "CLP", "ARS", "BRL", "DOP", "CRC", "VES", "USD"};
        String[] names = {"Peso colombiano (COP)", "Peso mexicano (MXN)", "Euro (EUR)", "Sol peruano (PEN)",
                "Peso chileno (CLP)", "Peso argentino (ARS)", "Real brasileño (BRL)", "Peso dominicano (DOP)",
                "Colón costarricense (CRC)", "Bolívar venezolano (VES)", "Dólar (USD)"};
        new AlertDialog.Builder(this).setTitle("Moneda de referencia")
                .setItems(names, (d, i) -> { repo.currency(codes[i]); render(true); }).show();
    }
    private void gameCard() {
        LinearLayout card = row(); pad(card, 16); card.setBackground(shape(NeriTheme.SURFACE, 18, LINE));
        LinearLayout text = column();
        text.addView(label("Sudoku", 21, INK, true));
        text.addView(label("Juega y entrena tu lógica", 14, MUTED, false));
        card.addView(text, new LinearLayout.LayoutParams(0, -2, 1));
        card.addView(button("Jugar", true, () -> navigate("game")), new LinearLayout.LayoutParams(-2, dp(44)));
        content.addView(card);
    }
    private void section(String title, String destination) {
        LinearLayout r = row();
        r.addView(label(title, 21, INK, true), new LinearLayout.LayoutParams(0, -2, 1));
        if (destination != null) {
            TextView more = label("Ver más", 14, ACCENT, true);
            more.setPadding(dp(8), dp(8), 0, dp(8));
            more.setOnClickListener(v -> navigate(destination)); more.setFocusable(true); r.addView(more);
        }
        content.addView(r); gap(content, 8);
    }
    private void cards(String kind, int limit) { showItems(repo.items(kind), limit); }
    private void showItems(ArrayList<JSONObject> items, int limit) {
        if (items.isEmpty()) {
            TextView empty = label(page.equals("saved") ? "Todavía no tienes elementos guardados."
                    : "Sin publicaciones disponibles. Pulsa Actualizar en Inicio para volver a consultar.", 14, MUTED, false);
            pad(empty, 14); empty.setBackground(shape(NeriTheme.SURFACE, 14, LINE)); content.addView(empty); return;
        }
        for (int i = 0; i < Math.min(limit, items.size()); i++) {
            JSONObject item = items.get(i);
            LinearLayout card = column(); pad(card, 14); card.setBackground(shape(NeriTheme.SURFACE, 16, LINE));
            boolean video = item.optString("kind").equals("video");
            String source = item.optString("source", "");
            if (source.isEmpty()) source = video ? "YouTube" : "Noticias";
            String when = date(item.optLong("date"), false);
            card.addView(label((video ? "VIDEO  ·  " : "") + source + (when.isEmpty() ? "" : "  ·  " + when),
                    12, ACCENT, true));
            gap(card, 6);
            card.addView(label(item.optString("title"), 17, INK, true));
            gap(card, 8);
            LinearLayout actions = row();
            TextView open = label(video ? "Ver video  ›" : "Leer noticia  ›", 14, ACCENT, true);
            open.setOnClickListener(v -> open(item.optString("url"))); open.setFocusable(true);
            actions.addView(open, new LinearLayout.LayoutParams(0, dp(34), 1));
            boolean savedPage = page.equals("saved");
            TextView save = label(savedPage ? "Eliminar de guardados" :
                    repo.isSaved(item.optString("url")) ? "Guardado ✓" : "Guardar",
                    13, savedPage ? 0xffff9188 : MUTED, true);
            save.setPadding(dp(8), 0, dp(4), 0); save.setGravity(Gravity.CENTER);
            if (savedPage) {
                save.setBackground(shape(0xff392424, 9, 0));
                save.setPadding(dp(8), 0, dp(8), 0);
            }
            save.setOnClickListener(v -> {
                repo.toggleSaved(item); render(true);
                if (savedPage) Toast.makeText(this, "Eliminado de guardados", Toast.LENGTH_SHORT).show();
            });
            save.setFocusable(true);
            actions.addView(save, new LinearLayout.LayoutParams(-2, dp(34)));
            card.addView(actions);
            card.setOnClickListener(v -> open(item.optString("url")));
            content.addView(card); gap(content, 8);
        }
    }
    private void videoSearch() {
        Button search = button("Buscar más videos de IA en español", false,
                () -> open("https://www.youtube.com/results?search_query=inteligencia+artificial+espa%C3%B1ol+reciente"));
        content.addView(search, new LinearLayout.LayoutParams(-1, dp(44)));
    }
    private void open(String url) {
        try {
            Uri uri = Uri.parse(url);
            if (!"https".equals(uri.getScheme())) return;
            startActivity(new Intent(Intent.ACTION_VIEW, uri));
        } catch (Exception e) { Toast.makeText(this, "No se pudo abrir el enlace", Toast.LENGTH_SHORT).show(); }
    }
    private void buildNav() {
        nav.removeAllViews();
        String[] ids = {"home", "news", "videos", "game"};
        String[] names = {"Inicio", "Noticias", "Videos", "Sudoku"};
        for (int i = 0; i < ids.length; i++) {
            final String id = ids[i];
            boolean active = page.equals(id) || (page.equals("saved") && id.equals("home"));
            LinearLayout tab = column(); tab.setGravity(Gravity.CENTER);
            int color = active ? ACCENT : MUTED;
            tab.addView(new NavIcon(i, color), new LinearLayout.LayoutParams(dp(24), dp(24)));
            gap(tab, 3);
            TextView caption = label(names[i], 12, color, active);
            caption.setGravity(Gravity.CENTER);
            caption.setIncludeFontPadding(false);
            tab.addView(caption, new LinearLayout.LayoutParams(-1, -2));
            if (active) tab.setBackground(shape(PALE, 12, 0));
            tab.setSelected(active);
            tab.setOnClickListener(v -> navigate(id)); tab.setFocusable(true);
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, -1, 1);
            p.setMargins(dp(2), 0, dp(2), 0); nav.addView(tab, p);
        }
    }
    private final class NavIcon extends View {
        final int type, color;
        final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        NavIcon(int type, int color) { super(MainActivity.this); this.type = type; this.color = color; }
        @Override protected void onDraw(Canvas c) {
            c.save(); c.scale(getWidth() / 24f, getHeight() / 24f);
            p.setColor(color); p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(1.8f);
            p.setStrokeJoin(Paint.Join.ROUND); p.setStrokeCap(Paint.Cap.ROUND);
            Path path = new Path();
            if (type == 0) {
                path.moveTo(3, 11); path.lineTo(12, 3); path.lineTo(21, 11);
                path.lineTo(19, 11); path.lineTo(19, 21); path.lineTo(14, 21);
                path.lineTo(14, 15); path.lineTo(10, 15); path.lineTo(10, 21);
                path.lineTo(5, 21); path.lineTo(5, 11); path.close(); c.drawPath(path, p);
            } else if (type == 1) {
                c.drawRoundRect(3, 4, 21, 20, 2, 2, p);
                c.drawRect(6, 7, 11, 12, p); c.drawLine(14, 8, 18, 8, p);
                c.drawLine(14, 12, 18, 12, p); c.drawLine(6, 16, 18, 16, p);
            } else if (type == 2) {
                c.drawRoundRect(3, 5, 21, 19, 3, 3, p);
                path.moveTo(10, 8); path.lineTo(16, 12); path.lineTo(10, 16); path.close();
                p.setStyle(Paint.Style.FILL); c.drawPath(path, p);
            } else {
                c.drawRoundRect(3, 3, 21, 21, 2, 2, p);
                c.drawLine(9, 3, 9, 21, p); c.drawLine(15, 3, 15, 21, p);
                c.drawLine(3, 9, 21, 9, p); c.drawLine(3, 15, 21, 15, p);
            }
            c.restore();
        }
    }
    private void refresh(boolean force) {
        if (loading || destroyed) return;
        loading = true; render(true);
        worker.execute(() -> {
            int errors = repo.refresh(force);
            runOnUiThread(() -> {
                if (destroyed) return;
                loading = false; failed = errors > 0; render(true);
            });
        });
    }
    @Override protected void onResume() { super.onResume(); refresh(false); }
    @Override protected void onSaveInstanceState(Bundle out) { super.onSaveInstanceState(out); out.putString("page", page); }
    @Override public void onBackPressed() {
        if (!page.equals("home")) navigate("home"); else super.onBackPressed();
    }
    @Override protected void onDestroy() { destroyed = true; worker.shutdownNow(); super.onDestroy(); }
}
