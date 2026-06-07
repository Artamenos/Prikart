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
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Space;
import android.widget.Spinner;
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
import java.util.Calendar;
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
    private static final int MONEY = Color.rgb(74, 179, 218);
    private static final int INCOME = Color.rgb(34, 217, 130);
    private static final int EXPENSE = Color.rgb(255, 68, 86);
    private static final int RED = Color.rgb(238, 82, 96);
    private static final int RADIUS = 4;

    private static final String[] TASK_TYPES = {"Срочно", "Отложить", "Можно пропустить"};
    private static final String[] UPPER_EXERCISES = {"Отжимания", "Жим плечами", "Тяга к поясу", "Сгибания рук", "Разгибания рук", "Планка"};
    private static final String[] LOWER_EXERCISES = {"Приседания", "Выпады", "Ягодичный мост", "Подъемы на икры", "Скручивания", "Лодочка"};

    private SecureStore store;
    private JSONObject database;
    private String today;
    private String todayLabel;
    private String screen = "locked";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().setFlags(WindowManager.LayoutParams.FLAG_SECURE, WindowManager.LayoutParams.FLAG_SECURE);
        today = new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date());
        todayLabel = displayDate(new Date());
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
        LinearLayout root = base(todayLabel, "");
        root.addView(space(280));

        LinearLayout rowOne = row();
        rowOne.addView(homeTile("\uD83D\uDCCB", "\u0417\u0430\u0434\u0430\u0447\u0438", taskSummary(), PURPLE, false, 0, 1, taskCategorySummary(), v -> showTasks()), tileParams(true));
        rowOne.addView(homeTile("\uD83C\uDFCB\uFE0F", "\u0422\u0440\u0435\u043d\u0438\u0440\u043e\u0432\u043a\u0438", workoutSummary(), BLUE, true, completed(dayArray("workouts")), workoutGoal(), "", v -> showWorkouts()), tileParams(false));
        root.addView(rowOne);

        LinearLayout rowTwo = row();
        rowTwo.addView(homeTile("\u00AF\\_(\u30C4)_/\u00AF", "\u042d\u043c\u043e\u0446\u0438\u0438", moodInlineStatus(), CYAN, false, 0, 1, "", v -> showMood()), tileParams(true));
        rowTwo.addView(homeTile("\u20BD", "\u0424\u0438\u043d\u0430\u043d\u0441\u044b", financeInlineStatus(), MONEY, false, 0, 1, "", v -> showFinance()), tileParams(false));
        root.addView(rowTwo);

        root.addView(space(8));
        root.addView(button("История", PANEL_2, v -> showHistory()));
        setContentView(scroll(root));
    }

    private void showTasks() {
        screen = "tasks";
        LinearLayout root = section("Задачи", "Дела дня");
        root.addView(infoCard("Категории", taskCategorySummary(), PURPLE));
        root.addView(space(4));

        EditText title = input("Название задачи");
        EditText description = input("Описание задачи");
        description.setMinLines(1);
        description.setMaxLines(1);
        Spinner type = spinner(TASK_TYPES);
        root.addView(title);
        root.addView(description);
        root.addView(type);
        root.addView(space(2));
        root.addView(button("Добавить задачу", PURPLE, v -> {
            if (empty(title)) return;
            JSONObject task = new JSONObject();
            put(task, "title", text(title));
            put(task, "description", text(description));
            put(task, "type", selected(type));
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
            root.addView(taskCard(task, i));
        }
    }

    private View taskCard(JSONObject task, int index) {
        LinearLayout card = editableCard(taskEmoji(task.optString("type")) + " " + task.optString("title"), task.optString("description"), PURPLE);
        CheckBox done = checkItem("Выполнено");
        done.setChecked(task.optBoolean("done"));
        done.setOnCheckedChangeListener((buttonView, isChecked) -> {
            JSONObject item = dayArray("tasks").optJSONObject(index);
            if (item != null) {
                put(item, "done", isChecked);
                store.save(database);
                showTasks();
            }
        });
        card.addView(done);
        card.addView(editDeleteRow(v -> showEditTask(index), v -> {
            dayArray("tasks").remove(index);
            saveAnd(() -> showTasks());
        }));
        return card;
    }

    private void showEditTask(int index) {
        screen = "task_edit";
        JSONObject task = dayArray("tasks").optJSONObject(index);
        if (task == null) {
            showTasks();
            return;
        }
        LinearLayout root = section("Задачи", "Редактирование");
        EditText title = input("Название задачи");
        title.setText(task.optString("title"));
        EditText description = input("Описание задачи");
        description.setMinLines(1);
        description.setMaxLines(1);
        description.setText(task.optString("description"));
        Spinner type = spinner(TASK_TYPES);
        setSpinner(type, task.optString("type"));
        CheckBox done = checkItem("Выполнено");
        done.setChecked(task.optBoolean("done"));
        root.addView(title);
        root.addView(description);
        root.addView(type);
        root.addView(done);
        root.addView(space(2));
        root.addView(button("Сохранить", PURPLE, v -> {
            if (empty(title)) return;
            put(task, "title", text(title));
            put(task, "description", text(description));
            put(task, "type", selected(type));
            put(task, "done", done.isChecked());
            saveAnd(() -> showTasks());
        }));
        root.addView(button("Удалить", RED, v -> {
            dayArray("tasks").remove(index);
            saveAnd(() -> showTasks());
        }));
        setContentView(scroll(root));
    }

    private void showWorkouts() {
        screen = "workouts";
        LinearLayout root = section("Тренировки", "Цель, зона, подходы");
        JSONObject meta = dayObject("workoutMeta");
        String zone = meta.optString("zone", "upper");
        root.addView(progressCard("Прогресс дня", completed(dayArray("workouts")), workoutGoal(), BLUE));
        root.addView(space(4));

        EditText goal = input("Цель на день: подходов");
        goal.setInputType(InputType.TYPE_CLASS_NUMBER);
        goal.setText(String.valueOf(workoutGoal()));
        root.addView(goal);
        root.addView(space(2));
        root.addView(button("Сохранить цель", BLUE, v -> {
            put(meta, "goal", Math.max(1, parseInt(text(goal), workoutGoal())));
            store.save(database);
            showWorkouts();
        }));

        LinearLayout zones = row();
        zones.addView(button(zone.equals("upper") ? "Верх ✓" : "Верх", zone.equals("upper") ? BLUE : PANEL_2, v -> {
            put(meta, "zone", "upper");
            store.save(database);
            showWorkouts();
        }), actionParams(true));
        zones.addView(button(zone.equals("lower") ? "Низ ✓" : "Низ", zone.equals("lower") ? BLUE : PANEL_2, v -> {
            put(meta, "zone", "lower");
            store.save(database);
            showWorkouts();
        }), actionParams(false));
        root.addView(zones);
        root.addView(space(4));

        Spinner exercise = spinner(zone.equals("upper") ? UPPER_EXERCISES : LOWER_EXERCISES);
        EditText sets = input("Количество подходов");
        sets.setInputType(InputType.TYPE_CLASS_NUMBER);
        EditText reps = input("Повторы в подходе");
        reps.setInputType(InputType.TYPE_CLASS_NUMBER);
        root.addView(exercise);
        root.addView(sets);
        root.addView(reps);
        root.addView(space(2));
        root.addView(button("Добавить упражнение", BLUE, v -> {
            if (empty(sets)) return;
            JSONObject item = new JSONObject();
            put(item, "zone", zone);
            put(item, "exercise", selected(exercise));
            put(item, "sets", parseInt(text(sets), 1));
            put(item, "reps", parseInt(text(reps), 0));
            put(item, "done", false);
            dayArray("workouts").put(item);
            saveAnd(() -> showWorkouts());
        }));
        root.addView(infoCard("Как выбран список", "Сначала выбираешь зону: Верх или Низ. После этого упражнение выбирается из готового списка, чтобы не писать его вручную.", BLUE));
        addWorkoutList(root);
        setContentView(scroll(root));
    }

    private void addWorkoutList(LinearLayout root) {
        JSONArray items = dayArray("workouts");
        root.addView(subtitle("Упражнения"));
        if (items.length() == 0) {
            root.addView(emptyState("Пока упражнений нет"));
        }
        for (int i = 0; i < items.length(); i++) {
            JSONObject item = items.optJSONObject(i);
            if (item == null) continue;
            root.addView(workoutCard(item, i));
        }
    }

    private View workoutCard(JSONObject item, int index) {
        String zone = "upper".equals(item.optString("zone")) ? "Верх" : "Низ";
        String value = zone + " · " + item.optInt("sets", 1) + " подх. · " + item.optInt("reps", 0) + " повт.";
        LinearLayout card = editableCard(item.optString("exercise"), value, BLUE);
        CheckBox done = checkItem("Выполнено");
        done.setChecked(item.optBoolean("done"));
        done.setOnCheckedChangeListener((buttonView, isChecked) -> {
            JSONObject workout = dayArray("workouts").optJSONObject(index);
            if (workout != null) {
                put(workout, "done", isChecked);
                store.save(database);
                showWorkouts();
            }
        });
        card.addView(done);
        card.addView(editDeleteRow(v -> showEditWorkout(index), v -> {
            dayArray("workouts").remove(index);
            saveAnd(() -> showWorkouts());
        }));
        return card;
    }

    private void showEditWorkout(int index) {
        screen = "workout_edit";
        JSONObject item = dayArray("workouts").optJSONObject(index);
        if (item == null) {
            showWorkouts();
            return;
        }
        LinearLayout root = section("Тренировки", "Редактирование");
        Spinner zone = spinner(new String[]{"Верх", "Низ"});
        setSpinner(zone, "upper".equals(item.optString("zone")) ? "Верх" : "Низ");
        Spinner exercise = spinner("upper".equals(item.optString("zone")) ? UPPER_EXERCISES : LOWER_EXERCISES);
        setSpinner(exercise, item.optString("exercise"));
        EditText sets = input("Количество подходов");
        sets.setInputType(InputType.TYPE_CLASS_NUMBER);
        sets.setText(String.valueOf(item.optInt("sets", 1)));
        EditText reps = input("Повторы в подходе");
        reps.setInputType(InputType.TYPE_CLASS_NUMBER);
        reps.setText(String.valueOf(item.optInt("reps", 0)));
        CheckBox done = checkItem("Выполнено");
        done.setChecked(item.optBoolean("done"));
        root.addView(zone);
        root.addView(exercise);
        root.addView(sets);
        root.addView(reps);
        root.addView(done);
        root.addView(space(2));
        root.addView(button("Сохранить", BLUE, v -> {
            String selectedZone = selected(zone).equals("Верх") ? "upper" : "lower";
            put(item, "zone", selectedZone);
            put(item, "exercise", selected(exercise));
            put(item, "sets", parseInt(text(sets), 1));
            put(item, "reps", parseInt(text(reps), 0));
            put(item, "done", done.isChecked());
            saveAnd(() -> showWorkouts());
        }));
        root.addView(button("Удалить", RED, v -> {
            dayArray("workouts").remove(index);
            saveAnd(() -> showWorkouts());
        }));
        setContentView(scroll(root));
    }

    private void showMood() {
        screen = "mood";
        LinearLayout root = section("Эмоции", "Отметка состояния дня");
        int current = dayObject("mood").optInt("level", 0);
        root.addView(body("Выбери состояние дня"));

        LinearLayout moodRow = row();
        String[] labels = {"\uD83D\uDC80", "\uD83D\uDE08", "\uD83D\uDE11", "\uD83D\uDE0E", "\uD83D\uDC9C"};
        String[] moods = {"\u0427\u0435\u0440\u0435\u043f\u043e\u043a", "\u0414\u0435\u043c\u043e\u043d", "\u041e\u0437\u0430\u0434\u0430\u0447\u0435\u043d", "\u041a\u0440\u0443\u0442\u043e", "\u0422\u0435\u043f\u043b\u043e"};
        for (int i = 0; i < labels.length; i++) {
            int level = i + 1;
            TextView chip = moodChip(labels[i], current == level);
            chip.setOnClickListener(v -> {
                JSONObject mood = dayObject("mood");
                put(mood, "level", level);
                put(mood, "label", moods[level - 1]);
                put(mood, "custom", "");
                saveAnd(() -> showMood());
            });
            moodRow.addView(chip, new LinearLayout.LayoutParams(0, dp(58), 1));
        }
        root.addView(moodRow);
        root.addView(space(4));

        EditText custom = input("Одно слово рядом с эмоцией");
        custom.setMinLines(1);
        custom.setMaxLines(1);
        custom.setText(dayObject("mood").optString("custom", ""));
        EditText note = input("Описание");
        note.setMinLines(2);
        note.setMaxLines(3);
        note.setText(dayObject("mood").optString("note", ""));
        root.addView(custom);
        root.addView(note);
        root.addView(space(2));
        root.addView(button("Сохранить", CYAN, v -> {
            put(dayObject("mood"), "custom", firstWord(text(custom)));
            put(dayObject("mood"), "note", text(note));
            saveAnd(() -> showMood());
        }));
        if (current > 0 || !dayObject("mood").optString("custom", "").isEmpty() || !dayObject("mood").optString("note", "").isEmpty()) {
            LinearLayout saved = editableCard("Сводка", moodSummary(), CYAN);
            saved.addView(button("Удалить", RED, v -> {
                day().remove("mood");
                saveAnd(() -> showMood());
            }));
            root.addView(saved);
        }
        setContentView(scroll(root));
    }

    private void showFinance() {
        screen = "finance";
        LinearLayout root = section("Финансы", "Доходы, расходы, итог дня");
        root.addView(infoCard("Итог", financeSummary(), financeIsPositive() ? GREEN : RED));
        EditText amount = input("Сумма");
        amount.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL | InputType.TYPE_NUMBER_FLAG_SIGNED);
        EditText note = input("Описание");
        root.addView(amount);
        root.addView(note);
        LinearLayout actionRow = row();
        actionRow.addView(button("\u0414\u043e\u0445\u043e\u0434", INCOME, v -> addFinance(amount, note, "income")), actionParams(true));
        actionRow.addView(button("\u0420\u0430\u0441\u0445\u043e\u0434", EXPENSE, v -> addFinance(amount, note, "expense")), actionParams(false));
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
            root.addView(financeCard(item, i));
        }
    }

    private View financeCard(JSONObject item, int index) {
        boolean income = "income".equals(item.optString("type"));
        String title = (income ? "↗ Доход " : "↘ Расход ") + formatMoney(item.optDouble("amount"));
        LinearLayout card = editableCard(title, item.optString("note"), income ? GREEN : RED);
        card.addView(editDeleteRow(v -> showEditFinance(index), v -> {
            dayArray("finance").remove(index);
            saveAnd(() -> showFinance());
        }));
        return card;
    }

    private void showEditFinance(int index) {
        screen = "finance_edit";
        JSONObject item = dayArray("finance").optJSONObject(index);
        if (item == null) {
            showFinance();
            return;
        }
        LinearLayout root = section("Финансы", "Редактирование");
        Spinner type = spinner(new String[]{"Доход", "Расход"});
        setSpinner(type, "income".equals(item.optString("type")) ? "Доход" : "Расход");
        EditText amount = input("Сумма");
        amount.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL | InputType.TYPE_NUMBER_FLAG_SIGNED);
        amount.setText(formatMoney(item.optDouble("amount")));
        EditText note = input("Описание");
        note.setText(item.optString("note"));
        root.addView(type);
        root.addView(amount);
        root.addView(note);
        root.addView(button("Сохранить", GREEN, v -> {
            if (empty(amount)) return;
            put(item, "type", selected(type).equals("Доход") ? "income" : "expense");
            put(item, "amount", parseAmount(text(amount)));
            put(item, "note", text(note));
            saveAnd(() -> showFinance());
        }));
        root.addView(button("Удалить", RED, v -> {
            dayArray("finance").remove(index);
            saveAnd(() -> showFinance());
        }));
        setContentView(scroll(root));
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
        root.addView(infoCard("Финансы", financeSummary(date), financeIsPositive(date) ? GREEN : RED));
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
        heading.setTextSize(title.equals(todayLabel) ? 34 : 30);
        heading.setTypeface(Typeface.create("sans-serif-condensed", Typeface.BOLD));
        heading.setIncludeFontPadding(false);
        root.addView(heading);
        if (!overline.isEmpty()) {
            root.addView(space(14));
        }
        return root;
    }

    private LinearLayout section(String title, String overline) {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(14), dp(18), dp(14), dp(24));
        root.setBackgroundColor(BG);

        LinearLayout header = row();
        TextView back = new TextView(this);
        back.setText("←");
        back.setTextColor(TEXT);
        back.setTextSize(30);
        back.setGravity(Gravity.CENTER);
        back.setOnClickListener(v -> showHome());
        header.addView(back, new LinearLayout.LayoutParams(dp(44), dp(46)));

        LinearLayout titleBox = new LinearLayout(this);
        titleBox.setOrientation(LinearLayout.VERTICAL);
        titleBox.setGravity(Gravity.CENTER);
        TextView small = new TextView(this);
        small.setText(overline);
        small.setTextColor(MUTED);
        small.setTextSize(11);
        small.setGravity(Gravity.CENTER);
        small.setAllCaps(true);
        TextView heading = new TextView(this);
        heading.setText(title);
        heading.setTextColor(TEXT);
        heading.setTextSize(26);
        heading.setGravity(Gravity.CENTER);
        heading.setTypeface(Typeface.create("sans-serif-condensed", Typeface.BOLD));
        heading.setIncludeFontPadding(false);
        titleBox.addView(small);
        titleBox.addView(heading);
        header.addView(titleBox, new LinearLayout.LayoutParams(0, dp(48), 1));
        header.addView(new Space(this), new LinearLayout.LayoutParams(dp(44), dp(46)));

        root.addView(header);
        root.addView(space(12));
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
        strip.addView(body("Локально · без интернета · " + taskSummary() + " · " + workoutSummary()));
        return strip;
    }

    private View miniStatsRow() {
        LinearLayout stats = row();
        stats.addView(pill(taskCategorySummary(), PURPLE), new LinearLayout.LayoutParams(0, dp(38), 1));
        stats.addView(pill(moodSummaryShort(), CYAN), new LinearLayout.LayoutParams(0, dp(38), 1));
        stats.addView(pill(financeSummaryShort(), financeIsPositive() ? GREEN : RED), new LinearLayout.LayoutParams(0, dp(38), 1));
        return stats;
    }

    private View homeTile(String icon, String title, String value, int accent, boolean showProgress, int done, int total, String status, View.OnClickListener listener) {
        LinearLayout tile = new LinearLayout(this);
        tile.setOrientation(LinearLayout.VERTICAL);
        tile.setGravity(Gravity.TOP);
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
        tile.addView(iconView, new LinearLayout.LayoutParams(-1, dp(38)));

        TextView titleView = new TextView(this);
        titleView.setText(title);
        titleView.setTextColor(TEXT);
        titleView.setTextSize(20);
        titleView.setTypeface(Typeface.create("sans-serif-condensed", Typeface.BOLD));
        titleView.setIncludeFontPadding(false);
        tile.addView(titleView, new LinearLayout.LayoutParams(-1, dp(28)));

        TextView valueView = body(value);
        if (value.startsWith("↗")) {
            valueView.setTextColor(INCOME);
        } else if (value.startsWith("↘")) {
            valueView.setTextColor(EXPENSE);
        }
        valueView.setMaxLines(1);
        tile.addView(valueView, new LinearLayout.LayoutParams(-1, dp(34)));
        if (showProgress) {
            tile.addView(miniBar(done, total, accent));
        } else if (!status.isEmpty()) {
            tile.addView(statusEmoji(status, accent));
        }
        return tile;
    }

    private LinearLayout.LayoutParams tileParams(boolean left) {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(0, dp(150), 1);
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
        card.addView(body(done + "/" + total + " подходов"));
        card.addView(miniBar(done, Math.max(total, 1), accent));
        setMargins(card, 0, dp(4), 0, dp(10));
        return card;
    }

    private View miniBar(int done, int total, int accent) {
        LinearLayout outer = new LinearLayout(this);
        outer.setOrientation(LinearLayout.HORIZONTAL);
        outer.setBackground(rounded(Color.rgb(25, 34, 45), dp(2)));
        int safeTotal = Math.max(total, 1);
        int safeDone = Math.max(0, Math.min(done, safeTotal));

        TextView fill = new TextView(this);
        fill.setBackground(rounded(accent, dp(2)));
        TextView rest = new TextView(this);
        outer.addView(fill, new LinearLayout.LayoutParams(0, dp(5), safeDone));
        outer.addView(rest, new LinearLayout.LayoutParams(0, dp(5), safeTotal - safeDone));
        return outer;
    }

    private View statusEmoji(String value, int accent) {
        TextView status = new TextView(this);
        status.setText(value);
        status.setTextColor("\u2197".contentEquals(value) ? INCOME : ("\u2198".contentEquals(value) ? EXPENSE : accent));
        status.setTextSize(20);
        status.setTypeface(Typeface.DEFAULT_BOLD);
        status.setGravity(Gravity.START);
        status.setPadding(0, dp(2), 0, 0);
        return status;
    }

    private View infoCard(String title, String value) {
        return infoCard(title, value, LINE, null);
    }

    private View infoCard(String title, String value, int accent) {
        return infoCard(title, value, accent, null);
    }

    private View infoCard(String title, String value, int accent, View.OnClickListener listener) {
        LinearLayout card = editableCard(title, value, accent);
        if (listener != null) {
            card.setClickable(true);
            card.setOnClickListener(listener);
        }
        return card;
    }

    private LinearLayout editableCard(String title, String value, int accent) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(14), dp(12), dp(14), dp(12));
        card.setBackground(panelBg(PANEL, accent, RADIUS));
        card.addView(subtitle(title));
        card.addView(body(value == null || value.isEmpty() ? "Без описания" : value));
        setMargins(card, 0, dp(5), 0, dp(7));
        return card;
    }

    private View editDeleteRow(View.OnClickListener edit, View.OnClickListener delete) {
        LinearLayout actions = row();
        actions.addView(button("Изменить", PANEL_2, edit), actionParams(true));
        actions.addView(button("Удалить", RED, delete), actionParams(false));
        return actions;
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
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, dp(50));
        params.setMargins(0, dp(5), 0, dp(8));
        button.setLayoutParams(params);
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

    private TextView pill(String text, int accent) {
        TextView pill = new TextView(this);
        pill.setText(text);
        pill.setTextColor(TEXT);
        pill.setTextSize(11);
        pill.setGravity(Gravity.CENTER);
        pill.setSingleLine(true);
        pill.setBackground(panelBg(SURFACE, accent, RADIUS));
        return pill;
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
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, dp(50));
        params.setMargins(0, dp(5), 0, dp(8));
        input.setLayoutParams(params);
        return input;
    }

    private Spinner spinner(String[] values) {
        Spinner spinner = new Spinner(this);
        ArrayAdapter<String> adapter = new ArrayAdapter<>(this, android.R.layout.simple_spinner_item, values);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spinner.setAdapter(adapter);
        spinner.setBackground(panelBg(PANEL_2, LINE, RADIUS));
        spinner.setPadding(dp(8), dp(8), dp(8), dp(8));
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, dp(50));
        params.setMargins(0, dp(5), 0, dp(8));
        spinner.setLayoutParams(params);
        return spinner;
    }

    private void setSpinner(Spinner spinner, String value) {
        for (int i = 0; i < spinner.getCount(); i++) {
            if (String.valueOf(spinner.getItemAtPosition(i)).equals(value)) {
                spinner.setSelection(i);
                return;
            }
        }
    }

    private String selected(Spinner spinner) {
        Object item = spinner.getSelectedItem();
        return item == null ? "" : String.valueOf(item);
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

    private String taskCategorySummary() {
        JSONArray tasks = dayArray("tasks");
        int urgent = 0;
        int later = 0;
        int skip = 0;
        for (int i = 0; i < tasks.length(); i++) {
            JSONObject task = tasks.optJSONObject(i);
            if (task == null) continue;
            String type = task.optString("type");
            if ("Срочно".equals(type)) urgent++;
            else if ("Отложить".equals(type)) later++;
            else skip++;
        }
        return "\u26A1 " + urgent + "  \u23F3 " + later + "  \uD83D\uDCA4 " + skip;
    }

    private String taskEmoji(String type) {
        if ("Срочно".equals(type)) return "🔴";
        if ("Отложить".equals(type)) return "⚪";
        return "⚫";
    }

    private String workoutSummary() {
        return workoutSummary(today);
    }

    private String workoutSummary(String date) {
        JSONArray items = day(date).optJSONArray("workouts");
        int total = items == null ? 0 : items.length();
        int done = items == null ? 0 : completed(items);
        int goal = date.equals(today) ? workoutGoal() : Math.max(total, 1);
        return done + "/" + goal + " подходов · " + total + " упр.";
    }

    private int workoutGoal() {
        return Math.max(1, dayObject("workoutMeta").optInt("goal", 8));
    }

    private String moodSummary() {
        return moodSummary(today);
    }

    private String moodSummary(String date) {
        JSONObject mood = day(date).optJSONObject("mood");
        if (mood == null || mood.optInt("level", 0) == 0) return "Настроение не выбрано";
        String custom = mood.optString("custom", "");
        String label = custom.isEmpty() ? mood.optString("label") : custom;
        return moodEmoji(mood.optInt("level")) + " " + label;
    }

    private String moodSummaryShort() {
        JSONObject mood = dayObject("mood");
        if (mood.optInt("level", 0) == 0) return "🤔 Не выбрано";
        String custom = mood.optString("custom", "");
        return moodEmoji(mood.optInt("level")) + " " + (custom.isEmpty() ? mood.optString("label") : custom);
    }

    private String moodLabelShort() {
        JSONObject mood = dayObject("mood");
        if (mood.optInt("level", 0) == 0) return "Не выбрано";
        String custom = mood.optString("custom", "");
        return custom.isEmpty() ? mood.optString("label") : custom;
    }

    private String moodInlineStatus() {
        JSONObject mood = dayObject("mood");
        if (mood.optInt("level", 0) == 0) return "🤔 Не выбрано";
        return moodEmoji(mood.optInt("level")) + " " + moodLabelShort();
    }

    private String moodEmoji(int level) {
        switch (level) {
            case 1: return "\uD83D\uDC80";
            case 2: return "\uD83D\uDE08";
            case 3: return "\uD83D\uDE11";
            case 4: return "\uD83D\uDE0E";
            case 5: return "\uD83D\uDC9C";
            default: return "🤔";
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
        if (totals[0] >= totals[1]) {
            return "↗ " + formatMoney(totals[0]) + " доход";
        }
        return "↘ " + formatMoney(totals[1]) + " расход";
    }

    private String financeAmountShort() {
        double[] totals = financeTotals(today);
        if (totals[0] >= totals[1]) {
            return "+" + formatMoney(totals[0]);
        }
        return "-" + formatMoney(totals[1]);
    }

    private String financeInlineStatus() {
        return (financeIsPositive() ? "↗ " : "↘ ") + financeAmountShort();
    }

    private boolean financeIsPositive() {
        return financeIsPositive(today);
    }

    private boolean financeIsPositive(String date) {
        double[] totals = financeTotals(date);
        return totals[0] >= totals[1];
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
            if (item != null && item.optBoolean("done")) {
                done += Math.max(1, item.optInt("sets", 1));
            }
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

    private String firstWord(String value) {
        String cleaned = value.trim();
        if (cleaned.isEmpty()) return "";
        String[] parts = cleaned.split("\\s+");
        return parts.length == 0 ? "" : parts[0];
    }

    private double parseAmount(String value) {
        try {
            return Double.parseDouble(value.replace(",", "."));
        } catch (NumberFormatException ex) {
            return 0;
        }
    }

    private int parseInt(String value, int fallback) {
        try {
            return Integer.parseInt(value.trim());
        } catch (Exception ex) {
            return fallback;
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

    private String displayDate(Date date) {
        String[] months = {"Январь", "Февраль", "Март", "Апрель", "Май", "Июнь", "Июль", "Август", "Сентябрь", "Октябрь", "Ноябрь", "Декабрь"};
        Calendar calendar = Calendar.getInstance();
        calendar.setTime(date);
        return months[calendar.get(Calendar.MONTH)] + " " + String.format(Locale.US, "%02d", calendar.get(Calendar.DAY_OF_MONTH));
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
