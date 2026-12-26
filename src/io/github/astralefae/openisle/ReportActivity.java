package io.github.astralefae.openisle;
import android.content.*;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.text.*;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** Отчёт для тестеров: человек видит весь текст и сам решает, куда его отправить. */
public class ReportActivity extends Page {
    static final String[] WHAT = {"Остров не появился", "Стоит неровно или закрывает значки", "Уведомления видны дважды", "Проблема со звонком", "Остров пропадает сам", "Музыка или плеер", "Тормозит или греется", "Предложение, а не ошибка"};
    final List<CheckBox> boxes = new ArrayList<>(); EditText note; TextView full, show; String log = "", text = "";
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b); page(24);
        text(box, "Отчёт о проблеме", 28, 0xFFFFFFFF, true); text(box, "Сам отчёт никуда не уходит: у приложения нет доступа в интернет. Вы видите весь текст и сами выбираете, кому его отправить.", 14, 0xFF9AA0AE, false);
        LinearLayout c = card("Что случилось");
        for (String s : WHAT) { CheckBox k = new CheckBox(this); k.setText(s); k.setTextSize(16); k.setTextColor(0xFFFFFFFF); k.setMinHeight(px(48)); k.setButtonTintList(android.content.res.ColorStateList.valueOf(0xFF7CF5C4)); k.setOnCheckedChangeListener((v, on) -> fill()); c.addView(k, new LinearLayout.LayoutParams(-1, -2)); boxes.add(k); }
        note = new EditText(this); note.setHint("Опишите своими словами: что делали, что ждали, что увидели"); note.setContentDescription("Комментарий"); note.setTextSize(16); note.setTextColor(0xFFFFFFFF); note.setHintTextColor(0xFF9AA0AE); note.setMinLines(3); note.setGravity(Gravity.TOP); note.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        note.setFilters(new InputFilter[]{new InputFilter.LengthFilter(4000)}); GradientDrawable g = new GradientDrawable(); g.setColor(0xFF22252E); g.setCornerRadius(px(14)); note.setBackground(g); note.setPadding(px(14), px(12), px(14), px(12));
        note.addTextChangedListener(new TextWatcher() { public void beforeTextChanged(CharSequence s, int a, int b, int c) {} public void onTextChanged(CharSequence s, int a, int b, int c) {} public void afterTextChanged(Editable e) { fill(); } });
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2); p.topMargin = px(8); c.addView(note, p);
        c = card("Что попадёт в отчёт"); text(c, Report.HAS, 14, 0xFFD5D8E0, false);
        text(c, "Чего в нём нет", 13, 0xFF9AA0AE, true); text(c, Report.NOT, 14, 0xFFD5D8E0, false);
        show = link(c, () -> { boolean o = full.getVisibility() != View.VISIBLE; full.setVisibility(o ? View.VISIBLE : View.GONE); show.setText(o ? "Скрыть текст отчёта" : "Показать весь текст отчёта"); }); show.setText("Показать весь текст отчёта"); show.setTextColor(0xFF7CF5C4);
        full = text(c, "", 11, 0xFFB8BCC8, false); full.setTypeface(Typeface.MONOSPACE); full.setVisibility(View.GONE); full.setTextIsSelectable(true);
        c = card("Отправить"); button(c, "Поделиться файлом…", this::share); button(c, "Скопировать текст", () -> { copy(); toast("Отчёт скопирован"); });
        button(c, "Написать на GitHub", () -> { copy(); toast("Отчёт скопирован, вставьте его в описание"); try { startActivity(new Intent(Intent.ACTION_VIEW, android.net.Uri.parse("https://github.com/AstraLeFae/open-isle/issues/new?template=bug.md"))); } catch (ActivityNotFoundException e) { toast("Не нашлось браузера"); } });
        text(c, "Сообщения на GitHub и на форумах видны всем. Снимок экрана с островом тоже поможет, только проверьте, что на нём нет личного.", 14, 0xFFB8BCC8, false);
        c = card("Журнал"); Switch s = toggle(); s.setText("Вести журнал"); s.setTextSize(16); s.setTextColor(0xFFFFFFFF); s.setMinHeight(px(48)); s.setChecked(Journal.on()); s.setOnClickListener(v -> { Journal.set(this, s.isChecked()); load(); }); c.addView(s, new LinearLayout.LayoutParams(-1, -2));
        text(c, "Хранится только на телефоне, не дольше 7 дней. Если выключить, накопленные записи удалятся.", 14, 0xFFB8BCC8, false);
        TextView t = link(c, () -> { Journal.clear(); load(); toast("Журнал очищен"); }); t.setText("Очистить журнал"); t.setTextColor(0xFFFFB454);
    }
    @Override protected void onResume() { super.onResume(); load(); }
    void load() { log = Journal.read(); fill(); }
    /** Показанный текст и есть тот, что будет отправлен. */
    void fill() {
        if (full == null || note == null) return;
        List<String> l = new ArrayList<>(); for (CheckBox b : boxes) if (b.isChecked()) l.add(b.getText().toString());
        text = Report.build(this, l, note.getText().toString(), log); full.setText(text);
    }
    void toast(String s) { Toast.makeText(this, s, Toast.LENGTH_LONG).show(); }
    void copy() { getSystemService(android.content.ClipboardManager.class).setPrimaryClip(ClipData.newPlainText("Open Isle", text)); }
    void share() {
        try (OutputStream o = new FileOutputStream(ReportFile.file(this))) { o.write(text.getBytes(StandardCharsets.UTF_8)); } catch (IOException e) { toast("Не удалось сохранить отчёт"); return; }
        Intent i = new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_STREAM, ReportFile.uri(this)).putExtra(Intent.EXTRA_SUBJECT, "Open Isle: отчёт").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        i.setClipData(ClipData.newRawUri("", ReportFile.uri(this))); startActivity(Intent.createChooser(i, "Отправить отчёт"));
    }
    void button(LinearLayout l, String s, Runnable r) {
        TextView t = text(l, s, 16, 0xFF0B0C10, true); GradientDrawable g = new GradientDrawable(); g.setColor(0xFF7CF5C4); g.setCornerRadius(px(24)); t.setBackground(g); t.setGravity(Gravity.CENTER); t.setMinHeight(px(48)); t.setOnClickListener(v -> r.run());
        t.setAccessibilityDelegate(new View.AccessibilityDelegate() { @Override public void onInitializeAccessibilityNodeInfo(View h, android.view.accessibility.AccessibilityNodeInfo n) { super.onInitializeAccessibilityNodeInfo(h, n); n.setClassName("android.widget.Button"); } });
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2); p.topMargin = px(8); t.setLayoutParams(p);
    }
}
