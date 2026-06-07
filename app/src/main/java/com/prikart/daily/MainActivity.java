package com.prikart.daily;

import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.text.InputType;
import android.util.Base64;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Space;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.security.KeyStore;
import java.security.SecureRandom;
import java.security.spec.KeySpec;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.Iterator;
import java.util.Locale;

import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.PBEKeySpec;

public class MainActivity extends Activity {
    private static final int BG = Color.rgb(2, 5, 9);
    private static final int SURFACE = Color.rgb(8, 12, 18);
    private static final int PANEL = Color.rgb(12, 18, 27);
    private static final int PANEL_2 = Color.rgb(16, 24, 35);
    private static final int LINE = Color.rgb(37, 51, 68);
    private static final int TEXT = Color.rgb(239, 246, 252);
    private static final int MUTED = Color.rgb(132, 148, 166);
    private static final int CYAN = Color.rgb(52, 211, 195);
    private static final int BLUE = Color.rgb(72, 124, 255);
    private static final int PURPLE = Color.rgb(127, 95, 255);
    private static final int GREEN = Color.rgb(68, 190, 150);
    private static final int RADIUS = 4;

    private SecureStore store;
    private JSONObject database;
    private String today;
    private String screen = "locked";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().setFlags(WindowManager.LayoutParams.FLAG_SECURE, WindowManager.LayoutParams.FLAG_SECURE);
        today = new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date());
        store = new SecureStore(this);
        database = store.load();

        if (PinLock.hasPin(this)) {
            showUnlock();
        } else {
            showPinSetup();
        }
    }

    @Override
    public void onBackPressed() {
        if ("home".equals(screen)) {
            moveTaskToBack(true);
        } else if ("locked".equals(screen) || "pin_setup".equals(screen)) {
            super.onBackPressed();
        } else {
            showHome();
        }
    }

    private void showPinSetup() {
        screen = "pin_setup";
        LinearLayout root = base("Защита", "Приватный локальный трекер");
        root.addView(body("Придумай PIN минимум из 4 цифр. Он нужен только для входа в приложение."));
        EditText pin = input("PIN");
        pin.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_VARIATION_PASSWORD);
        root.addView(pin);
        root.addView(button("Сохранить PIN", CYAN, v -> {
            String value = pin.getText().toString().trim();
            if (value.length() < 4) {
                toast("Минимум 4 цифры");
                return;
            }
            PinLock.setPin(this, value);
            showHome();
        }));
        setContentView(scroll(root));
    }

    private void showUnlock() {
        screen = "locked";
        LinearLayout root = base("Prikart", "Личные данные под PIN");
        root.addView(body("Введите PIN, чтобы открыть приложение."));
        EditText pin = input("PIN");
        pin.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_VARIATION_PASSWORD);
        root.addView(pin);
        root.addView(button("Открыть", CYAN, v -> {
            if (PinLock.verify(this, pin.getText().toString().trim())) {
                showHome();
            } else {
                toast("Неверный PIN");
            }
        }));
        setContentView(scroll(root));
    }

    private void showHome() {
        screen = "home";
        LinearLayout root = base("Сегодня", today);
        root.addView(dayStrip());
        root.addView(space(8));

        LinearLayout rowOne = row();
        rowOne.addView(homeTile("✓", "Задачи", taskSummary(), completed(dayArray("tasks")), Math.max(dayArray("tasks").length(), 1), PURPLE, v -> showTasks()), tileParams(true));
        rowOne.addView(homeTile("◆", "Тренировки", workoutSummary(), completed(dayArray("workouts")), Math.max(dayArray("workouts").length(), 1), BLUE, v -> showWorkouts()), tileParams(false));
        root.addView(rowOne);

        LinearLayout rowTwo = row();
        rowTwo.addView(homeTile(moodEmoji(dayObject("mood").optInt("level", 0)), "Эмоции", moodSummaryShort(), dayObject("mood").optInt("level", 0), 5, CYAN, v -> showMood()), tileParams(true));
        rowTwo.addView(homeTile("₽", "Финансы", financeSummaryShort(), financeProgress(), 100, GREEN, v -> showFinance()), tileParams(false));
        root.addView(rowTwo);

        root.addView(space(10));
        root.addView(button("История", PANEL_2, v -> showHistory()));
        setContentView(scroll(root));
    }

    private void showTasks() {
        screen = "tasks";
        LinearLayout root = section("Задачи", "Быстро отметить день");
        root.addView(progressCard("Прогресс задач", completed(dayArray("tasks")), dayArray("tasks").length(), PURPLE));
        EditText title = input("Название задачи");
        EditText type = input("Тип: срочная / план / отложить");
        root.addView(title);
        root.addView(type);
        root.addView(button("Добавить задачу", PURPLE, v -> {
            if (empty(title)) return;
            JSONObject task = new JSONObject();
            put(task, "title", text(title));
            put(task, "type", textOr(type, "срочная"));
            put(task, "done", false);
            dayArray("tasks").put(task);
            saveAnd(() -> showTasks());
        }));
        addTaskList(root);
        setContentView(scroll(root));
    }

    private void addTaskList(LinearLayout root) {
        JSONArray tasks = dayArray("tasks");
        root.addView(subtitle("Список"));
        if (tasks.length() == 0) {
            root.addView(emptyState("Пока задач нет"));
        }
        for (int i = 0; i < tasks.length(); i++) {
            JSONObject task = tasks.optJSONObject(i);
            if (task == null) continue;
            int index = i;
            CheckBox box = checkItem((task.optBoolean("done") ? "✓ " : "") + task.optString("title") + "\n" + task.optString("type"));
            box.setChecked(task.optBoolean("done"));
            box.setOnCheckedChangeListener((buttonView, isChecked) -> {
                JSONObject item = dayArray("tasks").optJSONObject(index);
                if (item != null) {
                    put(item, "done", isChecked);
                    store.save(database);
                    showTasks();
                }
            });
            root.addView(box);
        }
    }

    private void showWorkouts() {
        screen = "workouts";
        LinearLayout root = section("Тренировки", "Подходы, повторы, чекбоксы");
        root.addView(progressCard("Прогресс тренировки", completed(dayArray("workouts")), dayArray("workouts").length(), BLUE));
        EditText type = input("Тип тренировки");
        EditText exercise = input("Упражнение / подход");
        EditText reps = input("Повторы");
        reps.setInputType(InputType.TYPE_CLASS_NUMBER);
        root.addView(type);
        root.addView(exercise);
        root.addView(reps);
        root.addView(button("Добавить подход", BLUE, v -> {
            if (empty(exercise)) return;
            JSONObject item = new JSONObject();
            put(item, "type", textOr(type, "тренировка"));
            put(item, "exercise", text(exercise));
            put(item, "reps", textOr(reps, "0"));
            put(item, "done", false);
            dayArray("workouts").put(item);
            saveAnd(() -> showWorkouts());
        }));
        addWorkoutList(root);
        setContentView(scroll(root));
    }

    private void addWorkoutList(LinearLayout root) {
        JSONArray items = dayArray("workouts");
        root.addView(subtitle("Подходы"));
        if (items.length() == 0) {
            root.addView(emptyState("Пока подходов нет"));
        }
        for (int i = 0; i < items.length(); i++) {
            JSONObject item = items.optJSONObject(i);
            if (item == null) continue;
            int index = i;
            CheckBox box = checkItem(item.optString("type") + "\n" + item.optString("exercise") + " · " + item.optString("reps") + " повт.");
            box.setChecked(item.optBoolean("done"));
            box.setOnCheckedChangeListener((buttonView, isChecked) -> {
                JSONObject workout = dayArray("workouts").optJSONObject(index);
                if (workout != null) {
                    put(workout, "done", isChecked);
                    store.save(database);
                    showWorkouts();
                }
            });
            root.addView(box);
        }
    }

    private void showMood() {
        screen = "mood";
        LinearLayout root = section("Эмоции", "Отметка состояния дня");
        int current = dayObject("mood").optInt("level", 0);
        root.addView(progressCard(moodEmoji(current) + " Настроение", current, 5, CYAN));
        root.addView(body("Выбери состояние дня"));

        LinearLayout moodRow = row();
        String[] labels = {"😣", "🙁", "😐", "🙂", "🔥"};
        String[] moods = {"Очень плохо", "Плохо", "Нормально", "Хорошо", "Отлично"};
        for (int i = 0; i < labels.length; i++) {
            int level = i + 1;
            TextView chip = moodChip(labels[i], current == level);
            chip.setOnClickListener(v -> {
                JSONObject mood = dayObject("mood");
                put(mood, "level", level);
                put(mood, "label", moods[level - 1]);
                saveAnd(() -> showMood());
            });
            moodRow.addView(chip, new LinearLayout.LayoutParams(0, dp(58), 1));
        }
        root.addView(moodRow);

        EditText note = input("Короткая заметка");
        note.setMinLines(3);
        note.setText(dayObject("mood").optString("note", ""));
        root.addView(note);
        root.addView(button("Сохранить заметку", CYAN, v -> {
            put(dayObject("mood"), "note", text(note));
            saveAnd(() -> showMood());
        }));
        root.addView(infoCard("Сводка", moodSummary()));
        setContentView(scroll(root));
    }

    private void showFinance() {
        screen = "finance";
        LinearLayout root = section("Финансы", "Доходы, расходы, итог дня");
        root.addView(infoCard("Итог", financeSummary()));
        EditText amount = input("Сумма");
        amount.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL | InputType.TYPE_NUMBER_FLAG_SIGNED);
        EditText note = input("Описание");
        root.addView(amount);
        root.addView(note);
        LinearLayout actionRow = row();
        actionRow.addView(button("Доход", CYAN, v -> addFinance(amount, note, "income")), actionParams(true));
        actionRow.addView(button("Расход", BLUE, v -> addFinance(amount, note, "expense")), actionParams(false));
        root.addView(actionRow);
        addFinanceList(root);
        setContentView(scroll(root));
    }

    private void addFinance(EditText amount, EditText note, String type) {
        if (empty(amount)) return;
        JSONObject item = new JSONObject();
        put(item, "type", type);
        put(item, "amount", parseAmount(text(amount)));
        put(item, "note", text(note));
        dayArray("finance").put(item);
        saveAnd(() -> showFinance());
    }

    private void addFinanceList(LinearLayout root) {
        JSONArray items = dayArray("finance");
        root.addView(subtitle("Операции"));
        if (items.length() == 0) {
            root.addView(emptyState("Пока операций нет"));
        }
        for (int i = items.length() - 1; i >= 0; i--) {
            JSONObject item = items.optJSONObject(i);
            if (item == null) continue;
            boolean income = "income".equals(item.optString("type"));
            String sign = income ? "+" : "-";
            root.addView(infoCard(sign + item.optDouble("amount"), item.optString("note"), income ? CYAN : BLUE));
        }
    }

    private void showHistory() {
        screen = "history";
        LinearLayout root = section("История", "Сводка по дням");
        JSONObject days = database.optJSONObject("days");
        ArrayList<String> keys = new ArrayList<>();
        if (days != null) {
            Iterator<String> iterator = days.keys();
            while (iterator.hasNext()) keys.add(iterator.next());
        }
        Collections.sort(keys, Collections.reverseOrder());
        if (keys.isEmpty()) {
            root.addView(emptyState("Пока нет записей"));
        }
        for (String date : keys) {
            root.addView(infoCard(date, daySummary(date), PANEL_2, v -> showHistoryDay(date)));
        }
        setContentView(scroll(root));
    }

    private void showHistoryDay(String date) {
        screen = "history_day";
        LinearLayout root = section(date, "Детали дня");
        root.addView(infoCard("Задачи", taskSummary(date), PURPLE));
        root.addView(infoCard("Тренировки", workoutSummary(date), BLUE));
        root.addView(infoCard("Эмоции", moodSummary(date), CYAN));
        root.addView(infoCard("Финансы", financeSummary(date), GREEN));
        setContentView(scroll(root));
    }

    private LinearLayout base(String title, String overline) {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(18), dp(22), dp(18), dp(24));
        root.setBackgroundColor(BG);

        TextView small = new TextView(this);
        small.setText(overline);
        small.setTextColor(MUTED);
        small.setTextSize(12);
        small.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        small.setAllCaps(true);
        root.addView(small);

        TextView heading = new TextView(this);
        heading.setText(title);
        heading.setTextColor(TEXT);
        heading.setTextSize(30);
        heading.setTypeface(Typeface.create("sans-serif-condensed", Typeface.BOLD));
        heading.setIncludeFontPadding(false);
        root.addView(heading);
        root.addView(space(14));
        return root;
    }

    private LinearLayout section(String title, String overline) {
        LinearLayout root = base(title, overline);
        root.addView(button("← Главный экран", PANEL_2, v -> showHome()));
        root.addView(space(8));
        return root;
    }

    private ScrollView scroll(View content) {
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setBackgroundColor(BG);
        scroll.addView(content);
        return scroll;
    }

    private View dayStrip() {
        LinearLayout strip = new LinearLayout(this);
        strip.setOrientation(LinearLayout.VERTICAL);
        strip.setPadding(dp(12), dp(10), dp(12), dp(10));
        strip.setBackground(panelBg(SURFACE, LINE, RADIUS));
        strip.addView(body("Данные хранятся локально. Интернет и разрешения не используются."));
        return strip;
    }

    private View homeTile(String icon, String title, String value, int done, int total, int accent, View.OnClickListener listener) {
        LinearLayout tile = new LinearLayout(this);
        tile.setOrientation(LinearLayout.VERTICAL);
        tile.setGravity(Gravity.CENTER_VERTICAL);
        tile.setPadding(dp(14), dp(12), dp(14), dp(12));
        tile.setClickable(true);
        tile.setOnClickListener(listener);
        tile.setBackground(panelBg(PANEL, accent, RADIUS));

        TextView iconView = new TextView(this);
        iconView.setText(icon);
        iconView.setTextColor(accent);
        iconView.setTextSize(30);
        iconView.setGravity(Gravity.START);
        iconView.setTypeface(Typeface.DEFAULT_BOLD);
        tile.addView(iconView);

        TextView titleView = new TextView(this);
        titleView.setText(title);
        titleView.setTextColor(TEXT);
        titleView.setTextSize(20);
        titleView.setTypeface(Typeface.create("sans-serif-condensed", Typeface.BOLD));
        titleView.setIncludeFontPadding(false);
        tile.addView(titleView);

        TextView valueView = body(value);
        valueView.setMaxLines(2);
        tile.addView(valueView);
        tile.addView(miniBar(done, total, accent));
        return tile;
    }

    private LinearLayout.LayoutParams tileParams(boolean left) {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(0, dp(164), 1);
        params.setMargins(left ? 0 : dp(6), dp(6), left ? dp(6) : 0, dp(6));
        return params;
    }

    private LinearLayout.LayoutParams actionParams(boolean left) {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(0, dp(50), 1);
        params.setMargins(left ? 0 : dp(5), dp(5), left ? dp(5) : 0, dp(5));
        return params;
    }

    private View progressCard(String title, int done, int total, int accent) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(14), dp(12), dp(14), dp(12));
        card.setBackground(panelBg(PANEL, accent, RADIUS));
        card.addView(subtitle(title));
        card.addView(body(done + "/" + total));
        card.addView(miniBar(done, Math.max(total, 1), accent));
        setMargins(card, 0, dp(4), 0, dp(10));
        return card;
    }

    private View miniBar(int done, int total, int accent) {
        LinearLayout outer = new LinearLayout(this);
        outer.setOrientation(LinearLayout.HORIZONTAL);
        outer.setBackground(rounded(Color.rgb(25, 34, 45), dp(2)));
        outer.setPadding(0, 0, 0, 0);
        int safeTotal = Math.max(total, 1);
        int safeDone = Math.max(0, Math.min(done, safeTotal));

        TextView fill = new TextView(this);
        fill.setBackground(rounded(accent, dp(2)));
        TextView rest = new TextView(this);
        outer.addView(fill, new LinearLayout.LayoutParams(0, dp(5), safeDone));
        outer.addView(rest, new LinearLayout.LayoutParams(0, dp(5), safeTotal - safeDone));
        return outer;
    }

    private View infoCard(String title, String value) {
        return infoCard(title, value, LINE, null);
    }

    private View infoCard(String title, String value, int accent) {
        return infoCard(title, value, accent, null);
    }

    private View infoCard(String title, String value, int accent, View.OnClickListener listener) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(14), dp(12), dp(14), dp(12));
        card.setBackground(panelBg(PANEL, accent, RADIUS));
        if (listener != null) {
            card.setClickable(true);
            card.setOnClickListener(listener);
        }
        card.addView(subtitle(title));
        card.addView(body(value == null || value.isEmpty() ? "Без описания" : value));
        setMargins(card, 0, dp(5), 0, dp(7));
        return card;
    }

    private Button button(String label, int color, View.OnClickListener listener) {
        Button button = new Button(this);
        button.setText(label);
        button.setTextColor(TEXT);
        button.setTextSize(14);
        button.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        button.setAllCaps(false);
        button.setBackground(panelBg(color, LINE, RADIUS));
        button.setOnClickListener(listener);
        button.setPadding(dp(12), 0, dp(12), 0);
        return button;
    }

    private CheckBox checkItem(String text) {
        CheckBox box = new CheckBox(this);
        box.setText(text);
        box.setTextColor(TEXT);
        box.setTextSize(15);
        box.setTypeface(Typeface.create("sans-serif", Typeface.NORMAL));
        box.setPadding(dp(10), dp(8), dp(10), dp(8));
        box.setBackground(panelBg(PANEL_2, LINE, RADIUS));
        setMargins(box, 0, dp(4), 0, dp(6));
        return box;
    }

    private TextView moodChip(String emoji, boolean selected) {
        TextView chip = new TextView(this);
        chip.setText(emoji);
        chip.setTextSize(25);
        chip.setGravity(Gravity.CENTER);
        chip.setBackground(panelBg(selected ? Color.rgb(20, 45, 48) : PANEL_2, selected ? CYAN : LINE, RADIUS));
        return chip;
    }

    private TextView subtitle(String text) {
        TextView view = new TextView(this);
        view.setText(text);
        view.setTextColor(TEXT);
        view.setTextSize(17);
        view.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        view.setPadding(0, dp(2), 0, dp(5));
        return view;
    }

    private TextView body(String text) {
        TextView view = new TextView(this);
        view.setText(text);
        view.setTextColor(MUTED);
        view.setTextSize(14);
        view.setLineSpacing(0, 1.08f);
        view.setPadding(0, dp(3), 0, dp(7));
        return view;
    }

    private TextView emptyState(String text) {
        TextView view = body(text);
        view.setGravity(Gravity.CENTER);
        view.setPadding(dp(12), dp(18), dp(12), dp(18));
        view.setBackground(panelBg(SURFACE, LINE, RADIUS));
        return view;
    }

    private EditText input(String hint) {
        EditText input = new EditText(this);
        input.setHint(hint);
        input.setHintTextColor(MUTED);
        input.setTextColor(TEXT);
        input.setTextSize(15);
        input.setSingleLine(false);
        input.setTypeface(Typeface.create("sans-serif", Typeface.NORMAL));
        input.setPadding(dp(12), dp(10), dp(12), dp(10));
        input.setBackground(panelBg(PANEL_2, LINE, RADIUS));
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
        params.setMargins(0, dp(5), 0, dp(8));
        input.setLayoutParams(params);
        return input;
    }

    private LinearLayout row() {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER);
        return row;
    }

    private GradientDrawable panelBg(int color, int stroke, int radiusDp) {
        GradientDrawable drawable = rounded(color, dp(radiusDp));
        drawable.setStroke(dp(1), stroke);
        return drawable;
    }

    private GradientDrawable rounded(int color, int radius) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(color);
        drawable.setCornerRadius(radius);
        return drawable;
    }

    private void setMargins(View view, int left, int top, int right, int bottom) {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
        params.setMargins(left, top, right, bottom);
        view.setLayoutParams(params);
    }

    private Space space(int height) {
        Space space = new Space(this);
        space.setLayoutParams(new LinearLayout.LayoutParams(1, dp(height)));
        return space;
    }

    private JSONObject day() {
        return day(today);
    }

    private JSONObject day(String date) {
        JSONObject days = database.optJSONObject("days");
        if (days == null) {
            days = new JSONObject();
            put(database, "days", days);
        }
        JSONObject day = days.optJSONObject(date);
        if (day == null) {
            day = new JSONObject();
            put(days, date, day);
        }
        return day;
    }

    private JSONArray dayArray(String key) {
        JSONObject day = day();
        JSONArray array = day.optJSONArray(key);
        if (array == null) {
            array = new JSONArray();
            put(day, key, array);
        }
        return array;
    }

    private JSONObject dayObject(String key) {
        JSONObject day = day();
        JSONObject object = day.optJSONObject(key);
        if (object == null) {
            object = new JSONObject();
            put(day, key, object);
        }
        return object;
    }

    private String daySummary(String date) {
        return taskSummary(date) + "\n" + workoutSummary(date) + "\n" + moodSummary(date) + "\n" + financeSummary(date);
    }

    private String taskSummary() {
        return taskSummary(today);
    }

    private String taskSummary(String date) {
        JSONArray tasks = day(date).optJSONArray("tasks");
        int total = tasks == null ? 0 : tasks.length();
        int done = tasks == null ? 0 : completed(tasks);
        return done + "/" + total + " выполнено";
    }

    private String workoutSummary() {
        return workoutSummary(today);
    }

    private String workoutSummary(String date) {
        JSONArray items = day(date).optJSONArray("workouts");
        int total = items == null ? 0 : items.length();
        int done = items == null ? 0 : completed(items);
        return done + "/" + total + " подходов";
    }

    private String moodSummary() {
        return moodSummary(today);
    }

    private String moodSummary(String date) {
        JSONObject mood = day(date).optJSONObject("mood");
        if (mood == null || mood.optInt("level", 0) == 0) return "Настроение не выбрано";
        String note = mood.optString("note", "");
        return moodEmoji(mood.optInt("level")) + " " + mood.optInt("level") + "/5 · " + mood.optString("label") + (note.isEmpty() ? "" : "\n" + note);
    }

    private String moodSummaryShort() {
        JSONObject mood = dayObject("mood");
        if (mood.optInt("level", 0) == 0) return "Не выбрано";
        return moodEmoji(mood.optInt("level")) + " " + mood.optString("label");
    }

    private String moodEmoji(int level) {
        switch (level) {
            case 1: return "😣";
            case 2: return "🙁";
            case 3: return "😐";
            case 4: return "🙂";
            case 5: return "🔥";
            default: return "?";
        }
    }

    private String financeSummary() {
        return financeSummary(today);
    }

    private String financeSummary(String date) {
        double[] totals = financeTotals(date);
        return "Доход " + formatMoney(totals[0]) + " · расход " + formatMoney(totals[1]) + " · профит " + formatMoney(totals[0] - totals[1]);
    }

    private String financeSummaryShort() {
        double[] totals = financeTotals(today);
        return "Профит " + formatMoney(totals[0] - totals[1]);
    }

    private int financeProgress() {
        double[] totals = financeTotals(today);
        double income = Math.max(totals[0], 1);
        double profit = Math.max(0, totals[0] - totals[1]);
        return (int) Math.min(100, Math.round((profit / income) * 100));
    }

    private double[] financeTotals(String date) {
        JSONArray items = day(date).optJSONArray("finance");
        double income = 0;
        double expense = 0;
        if (items != null) {
            for (int i = 0; i < items.length(); i++) {
                JSONObject item = items.optJSONObject(i);
                if (item == null) continue;
                if ("income".equals(item.optString("type"))) income += item.optDouble("amount");
                else expense += item.optDouble("amount");
            }
        }
        return new double[]{income, expense};
    }

    private String formatMoney(double value) {
        if (Math.abs(value - Math.round(value)) < 0.001) {
            return String.valueOf((long) Math.round(value));
        }
        return String.format(Locale.US, "%.2f", value);
    }

    private int completed(JSONArray array) {
        int done = 0;
        for (int i = 0; i < array.length(); i++) {
            JSONObject item = array.optJSONObject(i);
            if (item != null && item.optBoolean("done")) done++;
        }
        return done;
    }

    private boolean empty(EditText editText) {
        if (text(editText).isEmpty()) {
            toast("Заполни поле");
            return true;
        }
        return false;
    }

    private String text(EditText editText) {
        return editText.getText().toString().trim();
    }

    private String textOr(EditText editText, String fallback) {
        String value = text(editText);
        return value.isEmpty() ? fallback : value;
    }

    private double parseAmount(String value) {
        try {
            return Double.parseDouble(value.replace(",", "."));
        } catch (NumberFormatException ex) {
            return 0;
        }
    }

    private void put(JSONObject object, String key, Object value) {
        try {
            object.put(key, value);
        } catch (JSONException ex) {
            throw new IllegalStateException(ex);
        }
    }

    private void saveAnd(Runnable next) {
        store.save(database);
        next.run();
    }

    private void toast(String text) {
        Toast.makeText(this, text, Toast.LENGTH_SHORT).show();
    }

    private int dp(int value) {
        return (int) (value * getResources().getDisplayMetrics().density);
    }

    static class SecureStore {
        private static final String FILE_NAME = "private_days.enc";
        private static final String KEY_ALIAS = "prikart-local-aes-key";
        private final Context context;

        SecureStore(Context context) {
            this.context = context;
        }

        JSONObject load() {
            File file = new File(context.getFilesDir(), FILE_NAME);
            if (!file.exists()) return emptyDb();
            try {
                JSONObject wrapper = new JSONObject(new String(read(file), StandardCharsets.UTF_8));
                byte[] iv = Base64.decode(wrapper.getString("iv"), Base64.NO_WRAP);
                byte[] data = Base64.decode(wrapper.getString("data"), Base64.NO_WRAP);
                Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
                cipher.init(Cipher.DECRYPT_MODE, key(), new GCMParameterSpec(128, iv));
                return new JSONObject(new String(cipher.doFinal(data), StandardCharsets.UTF_8));
            } catch (Exception ex) {
                return emptyDb();
            }
        }

        void save(JSONObject db) {
            try {
                Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
                cipher.init(Cipher.ENCRYPT_MODE, key());
                byte[] encrypted = cipher.doFinal(db.toString().getBytes(StandardCharsets.UTF_8));
                JSONObject wrapper = new JSONObject();
                wrapper.put("iv", Base64.encodeToString(cipher.getIV(), Base64.NO_WRAP));
                wrapper.put("data", Base64.encodeToString(encrypted, Base64.NO_WRAP));
                File file = new File(context.getFilesDir(), FILE_NAME);
                try (FileOutputStream output = new FileOutputStream(file, false)) {
                    output.write(wrapper.toString().getBytes(StandardCharsets.UTF_8));
                }
            } catch (Exception ex) {
                throw new IllegalStateException("Cannot save encrypted store", ex);
            }
        }

        private SecretKey key() throws Exception {
            KeyStore store = KeyStore.getInstance("AndroidKeyStore");
            store.load(null);
            if (!store.containsAlias(KEY_ALIAS)) {
                KeyGenerator generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore");
                KeyGenParameterSpec spec = new KeyGenParameterSpec.Builder(
                        KEY_ALIAS,
                        KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT)
                        .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                        .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                        .setRandomizedEncryptionRequired(true)
                        .build();
                generator.init(spec);
                generator.generateKey();
            }
            return (SecretKey) store.getKey(KEY_ALIAS, null);
        }

        private JSONObject emptyDb() {
            JSONObject db = new JSONObject();
            try {
                db.put("days", new JSONObject());
            } catch (JSONException ex) {
                throw new IllegalStateException(ex);
            }
            return db;
        }

        private byte[] read(File file) throws Exception {
            try (FileInputStream input = new FileInputStream(file);
                 ByteArrayOutputStream output = new ByteArrayOutputStream()) {
                byte[] buffer = new byte[4096];
                int count;
                while ((count = input.read(buffer)) != -1) {
                    output.write(buffer, 0, count);
                }
                return output.toByteArray();
            }
        }
    }

    static class PinLock {
        private static final String PREFS = "pin-lock";
        private static final String SALT = "salt";
        private static final String HASH = "hash";
        private static final int ITERATIONS = 120_000;

        static boolean hasPin(Context context) {
            return prefs(context).contains(HASH);
        }

        static void setPin(Context context, String pin) {
            try {
                byte[] salt = new byte[16];
                new SecureRandom().nextBytes(salt);
                prefs(context).edit()
                        .putString(SALT, Base64.encodeToString(salt, Base64.NO_WRAP))
                        .putString(HASH, Base64.encodeToString(hash(pin, salt), Base64.NO_WRAP))
                        .apply();
            } catch (Exception ex) {
                throw new IllegalStateException("Cannot set PIN", ex);
            }
        }

        static boolean verify(Context context, String pin) {
            try {
                SharedPreferences prefs = prefs(context);
                byte[] salt = Base64.decode(prefs.getString(SALT, ""), Base64.NO_WRAP);
                byte[] expected = Base64.decode(prefs.getString(HASH, ""), Base64.NO_WRAP);
                byte[] actual = hash(pin, salt);
                if (expected.length != actual.length) return false;
                int diff = 0;
                for (int i = 0; i < expected.length; i++) diff |= expected[i] ^ actual[i];
                return diff == 0;
            } catch (Exception ex) {
                return false;
            }
        }

        private static byte[] hash(String pin, byte[] salt) throws Exception {
            SecretKeyFactory factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256");
            KeySpec spec = new PBEKeySpec(pin.toCharArray(), salt, ITERATIONS, 256);
            return factory.generateSecret(spec).getEncoded();
        }

        private static SharedPreferences prefs(Context context) {
            return context.getSharedPreferences(PREFS, MODE_PRIVATE);
        }
    }
}
