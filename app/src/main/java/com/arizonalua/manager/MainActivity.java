package com.arizonalua.manager;

import android.app.Activity;
import android.app.AlertDialog;
import android.os.Bundle;
import android.content.Intent;
import android.net.Uri;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.graphics.Typeface;
import android.graphics.Color;
import org.luaj.vm2.Globals;
import org.luaj.vm2.LuaValue;
import org.luaj.vm2.lib.jse.JsePlatform;
import java.io.File;
import java.io.InputStream;
import java.io.FileOutputStream;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;

public class MainActivity extends Activity {
    private static final int PICK_LUA = 41;
    private LinearLayout root, list;
    private TextView status, log, count;
    private File scriptsDir;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        scriptsDir = new File(getFilesDir(), "scripts");
        if (!scriptsDir.exists()) scriptsDir.mkdirs();
        buildUi();
        refreshList();
    }

    private int dp(float v) { return (int)(v * getResources().getDisplayMetrics().density + 0.5f); }
    private TextView text(String value, int size) {
        TextView t = new TextView(this);
        t.setText(value); t.setTextSize(size); t.setTextColor(Color.WHITE);
        t.setPadding(dp(10), dp(7), dp(10), dp(7));
        return t;
    }
    private Button button(String label) {
        Button b = new Button(this); b.setText(label); return b;
    }
    private void addLog(String line) {
        log.append(line + "\n");
        if (log.length() > 12000) log.setText(log.getText().subSequence(log.length() - 9000, log.length()));
    }
    private void buildUi() {
        root = new LinearLayout(this); root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(14), dp(12), dp(14), dp(10));
        root.setBackgroundColor(Color.rgb(15, 18, 25));
        TextView title = text("ARIZONA LUA", 23); title.setTypeface(null, Typeface.BOLD);
        root.addView(title);
        root.addView(text("Менеджер Lua-скриптов • локальный режим", 13));

        Button add = button("＋ Импортировать .lua");
        add.setOnClickListener(v -> {
            Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
            i.setType("*/*"); i.addCategory(Intent.CATEGORY_OPENABLE);
            startActivityForResult(i, PICK_LUA);
        });
        root.addView(add);

        Button test = button("Проверить Lua-движок");
        test.setOnClickListener(v -> runSource("print('Lua работает!')", "Встроенный тест"));
        root.addView(test);

        count = text("Скриптов: 0", 13);
        root.addView(count);
        status = text("Готово. Импортируй Lua-файл.", 13);
        root.addView(status);

        TextView listTitle = text("МОИ СКРИПТЫ", 16); listTitle.setTypeface(null, Typeface.BOLD);
        root.addView(listTitle);
        ScrollView scroll = new ScrollView(this);
        list = new LinearLayout(this); list.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(list);
        root.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));

        LinearLayout logHeader = new LinearLayout(this);
        logHeader.setOrientation(LinearLayout.HORIZONTAL);
        TextView logTitle = text("ЖУРНАЛ ВЫПОЛНЕНИЯ", 14); logTitle.setTypeface(null, Typeface.BOLD);
        logHeader.addView(logTitle, new LinearLayout.LayoutParams(0, -2, 1));
        Button clear = button("Очистить");
        clear.setOnClickListener(v -> log.setText(""));
        logHeader.addView(clear);
        root.addView(logHeader);
        ScrollView logScroll = new ScrollView(this);
        log = text("Журнал готов.\n", 12);
        log.setTextColor(Color.rgb(190, 210, 190));
        logScroll.addView(log);
        root.addView(logScroll, new LinearLayout.LayoutParams(-1, dp(105)));

        TextView note = text("Важно: приложение пока не подключено к игровому клиенту Arizona. Игровые API и функции модов здесь недоступны.", 11);
        note.setTextColor(Color.LTGRAY); root.addView(note);
        setContentView(root);
    }

    @Override protected void onActivityResult(int request, int result, Intent data) {
        super.onActivityResult(request, result, data);
        if (request != PICK_LUA || result != RESULT_OK || data == null) return;
        Uri uri = data.getData();
        if (uri == null) return;
        try (InputStream in = getContentResolver().openInputStream(uri)) {
            if (in == null) throw new IllegalStateException("Не удалось открыть файл");
            String candidate = uri.getLastPathSegment();
            String name = "script_" + System.currentTimeMillis() + ".lua";
            if (candidate != null) {
                int slash = candidate.lastIndexOf('/');
                candidate = candidate.substring(slash + 1);
                if (candidate.toLowerCase().endsWith(".lua")) name = candidate.replaceAll("[^A-Za-z0-9._-]", "_");
            }
            if (!name.toLowerCase().endsWith(".lua")) name += ".lua";
            File out = new File(scriptsDir, name);
            int suffix = 1;
            while (out.exists()) out = new File(scriptsDir, name.replace(".lua", "_" + suffix++ + ".lua"));
            try (FileOutputStream stream = new FileOutputStream(out)) {
                byte[] buffer = new byte[8192]; int n;
                while ((n = in.read(buffer)) > 0) stream.write(buffer, 0, n);
            }
            status.setText("Импортирован: " + out.getName());
            addLog("Импортирован файл: " + out.getName());
            refreshList();
        } catch (Exception e) {
            status.setText("Ошибка импорта: " + e.getClass().getSimpleName());
            addLog("ОШИБКА ИМПОРТА: " + e.toString());
        }
    }

    private void refreshList() {
        list.removeAllViews();
        File[] files = scriptsDir.listFiles((d, n) -> n.toLowerCase().endsWith(".lua"));
        int total = files == null ? 0 : files.length;
        count.setText("Скриптов: " + total);
        if (total == 0) { list.addView(text("Скриптов пока нет.", 14)); return; }
        ArrayList<File> sorted = new ArrayList<>();
        Collections.addAll(sorted, files);
        Collections.sort(sorted, (a,b) -> a.getName().compareToIgnoreCase(b.getName()));
        for (File f : sorted) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.VERTICAL);
            row.setPadding(0, dp(5), 0, dp(5));
            row.addView(text("📄 " + f.getName(), 14));
            LinearLayout actions = new LinearLayout(this);
            Button run = button("Запустить");
            run.setOnClickListener(v -> runScript(f));
            Button remove = button("Удалить");
            remove.setOnClickListener(v -> new AlertDialog.Builder(this)
                    .setTitle("Удалить скрипт?")
                    .setMessage(f.getName())
                    .setNegativeButton("Отмена", null)
                    .setPositiveButton("Удалить", (dialog, which) -> {
                        if (f.delete()) { status.setText("Удалён: " + f.getName()); addLog("Удалён: " + f.getName()); refreshList(); }
                        else { status.setText("Не удалось удалить файл."); addLog("Ошибка удаления: " + f.getName()); }
                    }).show());
            actions.addView(run, new LinearLayout.LayoutParams(0, -2, 1));
            actions.addView(remove, new LinearLayout.LayoutParams(0, -2, 1));
            row.addView(actions);
            Button check = button("Проверить совместимость");
            check.setOnClickListener(v -> analyzeScript(f));
            row.addView(check);
            list.addView(row);
            View line = new View(this); line.setBackgroundColor(Color.DKGRAY);
            list.addView(line, new LinearLayout.LayoutParams(-1, dp(1)));
        }
    }

    private void analyzeScript(File file) {
        try {
            String source = new String(java.nio.file.Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8);
            String lower = source.toLowerCase(java.util.Locale.ROOT);
            ArrayList<String> found = new ArrayList<>();
            String[] checks = {
                    "moonloader", "lib.moonloader", "samp.events", "sampfuncs",
                    "mimgui", "imgui", "ffi", "effil", "lua_thread",
                    "getworkingdirectory", "sampaddchatmessage", "monet_version"
            };
            for (String item : checks) {
                if (lower.contains(item.toLowerCase(java.util.Locale.ROOT))) found.add(item);
            }
            StringBuilder report = new StringBuilder();
            report.append("Файл: ").append(file.getName()).append("\n\n");
            if (found.isEmpty()) {
                report.append("Игровые API MoonLoader/SAMP не обнаружены по известным маркерам. Это не гарантирует совместимость.");
            } else {
                report.append("Обнаружены зависимости игрового окружения:\n");
                for (String item : found) report.append("• ").append(item).append("\n");
                report.append("\nЭтот файл рассчитан на игровую среду MoonLoader/Arizona, а не на отдельный LuaJ. ");
                report.append("В ArizonaLua эти API и библиотеки не предоставлены, поэтому скрипт не сможет выполнять игровые функции.");
            }
            report.append("\n\nРезультат: ");
            report.append(found.isEmpty() ? "нужна дополнительная проверка" : "НЕ СОВМЕСТИМ с текущим локальным режимом");
            new AlertDialog.Builder(this)
                    .setTitle("Анализ совместимости")
                    .setMessage(report.toString())
                    .setPositiveButton("Понятно", null)
                    .show();
            addLog("Проверка " + file.getName() + ": " +
                    (found.isEmpty() ? "игровые API не найдены" : "найдены зависимости: " + found.toString()));
        } catch (Exception e) {
            addLog("Ошибка анализа " + file.getName() + ": " + e.toString());
        }
    }

    private void runScript(File file) {
        try {
            byte[] bytes = java.nio.file.Files.readAllBytes(file.toPath());
            String source = new String(bytes, StandardCharsets.UTF_8);
            runSource(source, file.getName());
        } catch (Exception e) {
            status.setText("Ошибка чтения файла");
            addLog("ОШИБКА ЧТЕНИЯ " + file.getName() + ": " + e.toString());
        }
    }

    private void runSource(String source, String chunkName) {
        status.setText("Выполняется: " + chunkName);
        addLog("▶ Запуск: " + chunkName);
        try {
            Globals globals = JsePlatform.standardGlobals();
            globals.set("luajava", LuaValue.NIL);
            globals.set("io", LuaValue.NIL);
            globals.set("os", LuaValue.NIL);
            globals.set("package", LuaValue.NIL);
            globals.set("debug", LuaValue.NIL);
            globals.set("dofile", LuaValue.NIL);
            globals.set("loadfile", LuaValue.NIL);
            globals.set("print", new org.luaj.vm2.lib.OneArgFunction() {
                @Override public LuaValue call(LuaValue arg) {
                    String output = arg.tojstring();
                    runOnUiThread(() -> addLog(output));
                    return LuaValue.NONE;
                }
            });
            globals.load(new StringReader(source), chunkName).call();
            status.setText("Выполнено: " + chunkName);
            addLog("✓ Выполнено: " + chunkName);
        } catch (Throwable e) {
            String message = e.getMessage();
            status.setText("Ошибка Lua: " + e.getClass().getSimpleName());
            addLog("✕ ОШИБКА " + chunkName + ": " + e.getClass().getSimpleName() +
                    (message == null ? "" : " — " + message));
        }
    }
}