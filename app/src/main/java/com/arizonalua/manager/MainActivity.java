package com.arizonalua.manager;

import android.app.Activity;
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
    private TextView status;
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
        t.setPadding(dp(12), dp(8), dp(12), dp(8));
        return t;
    }
    private Button button(String label) {
        Button b = new Button(this); b.setText(label); return b;
    }
    private void buildUi() {
        root = new LinearLayout(this); root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(16), dp(18), dp(16), dp(12));
        root.setBackgroundColor(Color.rgb(15, 18, 25));
        TextView title = text("ARIZONA LUA", 24); title.setTypeface(null, Typeface.BOLD);
        root.addView(title);
        root.addView(text("Локальный менеджер Lua-скриптов", 14));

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

        status = text("Импортируй Lua-файл или проверь работу движка.", 13);
        root.addView(status);
        ScrollView scroll = new ScrollView(this);
        list = new LinearLayout(this); list.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(list);
        root.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));
        TextView note = text("Важно: приложение отдельно от Arizona Mobile. Оно не подключено к игровому клиенту.", 12);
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
            String name = "script_" + System.currentTimeMillis() + ".lua";
            String candidate = uri.getLastPathSegment();
            if (candidate != null && candidate.toLowerCase().endsWith(".lua")) {
                int slash = candidate.lastIndexOf('/');
                name = candidate.substring(slash + 1).replaceAll("[^A-Za-z0-9._-]", "_");
            }
            File out = new File(scriptsDir, name);
            try (FileOutputStream stream = new FileOutputStream(out)) {
                byte[] buffer = new byte[8192]; int n;
                while ((n = in.read(buffer)) > 0) stream.write(buffer, 0, n);
            }
            status.setText("Импортирован: " + name);
            refreshList();
        } catch (Exception e) {
            status.setText("Ошибка импорта: " + e.getClass().getSimpleName() + ": " + e.getMessage());
        }
    }

    private void refreshList() {
        list.removeAllViews();
        File[] files = scriptsDir.listFiles((d, n) -> n.toLowerCase().endsWith(".lua"));
        if (files == null || files.length == 0) {
            list.addView(text("Скриптов пока нет.", 15)); return;
        }
        ArrayList<File> sorted = new ArrayList<>();
        Collections.addAll(sorted, files);
        Collections.sort(sorted, (a,b) -> a.getName().compareToIgnoreCase(b.getName()));
        for (File f : sorted) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.VERTICAL);
            row.setPadding(0, dp(8), 0, dp(8));
            row.addView(text("📄 " + f.getName(), 16));
            LinearLayout actions = new LinearLayout(this);
            Button run = button("Запустить");
            run.setOnClickListener(v -> runScript(f));
            Button remove = button("Удалить");
            remove.setOnClickListener(v -> {
                if (f.delete()) { status.setText("Удалён: " + f.getName()); refreshList(); }
                else status.setText("Не удалось удалить файл.");
            });
            actions.addView(run, new LinearLayout.LayoutParams(0, -2, 1));
            actions.addView(remove, new LinearLayout.LayoutParams(0, -2, 1));
            row.addView(actions);
            list.addView(row);
            View line = new View(this); line.setBackgroundColor(Color.DKGRAY);
            list.addView(line, new LinearLayout.LayoutParams(-1, dp(1)));
        }
    }

    private void runScript(File file) {
        try {
            String source = new String(java.nio.file.Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8);
            runSource(source, file.getName());
        } catch (Exception e) {
            status.setText("Ошибка чтения: " + e.getClass().getSimpleName() + ": " + e.getMessage());
        }
    }

    private void runSource(String source, String chunkName) {
        try {
            Globals globals = JsePlatform.standardGlobals();
            // Keep scripts isolated from Java, filesystem and host-process access.
            globals.set("luajava", LuaValue.NIL);
            globals.set("io", LuaValue.NIL);
            globals.set("os", LuaValue.NIL);
            globals.set("package", LuaValue.NIL);
            globals.set("debug", LuaValue.NIL);
            globals.set("dofile", LuaValue.NIL);
            globals.set("loadfile", LuaValue.NIL);
            globals.set("print", new org.luaj.vm2.lib.OneArgFunction() {
                @Override public LuaValue call(LuaValue arg) {
                    status.post(() -> status.setText(arg.tojstring()));
                    return LuaValue.NONE;
                }
            });
            globals.load(new StringReader(source), chunkName).call();
            status.setText("Выполнено: " + chunkName);
        } catch (Throwable e) {
            String message = e.getMessage();
            status.setText("Ошибка Lua: " + e.getClass().getSimpleName() +
                    (message == null ? "" : ": " + message));
        }
    }
}
