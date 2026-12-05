package app.exteraless.appearance;

import static org.telegram.messenger.AndroidUtilities.dp;

import android.app.Dialog;
import android.content.Context;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.util.DisplayMetrics;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.LaunchActivity;

import java.util.ArrayList;
import java.util.List;

/** Редактор кнопок дока (превью, плитки, порядок перетаскиванием, наборы) и галерея форм поиска. */
public final class FloatingDockEditor {

    private final Context ctx;
    private final Theme.ResourcesProvider rp;
    private final boolean ru = FloatingDockConfig.isRu();

    private Dialog dialog;
    private ScrollView scroll;
    private LinearLayout cardMain, cardOrder, cardPresets, cardLabels;
    private final ArrayList<LinearLayout> rows = new ArrayList<>();
    private ArrayList<String> sel = new ArrayList<>();
    private int rowH;
    private int dragIndex = -1, dragTarget;
    private float dragY0;

    // палитра
    private int cPage, cCard, cText, cSub, cChip, cInd, cOnInd, cBar, cUnsel;
    private boolean cDark;

    private FloatingDockEditor(Context ctx, Theme.ResourcesProvider rp) {
        this.ctx = ctx;
        this.rp = rp;
    }

    private static Context activityContext(Context fallback) {
        LaunchActivity act = LaunchActivity.instance;
        return act != null && !act.isFinishing() ? act : fallback;
    }

    public static void show(Context context, Theme.ResourcesProvider rp) {
        try {
            new FloatingDockEditor(activityContext(context), rp).showEditor();
        } catch (Throwable ignore) {
        }
    }

    public static void showShapePicker(Context context, Theme.ResourcesProvider rp, Runnable onChanged) {
        try {
            new FloatingDockEditor(activityContext(context), rp).showShapes(onChanged);
        } catch (Throwable ignore) {
        }
    }

    // ---------------------------------------------------------------- утилиты
    private String tr(String r, String e) {
        return ru ? r : e;
    }

    private GradientDrawable rr(int color, int radiusDp) {
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.RECTANGLE);
        g.setColor(FloatingDockStyle.opaque(color));
        g.setCornerRadius(dp(radiusDp));
        return g;
    }

    private TextView text(CharSequence s, float sp, int color, boolean medium) {
        TextView tv = new TextView(ctx);
        tv.setText(s);
        tv.setTextSize(sp);
        tv.setTextColor(FloatingDockStyle.opaque(color));
        if (medium) {
            tv.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        }
        return tv;
    }

    private ImageView iconView(String key, int color, boolean selected) {
        ImageView iv = new ImageView(ctx);
        iv.setImageDrawable(FloatingDockIcons.icon(ctx, key, color, selected, dp(24)));
        return iv;
    }

    private void loadColors() {
        FloatingDockStyle.Colors c = FloatingDockStyle.compute(rp);
        cCard = FloatingDockStyle.opaque(Theme.getColor(Theme.key_windowBackgroundWhite, rp));
        cText = FloatingDockStyle.opaque(Theme.getColor(Theme.key_windowBackgroundWhiteBlackText, rp));
        cPage = FloatingDockStyle.opaque(Theme.getColor(Theme.key_windowBackgroundGray, rp));
        cSub = FloatingDockStyle.mix(cText, cCard, 0.45f);
        cChip = FloatingDockStyle.mix(cCard, cText, 0.10f);
        cInd = c.indicator;
        cOnInd = c.sel;
        cBar = c.bar;
        cUnsel = c.unsel;
        cDark = FloatingDockStyle.lum(cCard) < 128;
    }

    private void toast(String s) {
        try {
            Toast.makeText(ctx, s, Toast.LENGTH_SHORT).show();
        } catch (Throwable ignore) {
        }
    }

    // ---------------------------------------------------------------- редактор
    private void showEditor() {
        sel = new ArrayList<>(FloatingDockConfig.enabledKeys());
        loadColors();
        Dialog dlg = new Dialog(ctx, android.R.style.Theme_Black_NoTitleBar);
        dialog = dlg;
        dlg.setContentView(buildUi());
        dlg.setCancelable(true);
        dlg.setCanceledOnTouchOutside(true);
        Window w = dlg.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new ColorDrawable(cPage));
            try {
                w.setStatusBarColor(cPage);
                w.setNavigationBarColor(cPage);
                if (!cDark) {
                    w.getDecorView().setSystemUiVisibility(0x2000 | 0x10);
                }
            } catch (Throwable ignore) {
            }
        }
        dlg.setOnDismissListener(d -> {
            dialog = null;
            rows.clear();
        });
        render();
        dlg.show();
        if (w != null) {
            w.setLayout(-1, -1);
        }
    }

    private View buildUi() {
        LinearLayout root = new LinearLayout(ctx);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(cPage);

        LinearLayout top = new LinearLayout(ctx);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);
        top.setPadding(dp(8), dp(28), dp(8), dp(4));
        FrameLayout back = new FrameLayout(ctx);
        back.addView(FloatingDockIconsHolder.back(ctx, cText), new FrameLayout.LayoutParams(dp(24), dp(24), Gravity.CENTER));
        back.setOnClickListener(v -> dismiss());
        top.addView(back, new LinearLayout.LayoutParams(dp(48), dp(48)));
        TextView title = text(tr("Настроить панель", "Customize the dock"), 20, cText, true);
        top.addView(title, new LinearLayout.LayoutParams(0, -2, 1f));
        FrameLayout reset = new FrameLayout(ctx);
        reset.addView(FloatingDockIconsHolder.reset(ctx, cSub), new FrameLayout.LayoutParams(dp(24), dp(24), Gravity.CENTER));
        reset.setContentDescription(tr("Сбросить кнопки", "Reset buttons"));
        reset.setOnClickListener(v -> {
            setSel(new ArrayList<>(FloatingDockConfig.DEFAULT_KEYS));
            toast(tr("Кнопки сброшены", "Buttons reset"));
        });
        top.addView(reset, new LinearLayout.LayoutParams(dp(48), dp(48)));
        root.addView(top, new LinearLayout.LayoutParams(-1, -2));

        scroll = new ScrollView(ctx);
        LinearLayout content = new LinearLayout(ctx);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp(12), dp(4), dp(12), dp(24));
        cardMain = card(content);
        cardOrder = card(content);
        cardPresets = card(content);
        cardLabels = card(content);
        scroll.addView(content, new FrameLayout.LayoutParams(-1, -2));
        root.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1f));
        return root;
    }

    private LinearLayout card(LinearLayout parent) {
        LinearLayout c = new LinearLayout(ctx);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setPadding(dp(10), dp(10), dp(10), dp(10));
        c.setBackground(rr(cCard, 20));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.setMargins(0, dp(6), 0, dp(6));
        parent.addView(c, lp);
        return c;
    }

    private void dismiss() {
        Dialog d = dialog;
        dialog = null;
        if (d != null) {
            try {
                d.dismiss();
            } catch (Throwable ignore) {
            }
        }
    }

    private void render() {
        if (dialog == null) {
            return;
        }
        renderMain();
        renderOrder();
        renderPresets();
        renderLabels();
    }

    private void renderLater() {
        if (scroll != null) {
            scroll.post(this::render);
        }
    }

    private void setSel(List<String> keys) {
        sel = new ArrayList<>(FloatingDockConfig.saveButtons(keys));
        renderLater();
    }

    private void toggle(String key) {
        if (key.equals("search")) {
            int placement = (FloatingDockConfig.num("search_placement") + 1) % 3;
            FloatingDockConfig.set("search_placement", placement);
            sel = new ArrayList<>(FloatingDockConfig.enabledKeys());
            toast(new String[]{tr("Поиск в капсуле", "Search inside the dock"),
                    tr("Поиск отдельно справа", "Search on the right"),
                    tr("Поиск скрыт", "Search hidden")}[placement]);
            renderLater();
            return;
        }
        if (sel.contains(key)) {
            if (sel.size() <= 2) {
                toast(tr("Нужно минимум 2 кнопки", "At least 2 buttons required"));
                return;
            }
            sel.remove(key);
        } else {
            sel.add(key);
        }
        sel = new ArrayList<>(FloatingDockConfig.saveButtons(sel));
        renderLater();
    }

    // ---------------------------------------------------------------- превью + плитки
    private void renderMain() {
        LinearLayout card = cardMain;
        card.removeAllViews();
        LinearLayout holder = new LinearLayout(ctx);
        holder.setGravity(Gravity.CENTER);
        holder.setBackground(rr(cPage, 18));
        holder.setPadding(dp(10), dp(10), dp(10), dp(10));
        LinearLayout cap = new LinearLayout(ctx);
        cap.setOrientation(LinearLayout.HORIZONTAL);
        cap.setGravity(Gravity.CENTER);
        cap.setBackground(rr(cBar, 30));
        cap.setPadding(dp(6), 0, dp(6), 0);
        boolean showLabels = FloatingDockConfig.bool("show_labels");
        String selected = null;
        for (String k : sel) {
            if (!FloatingDockConfig.NO_LABEL_KEYS.contains(k)) {
                selected = k;
                break;
            }
        }
        for (String k : sel) {
            boolean first = k.equals(selected);
            LinearLayout item = new LinearLayout(ctx);
            item.setOrientation(LinearLayout.HORIZONTAL);
            item.setGravity(Gravity.CENTER);
            if (first) {
                item.setBackground(rr(cInd, 22));
                item.setPadding(dp(10), 0, dp(10), 0);
            }
            item.addView(iconView(k, first ? cOnInd : cUnsel, first), new LinearLayout.LayoutParams(dp(24), dp(24)));
            if (first && showLabels) {
                TextView tv = text(FloatingDockConfig.label(k), 12, cOnInd, true);
                tv.setSingleLine(true);
                LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(-2, -2);
                tlp.setMargins(dp(6), 0, 0, 0);
                item.addView(tv, tlp);
            }
            LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(0, dp(40), first && showLabels ? 2f : 1f);
            ilp.setMargins(dp(2), 0, dp(2), 0);
            cap.addView(item, ilp);
        }
        holder.addView(cap, new LinearLayout.LayoutParams(0, dp(56), 1f));
        if (FloatingDockConfig.num("search_placement") == 1) {
            FloatingDockStyle.Colors colors = FloatingDockStyle.compute(rp);
            int size = dp(FloatingDockConfig.num("search_size"));
            int fg = FloatingDockStyle.searchPalette(colors)[1];
            FrameLayout search = new FrameLayout(ctx);
            search.setBackground(FloatingDockStyle.searchBackground(colors, size, -1));
            int isz = FloatingDockStyle.searchIconSize(size, -1);
            search.addView(iconView("search", fg, false), new FrameLayout.LayoutParams(isz, isz, Gravity.CENTER));
            LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(size, size);
            slp.leftMargin = dp(FloatingDockConfig.num("search_gap"));
            slp.gravity = Gravity.CENTER_VERTICAL;
            holder.addView(search, slp);
        }
        LinearLayout.LayoutParams hlp = new LinearLayout.LayoutParams(-1, -2);
        hlp.setMargins(0, 0, 0, dp(10));
        card.addView(holder, hlp);

        int perRow = 3;
        List<String> all = FloatingDockConfig.DEFAULT_ORDER;
        for (int r = 0; r < all.size(); r += perRow) {
            LinearLayout row = new LinearLayout(ctx);
            row.setOrientation(LinearLayout.HORIZONTAL);
            int end = Math.min(all.size(), r + perRow);
            for (int i = r; i < end; i++) {
                row.addView(chip(all.get(i)), cellLp(72));
            }
            for (int i = end - r; i < perRow; i++) {
                row.addView(new View(ctx), cellLp(72));
            }
            card.addView(row, new LinearLayout.LayoutParams(-1, -2));
        }
    }

    private LinearLayout.LayoutParams cellLp(int h) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(h), 1f);
        lp.setMargins(dp(3), dp(3), dp(3), dp(3));
        return lp;
    }

    private View chip(final String key) {
        boolean on = sel.contains(key) || (key.equals("search") && FloatingDockConfig.num("search_placement") == 1);
        LinearLayout v = new LinearLayout(ctx);
        v.setOrientation(LinearLayout.VERTICAL);
        v.setGravity(Gravity.CENTER);
        v.setBackground(rr(on ? cInd : cChip, 16));
        v.setContentDescription(FloatingDockConfig.label(key));
        int rgb = on ? cOnInd : cUnsel;
        v.addView(iconView(key, rgb, on), new LinearLayout.LayoutParams(dp(24), dp(24)));
        String label = FloatingDockConfig.label(key);
        if (key.equals("search") && FloatingDockConfig.num("search_placement") == 1) {
            label += tr(" · справа", " · right");
        }
        TextView tv = text(label, 12, rgb, true);
        tv.setSingleLine(true);
        tv.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(-2, -2);
        tlp.setMargins(0, dp(4), 0, 0);
        v.addView(tv, tlp);
        v.setOnClickListener(x -> toggle(key));
        return v;
    }

    // ---------------------------------------------------------------- порядок
    private void head(LinearLayout card, String title, String sub) {
        TextView t = text(title, 17, cText, true);
        t.setPadding(dp(6), dp(4), dp(6), 0);
        card.addView(t, new LinearLayout.LayoutParams(-2, -2));
        TextView s = text(sub, 13, cSub, false);
        s.setPadding(dp(6), 0, dp(6), dp(6));
        card.addView(s, new LinearLayout.LayoutParams(-2, -2));
    }

    private void renderOrder() {
        LinearLayout card = cardOrder;
        card.removeAllViews();
        head(card, tr("Порядок вкладок", "Tab order"),
                tr("Зажми ручку справа и тяни вверх или вниз", "Hold the handle and drag up or down"));
        rowH = dp(52);
        LinearLayout box = new LinearLayout(ctx);
        box.setOrientation(LinearLayout.VERTICAL);
        rows.clear();
        for (int i = 0; i < sel.size(); i++) {
            final int index = i;
            String k = sel.get(i);
            LinearLayout row = new LinearLayout(ctx);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(dp(10), 0, 0, 0);
            row.setContentDescription(FloatingDockConfig.label(k));
            row.addView(iconView(k, cText, false), new LinearLayout.LayoutParams(dp(24), dp(24)));
            TextView tv = text(FloatingDockConfig.label(k), 16, cText, false);
            LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(0, -2, 1f);
            tlp.setMargins(dp(14), 0, 0, 0);
            row.addView(tv, tlp);
            FrameLayout handle = new FrameLayout(ctx);
            ImageView hi = new ImageView(ctx);
            hi.setImageDrawable(FloatingDockIcons.makeIcon(FloatingDockIcons.ICON_HANDLE, cSub, dp(24)));
            handle.addView(hi, new FrameLayout.LayoutParams(dp(24), dp(24), Gravity.CENTER));
            handle.setOnTouchListener((v, ev) -> onHandle(index, ev));
            row.addView(handle, new LinearLayout.LayoutParams(dp(56), -1));
            box.addView(row, new LinearLayout.LayoutParams(-1, rowH));
            rows.add(row);
        }
        card.addView(box, new LinearLayout.LayoutParams(-1, -2));
    }

    private boolean onHandle(int i, MotionEvent ev) {
        int act = ev.getActionMasked();
        int n = rows.size();
        float h = rowH;
        if (act == MotionEvent.ACTION_DOWN) {
            dragIndex = i;
            dragTarget = i;
            dragY0 = ev.getRawY();
            LinearLayout row = rows.get(i);
            row.setBackground(rr(cChip, 14));
            row.setTranslationZ(dp(6));
            scroll.requestDisallowInterceptTouchEvent(true);
            return true;
        }
        if (dragIndex < 0) {
            if (act == MotionEvent.ACTION_UP || act == MotionEvent.ACTION_CANCEL) {
                scroll.requestDisallowInterceptTouchEvent(false);
            }
            return false;
        }
        int from = dragIndex;
        if (act == MotionEvent.ACTION_MOVE) {
            float dy = ev.getRawY() - dragY0;
            dy = Math.max(-from * h, Math.min((n - 1 - from) * h, dy));
            rows.get(from).setTranslationY(dy);
            int t = Math.max(0, Math.min(n - 1, Math.round(from + dy / h)));
            if (t != dragTarget) {
                dragTarget = t;
                for (int j = 0; j < n; j++) {
                    if (j == from) {
                        continue;
                    }
                    float ty = 0f;
                    if (from < t && j > from && j <= t) {
                        ty = -h;
                    } else if (t < from && j >= t && j < from) {
                        ty = h;
                    }
                    rows.get(j).animate().translationY(ty).setDuration(120).start();
                }
            }
            return true;
        }
        if (act == MotionEvent.ACTION_UP || act == MotionEvent.ACTION_CANCEL) {
            dragIndex = -1;
            scroll.requestDisallowInterceptTouchEvent(false);
            int t = act == MotionEvent.ACTION_UP ? dragTarget : from;
            if (t != from) {
                ArrayList<String> next = new ArrayList<>(sel);
                next.add(t, next.remove(from));
                setSel(next);
            } else {
                renderLater();
            }
            return true;
        }
        return true;
    }

    // ---------------------------------------------------------------- наборы
    private void renderPresets() {
        LinearLayout card = cardPresets;
        card.removeAllViews();
        head(card, tr("Готовые наборы", "Presets"),
                ru ? FloatingDockConfig.PRESETS.length + " пресетов" : FloatingDockConfig.PRESETS.length + " presets");
        int perRow = 3;
        FloatingDockConfig.Preset[] presets = FloatingDockConfig.PRESETS;
        for (int r = 0; r < presets.length; r += perRow) {
            LinearLayout row = new LinearLayout(ctx);
            row.setOrientation(LinearLayout.HORIZONTAL);
            int end = Math.min(presets.length, r + perRow);
            for (int i = r; i < end; i++) {
                row.addView(presetTile(presets[i]), cellLp(64));
            }
            for (int i = end - r; i < perRow; i++) {
                row.addView(new View(ctx), cellLp(64));
            }
            card.addView(row, new LinearLayout.LayoutParams(-1, -2));
        }
    }

    private String plural(int n) {
        if (!ru) {
            return n + " button" + (n == 1 ? "" : "s");
        }
        String w;
        if (n % 10 == 1 && n % 100 != 11) {
            w = "кнопка";
        } else if (n % 10 >= 2 && n % 10 <= 4 && !(n % 100 >= 12 && n % 100 <= 14)) {
            w = "кнопки";
        } else {
            w = "кнопок";
        }
        return n + " " + w;
    }

    private View presetTile(final FloatingDockConfig.Preset p) {
        boolean on = p.keys.equals(sel);
        LinearLayout v = new LinearLayout(ctx);
        v.setOrientation(LinearLayout.VERTICAL);
        v.setGravity(Gravity.CENTER);
        v.setBackground(rr(on ? cInd : cChip, 16));
        int fg = on ? cOnInd : cText;
        TextView t1 = text(ru ? p.ru : p.en, 13, fg, true);
        t1.setSingleLine(true);
        t1.setGravity(Gravity.CENTER);
        v.addView(t1, new LinearLayout.LayoutParams(-2, -2));
        TextView t2 = text(plural(p.keys.size()), 11, on ? fg : cSub, false);
        t2.setGravity(Gravity.CENTER);
        v.addView(t2, new LinearLayout.LayoutParams(-2, -2));
        v.setClickable(true);
        v.setOnClickListener(x -> {
            toast(tr("Набор «", "Preset “") + (ru ? p.ru : p.en) + tr("»", "”"));
            setSel(new ArrayList<>(p.keys));
        });
        return v;
    }

    // ---------------------------------------------------------------- подписи
    private void renderLabels() {
        LinearLayout card = cardLabels;
        card.removeAllViews();
        boolean on = FloatingDockConfig.bool("show_labels");
        LinearLayout row = new LinearLayout(ctx);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(6), dp(6), dp(6), dp(6));
        row.addView(text(tr("Подпись у выбранной вкладки", "Selected tab label"), 17, cText, true),
                new LinearLayout.LayoutParams(0, -2, 1f));
        FrameLayout track = new FrameLayout(ctx);
        track.setBackground(rr(on ? cInd : cChip, 16));
        View knob = new View(ctx);
        knob.setBackground(rr(on ? cOnInd : cSub, 12));
        FrameLayout.LayoutParams klp = new FrameLayout.LayoutParams(dp(24), dp(24),
                on ? (Gravity.END | Gravity.CENTER_VERTICAL) : (Gravity.START | Gravity.CENTER_VERTICAL));
        klp.setMargins(dp(4), 0, dp(4), 0);
        track.addView(knob, klp);
        row.addView(track, new LinearLayout.LayoutParams(dp(52), dp(32)));
        row.setClickable(true);
        row.setOnClickListener(v -> {
            FloatingDockConfig.set("show_labels", !FloatingDockConfig.bool("show_labels"));
            renderLater();
        });
        card.addView(row, new LinearLayout.LayoutParams(-1, -2));
    }

    // ---------------------------------------------------------------- галерея форм поиска
    private Dialog shapeDialog;
    private final ArrayList<View> shapeCells = new ArrayList<>();
    private FrameLayout sample;
    private ImageView sampleIcon;
    private TextView caption;
    private Runnable shapeChanged;

    private void showShapes(Runnable onChanged) {
        shapeChanged = onChanged;
        loadColors();
        DisplayMetrics metrics = ctx.getResources().getDisplayMetrics();
        int width = Math.min(metrics.widthPixels - dp(24), dp(480));
        int height = Math.min(metrics.heightPixels - dp(64), dp(720));
        Dialog d = new Dialog(ctx);
        shapeDialog = d;
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);
        d.setCancelable(true);
        d.setCanceledOnTouchOutside(true);
        d.setContentView(buildShapes(width));
        Window w = d.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new ColorDrawable(0));
            w.setDimAmount(0.45f);
        }
        d.setOnDismissListener(x -> {
            shapeDialog = null;
            shapeCells.clear();
        });
        refreshShapes();
        d.show();
        if (w != null) {
            w.setLayout(width, height);
        }
    }

    private View buildShapes(int width) {
        FloatingDockStyle.Colors colors = FloatingDockStyle.compute(rp);
        LinearLayout root = new LinearLayout(ctx);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(16), dp(18), dp(16), dp(10));
        root.setBackground(rr(cCard, 28));
        root.addView(text(tr("Форма поиска", "Search shape"), 22, cText, true), new LinearLayout.LayoutParams(-1, -2));
        TextView description = text(tr("Нажмите на образец, чтобы выбрать форму.", "Tap a sample to select a shape."), 14, cSub, false);
        LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(-1, -2);
        dlp.topMargin = dp(4);
        root.addView(description, dlp);

        LinearLayout example = new LinearLayout(ctx);
        example.setGravity(Gravity.CENTER);
        example.setPadding(dp(12), dp(14), dp(12), dp(14));
        example.setBackground(rr(cPage, 22));
        LinearLayout cap = new LinearLayout(ctx);
        cap.setGravity(Gravity.CENTER);
        cap.setBackground(FloatingDockStyle.barBackground(colors));
        String[] sampleKeys = {"chats", "contacts", "profile"};
        for (int i = 0; i < sampleKeys.length; i++) {
            FrameLayout slot = new FrameLayout(ctx);
            slot.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            slot.addView(iconView(sampleKeys[i], i == 0 ? colors.sel : colors.unsel, i == 0),
                    new FrameLayout.LayoutParams(dp(22), dp(22), Gravity.CENTER));
            cap.addView(slot, new LinearLayout.LayoutParams(0, dp(52), 1f));
        }
        example.addView(cap, new LinearLayout.LayoutParams(0, dp(56), 1f));
        sample = new FrameLayout(ctx);
        sample.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        sampleIcon = new ImageView(ctx);
        sample.addView(sampleIcon, new FrameLayout.LayoutParams(dp(24), dp(24), Gravity.CENTER));
        int size = dp(FloatingDockConfig.num("search_size"));
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(size, size);
        slp.leftMargin = dp(FloatingDockConfig.num("search_gap"));
        slp.gravity = Gravity.CENTER_VERTICAL;
        example.addView(sample, slp);
        LinearLayout.LayoutParams elp = new LinearLayout.LayoutParams(-1, -2);
        elp.setMargins(0, dp(14), 0, dp(8));
        root.addView(example, elp);
        caption = text("", 14, cText, true);
        root.addView(caption, new LinearLayout.LayoutParams(-1, -2));
        TextView note = text(tr("Для отдельной кнопки справа. Цвета и размер — из ваших настроек.",
                "For the separate button on the right. Uses your colors and size."), 12, cSub, false);
        LinearLayout.LayoutParams nlp = new LinearLayout.LayoutParams(-1, -2);
        nlp.setMargins(0, dp(4), 0, dp(8));
        root.addView(note, nlp);

        ScrollView sv = new ScrollView(ctx);
        LinearLayout grid = new LinearLayout(ctx);
        grid.setOrientation(LinearLayout.VERTICAL);
        sv.addView(grid, new FrameLayout.LayoutParams(-1, -2));
        root.addView(sv, new LinearLayout.LayoutParams(-1, 0, 1f));
        int columns = width >= dp(340) ? 3 : 2;
        float fontScale = Math.max(1f, ctx.getResources().getConfiguration().fontScale);
        int cellHeight = dp(78 + 30 * fontScale);
        int shapes = FloatingDockIcons.SEARCH_SHAPES.length;
        int[] palette = FloatingDockStyle.searchPalette(colors);
        for (int start = 0; start < shapes; start += columns) {
            LinearLayout row = new LinearLayout(ctx);
            row.setOrientation(LinearLayout.HORIZONTAL);
            int end = Math.min(start + columns, shapes);
            for (int index = start; index < end; index++) {
                final int shapeIndex = index;
                LinearLayout cell = new LinearLayout(ctx);
                cell.setOrientation(LinearLayout.VERTICAL);
                cell.setGravity(Gravity.CENTER);
                cell.setPadding(dp(4), dp(8), dp(4), dp(8));
                cell.setFocusable(true);
                FrameLayout s = new FrameLayout(ctx);
                int sampleSize = dp(52);
                s.setBackground(FloatingDockStyle.searchBackground(colors, sampleSize, index));
                int isz = FloatingDockStyle.searchIconSize(sampleSize, index);
                s.addView(iconView("search", palette[1], false), new FrameLayout.LayoutParams(isz, isz, Gravity.CENTER));
                s.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
                cell.addView(s, new LinearLayout.LayoutParams(sampleSize, sampleSize));
                TextView label = text(FloatingDockIcons.shapeLabel(index), 12, cText, false);
                label.setGravity(Gravity.CENTER);
                label.setMaxLines(2);
                LinearLayout.LayoutParams llp = new LinearLayout.LayoutParams(-1, -2);
                llp.topMargin = dp(6);
                cell.addView(label, llp);
                cell.setTag(label);
                cell.setOnClickListener(v -> {
                    if (FloatingDockConfig.num("search_shape") != shapeIndex) {
                        FloatingDockConfig.set("search_shape", shapeIndex);
                        if (shapeChanged != null) {
                            shapeChanged.run();
                        }
                    }
                    refreshShapes();
                });
                FloatingDockStyle.touchFeedback(cell, colors.sel, dp(18), true);
                LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(0, cellHeight, 1f);
                clp.setMargins(dp(3), dp(3), dp(3), dp(3));
                row.addView(cell, clp);
                shapeCells.add(cell);
            }
            for (int i = end - start; i < columns; i++) {
                row.addView(new View(ctx), new LinearLayout.LayoutParams(0, cellHeight, 1f));
            }
            grid.addView(row, new LinearLayout.LayoutParams(-1, -2));
        }
        TextView done = text(tr("Готово", "Done"), 15, cOnInd, true);
        done.setGravity(Gravity.CENTER);
        done.setBackground(rr(cInd, 24));
        done.setOnClickListener(v -> {
            Dialog d = shapeDialog;
            if (d != null) {
                d.dismiss();
            }
        });
        FloatingDockStyle.touchFeedback(done, cOnInd, dp(24), true);
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(-1, dp(48));
        blp.topMargin = dp(10);
        root.addView(done, blp);
        return root;
    }

    private void refreshShapes() {
        if (shapeDialog == null) {
            return;
        }
        int selected = FloatingDockConfig.num("search_shape");
        FloatingDockStyle.Colors colors = FloatingDockStyle.compute(rp);
        for (int index = 0; index < shapeCells.size(); index++) {
            View cell = shapeCells.get(index);
            boolean active = index == selected;
            cell.setSelected(active);
            GradientDrawable bg = rr(active ? cChip : cCard, 18);
            bg.setStroke(active ? dp(2) : 0, FloatingDockStyle.opaque(colors.sel));
            cell.setBackground(bg);
            TextView label = (TextView) cell.getTag();
            String name = FloatingDockIcons.shapeLabel(index);
            label.setText((active ? "✓ " : "") + name);
            cell.setContentDescription(name + (active ? tr(", выбрано", ", selected") : ""));
        }
        int size = dp(FloatingDockConfig.num("search_size"));
        sample.setBackground(FloatingDockStyle.searchBackground(colors, size, -1));
        int isz = FloatingDockStyle.searchIconSize(size, -1);
        ViewGroup.LayoutParams lp = sampleIcon.getLayoutParams();
        lp.width = lp.height = isz;
        sampleIcon.setLayoutParams(lp);
        sampleIcon.setImageDrawable(FloatingDockIcons.icon(ctx, "search", FloatingDockStyle.searchPalette(colors)[1], false, isz));
        caption.setText(FloatingDockIcons.shapeLabel(selected) + " · " + FloatingDockConfig.num("search_size") + " dp");
    }

    /** Мелкие иконки редактора (стрелка назад, сброс). */
    private static final class FloatingDockIconsHolder {
        static final String BACK = "M20 11H7.83l5.59-5.59L12 4l-8 8 8 8 1.41-1.41L7.83 13H20v-2z";
        static final String RESET = "M17.65 6.35C16.2 4.9 14.21 4 12 4c-4.42 0-7.99 3.58-7.99 8s3.57 8 7.99 8c3.73 0 6.84-2.55 7.73-6h-2.08"
                + "c-.82 2.33-3.04 4-5.65 4-3.31 0-6-2.69-6-6s2.69-6 6-6c1.66 0 3.14.69 4.22 1.78L13 11h7V4l-2.35 2.35z";

        static View back(Context c, int color) {
            ImageView iv = new ImageView(c);
            iv.setImageDrawable(FloatingDockIcons.makeIcon(BACK, color, dp(24)));
            return iv;
        }

        static View reset(Context c, int color) {
            ImageView iv = new ImageView(c);
            iv.setImageDrawable(FloatingDockIcons.makeIcon(RESET, color, dp(24)));
            return iv;
        }
    }
}
