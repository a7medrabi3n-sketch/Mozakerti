package com.personal.mozakerti;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.app.DatePickerDialog;
import android.app.TimePickerDialog;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.content.res.Configuration;
import android.graphics.Insets;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.media.MediaPlayer;
import android.media.MediaRecorder;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.speech.RecognizerIntent;
import android.view.Gravity;
import android.view.View;
import android.view.WindowInsets;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import java.io.File;
import java.io.IOException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.Locale;

public class MainActivity extends Activity {

    private static final String PREFS = "mozakerti_prefs";
    private static final String KEY_DARK = "dark";
    private static final int REQ_NOTIFICATIONS = 4;
    private static final int REQ_SPEECH = 7;
    private static final int REQ_MIC = 8;

    private SharedPreferences prefs;
    private Palette pal;
    private Ui ui;
    private DB db;

    private LinearLayout list;
    private TextView counts;
    private TextView exactWarning;

    private MediaRecorder recorder;
    private String recordingPath;
    private AlertDialog recordingDialog;
    private MediaPlayer player;

    @Override
    protected void attachBaseContext(Context base) {
        // نجبر اتجاه الواجهة يكون من اليمين لليسار حتى لو لغة الهاتف إنجليزي
        Configuration config = new Configuration(base.getResources().getConfiguration());
        config.setLayoutDirection(Locale.forLanguageTag("ar"));
        super.attachBaseContext(base.createConfigurationContext(config));
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        prefs = getSharedPreferences(PREFS, MODE_PRIVATE);
        boolean dark = isDarkMode();
        setTheme(dark ? R.style.AppTheme_Dark : R.style.AppTheme_Light);
        super.onCreate(savedInstanceState);

        pal = Palette.of(dark);
        ui = new Ui(this, pal);
        db = DB.instance(this);
        Reminder.ensureChannel(this);

        applySystemBars();
        buildScreen();
        requestNotificationPermission();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (list != null) refresh();
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (recorder != null) stopRecording(true);
        releasePlayer();
    }

    // ---------- الثيم والنظام ----------

    private boolean isDarkMode() {
        if (prefs.contains(KEY_DARK)) return prefs.getBoolean(KEY_DARK, true);
        int mode = getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK;
        return mode == Configuration.UI_MODE_NIGHT_YES;
    }

    private void toggleTheme() {
        prefs.edit().putBoolean(KEY_DARK, !pal.dark).apply();
        recreate();
    }

    private void applySystemBars() {
        getWindow().setBackgroundDrawable(new ColorDrawable(pal.bg));
        getWindow().setStatusBarColor(pal.bg);
        getWindow().setNavigationBarColor(pal.bg);
        int flags = 0;
        if (!pal.dark) {
            flags |= View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
            if (Build.VERSION.SDK_INT >= 26) flags |= View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
        }
        getWindow().getDecorView().setSystemUiVisibility(flags);
    }

    private void requestNotificationPermission() {
        if (Build.VERSION.SDK_INT >= 33
                && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, REQ_NOTIFICATIONS);
        }
    }

    private void openExactAlarmSettings() {
        Intent i = new Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM);
        i.setData(Uri.parse("package:" + getPackageName()));
        try {
            startActivity(i);
        } catch (ActivityNotFoundException e) {
            Toast.makeText(this, "افتح إعدادات الهاتف واسمح بالتنبيهات الدقيقة لمذكرتي", Toast.LENGTH_LONG).show();
        }
    }

    // ---------- بناء الشاشة ----------

    private void buildScreen() {
        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(pal.bg);

        LinearLayout root = ui.column();
        root.setPadding(ui.dp(18), ui.dp(18), ui.dp(18), ui.dp(30));
        scroll.addView(root);

        // المسافة اللي تحت شريط الحالة وشريط التنقل (Android 15 بيرسم التطبيق من الحافة للحافة)
        scroll.setOnApplyWindowInsetsListener((v, insets) -> {
            int top;
            int bottom;
            if (Build.VERSION.SDK_INT >= 30) {
                Insets bars = insets.getInsets(WindowInsets.Type.systemBars());
                top = bars.top;
                bottom = bars.bottom;
            } else {
                top = insets.getSystemWindowInsetTop();
                bottom = insets.getSystemWindowInsetBottom();
            }
            root.setPadding(ui.dp(18), ui.dp(18) + top, ui.dp(18), ui.dp(30) + bottom);
            return insets;
        });

        // الهيدر
        LinearLayout header = ui.row();
        TextView logo = ui.text("✓", 25, pal.accent, true);
        logo.setGravity(Gravity.CENTER);
        logo.setBackground(ui.box(pal.logoBg, 16));
        header.addView(logo, new LinearLayout.LayoutParams(ui.dp(48), ui.dp(48)));

        LinearLayout brand = ui.column();
        brand.setPadding(ui.dp(12), 0, ui.dp(12), 0);
        brand.addView(ui.text("مذكرتي", 22, pal.text, true));
        brand.addView(ui.text("مساعدك الشخصي لتنظيم يومك", 12, pal.muted, false));
        header.addView(brand, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        TextView themeBtn = ui.text(pal.dark ? "☀" : "🌙", 18, pal.text, false);
        themeBtn.setGravity(Gravity.CENTER);
        themeBtn.setBackground(ui.box(pal.panel, 16));
        themeBtn.setOnClickListener(v -> toggleTheme());
        header.addView(themeBtn, new LinearLayout.LayoutParams(ui.dp(48), ui.dp(48)));
        root.addView(header);

        // الكارت الترحيبي والعدادات
        LinearLayout hero = ui.column();
        hero.setPadding(ui.dp(20), ui.dp(20), ui.dp(20), ui.dp(20));
        GradientDrawable grad = new GradientDrawable(
                GradientDrawable.Orientation.TL_BR, new int[]{pal.heroStart, pal.heroEnd});
        grad.setCornerRadius(ui.dp(23));
        hero.setBackground(grad);
        hero.addView(ui.text("أهلاً بيك 👋", 23, pal.text, true));
        TextView sub = ui.text("سجّل اللي وراك وسيب مذكرتي تفكّرك.", 14, pal.heroSub, false);
        sub.setPadding(0, ui.dp(8), 0, ui.dp(15));
        hero.addView(sub);
        counts = ui.text("", 14, pal.text, true);
        hero.addView(counts);
        LinearLayout.LayoutParams heroLp = new LinearLayout.LayoutParams(-1, -2);
        heroLp.topMargin = ui.dp(20);
        root.addView(hero, heroLp);

        // تحذير التنبيهات الدقيقة (بيظهر بس لو مش مسموحة)
        exactWarning = ui.text("⚠ التنبيهات الدقيقة مقفولة. اضغط هنا واسمح بيها عشان التذكيرات تنزل في وقتها.",
                13, pal.overdue, true);
        exactWarning.setPadding(ui.dp(14), ui.dp(12), ui.dp(14), ui.dp(12));
        exactWarning.setBackground(ui.box(pal.panel, 15));
        exactWarning.setOnClickListener(v -> openExactAlarmSettings());
        LinearLayout.LayoutParams warnLp = new LinearLayout.LayoutParams(-1, -2);
        warnLp.topMargin = ui.dp(14);
        root.addView(exactWarning, warnLp);

        // أزرار الإضافة
        LinearLayout actions = ui.row();
        actions.setPadding(0, ui.dp(16), 0, ui.dp(20));
        LinearLayout.LayoutParams primaryLp = new LinearLayout.LayoutParams(0, -2, 1f);
        LinearLayout.LayoutParams voiceLp = new LinearLayout.LayoutParams(0, -2, 1f);
        voiceLp.setMarginStart(ui.dp(8));
        actions.addView(ui.button("＋  مهمة جديدة", true, v -> openTaskDialog(null, null)), primaryLp);
        actions.addView(ui.button("🎙  إملاء صوتي", false, v -> startDictation()), voiceLp);
        root.addView(actions);

        // قايمة المهام
        LinearLayout section = ui.row();
        section.addView(ui.text("مهامك", 19, pal.text, true), new LinearLayout.LayoutParams(0, -2, 1f));
        section.addView(ui.text("تعمل بدون إنترنت", 11, pal.accent, false));
        root.addView(section);

        list = ui.column();
        LinearLayout.LayoutParams listLp = new LinearLayout.LayoutParams(-1, -2);
        listLp.topMargin = ui.dp(12);
        root.addView(list, listLp);

        // زر التسجيل الصوتي
        LinearLayout.LayoutParams recLp = new LinearLayout.LayoutParams(-1, -2);
        recLp.topMargin = ui.dp(16);
        root.addView(ui.button("●  تسجيل ملاحظة صوتية", false, v -> startRecording()), recLp);

        setContentView(scroll);
        refresh();
    }

    private void refresh() {
        list.removeAllViews();
        exactWarning.setVisibility(Reminder.canScheduleExact(this) ? View.GONE : View.VISIBLE);

        ArrayList<Task> tasks = db.all();
        int pending = 0;
        for (Task t : tasks) {
            if (!t.done) pending++;
        }
        counts.setText(pending + " مهام متبقية  •  " + (tasks.size() - pending) + " مكتملة");

        if (tasks.isEmpty()) {
            TextView empty = ui.text("🗒️\nلسه مفيش مهام\nاضغط «مهمة جديدة» وسجّل أول حاجة", 14, pal.muted, false);
            empty.setGravity(Gravity.CENTER);
            empty.setPadding(0, ui.dp(35), 0, ui.dp(35));
            empty.setBackground(ui.box(pal.panel, 18));
            list.addView(empty);
            return;
        }

        for (Task t : tasks) {
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
            lp.bottomMargin = ui.dp(9);
            list.addView(taskCard(t), lp);
        }
    }

    private View taskCard(final Task t) {
        LinearLayout card = ui.row();
        card.setPadding(ui.dp(10), ui.dp(12), ui.dp(10), ui.dp(12));
        card.setBackground(ui.box(pal.panel, 17));

        CheckBox cb = new CheckBox(this);
        cb.setButtonTintList(ColorStateList.valueOf(pal.accent));
        cb.setChecked(t.done);
        cb.setOnCheckedChangeListener((v, checked) -> {
            db.setDone(t.id, checked);
            if (checked) {
                Reminder.cancelAlarm(this, t.id);
                Reminder.dismiss(this, t.id);
            } else {
                Task fresh = db.find(t.id);
                if (fresh != null) Reminder.reschedule(this, fresh);
            }
            refresh();
        });
        card.addView(cb);

        LinearLayout info = ui.column();
        info.setOnClickListener(v -> openTaskDialog(t, null));
        card.addView(info, new LinearLayout.LayoutParams(0, -2, 1f));

        info.addView(ui.text(t.title, 15, t.done ? pal.muted : pal.text, true));
        if (t.note != null && !t.note.isEmpty()) {
            info.addView(ui.text(t.note, 12, pal.muted, false));
        }
        if (t.hasDue()) {
            boolean overdue = !t.done && t.due < System.currentTimeMillis();
            String label = "⏰ " + format(t.due) + (overdue ? "  •  فات الموعد" : "");
            info.addView(ui.text(label, 11, overdue ? pal.overdue : pal.accent, false));
        }
        if (t.hasAudio()) {
            LinearLayout.LayoutParams playLp = new LinearLayout.LayoutParams(-2, -2);
            playLp.topMargin = ui.dp(6);
            info.addView(ui.button("▶ تشغيل التسجيل", false, v -> playAudio(t.audio)), playLp);
        }

        TextView del = ui.text("✕", 18, pal.muted, true);
        del.setPadding(ui.dp(10), ui.dp(5), ui.dp(5), ui.dp(5));
        del.setOnClickListener(v -> confirmDelete(t));
        card.addView(del);

        return card;
    }

    // ---------- إضافة وتعديل المهام ----------

    private void openTaskDialog(final Task existing, String spoken) {
        LinearLayout form = ui.column();
        form.setPadding(ui.dp(8), ui.dp(8), ui.dp(8), 0);

        final EditText titleInput = input("هتعمل إيه؟");
        titleInput.setSingleLine(true);
        if (existing != null) {
            titleInput.setText(existing.title);
        } else if (spoken != null) {
            titleInput.setText(spoken);
        }
        form.addView(titleInput);

        final EditText noteInput = input("ملاحظات وتفاصيل (اختياري)");
        noteInput.setMinLines(2);
        if (existing != null && existing.note != null) noteInput.setText(existing.note);
        form.addView(noteInput);

        final long[] due = {existing != null ? existing.due : 0L};
        final TextView dateBtn = ui.button(dueLabel(due[0]), false, null);
        dateBtn.setOnClickListener(v -> pickDateTime(due, dateBtn));
        LinearLayout.LayoutParams dateLp = new LinearLayout.LayoutParams(-2, -2);
        dateLp.topMargin = ui.dp(8);
        form.addView(dateBtn, dateLp);

        TextView clearDate = ui.text("إزالة الموعد", 12, pal.muted, false);
        clearDate.setPadding(ui.dp(4), ui.dp(8), ui.dp(4), ui.dp(4));
        clearDate.setOnClickListener(v -> {
            due[0] = 0L;
            dateBtn.setText(dueLabel(0L));
        });
        form.addView(clearDate);

        final AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle(existing == null ? "مهمة جديدة" : "تعديل المهمة")
                .setView(form)
                .setNegativeButton("إلغاء", null)
                .setPositiveButton("حفظ", null)
                .create();

        dialog.setOnShowListener(d -> dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String title = titleInput.getText().toString().trim();
            if (title.isEmpty()) {
                titleInput.setError("اكتب عنوان المهمة");
                return;
            }
            long newDue = due[0];
            long oldDue = existing != null ? existing.due : 0L;
            if (newDue > 0 && newDue != oldDue && newDue <= System.currentTimeMillis()) {
                Toast.makeText(this, "الميعاد ده فات، اختار وقت تاني", Toast.LENGTH_SHORT).show();
                return;
            }

            String note = noteInput.getText().toString().trim();
            long id;
            if (existing == null) {
                id = db.add(title, note, newDue, null);
            } else {
                id = existing.id;
                db.update(id, title, note, newDue);
            }
            Task saved = db.find(id);
            if (saved != null) Reminder.reschedule(this, saved);
            dialog.dismiss();
            refresh();
        }));
        dialog.show();
    }

    private EditText input(String hint) {
        EditText e = new EditText(this);
        e.setHint(hint);
        e.setTextColor(pal.text);
        e.setHintTextColor(pal.muted);
        return e;
    }

    private String dueLabel(long due) {
        return due > 0 ? "⏰ " + format(due) : "＋ تحديد موعد وتذكير";
    }

    private void pickDateTime(final long[] due, final TextView label) {
        final Calendar base = Calendar.getInstance();
        if (due[0] > 0) base.setTimeInMillis(due[0]);

        new DatePickerDialog(this, (picker, year, month, day) -> {
            final Calendar picked = Calendar.getInstance();
            picked.set(year, month, day, base.get(Calendar.HOUR_OF_DAY), base.get(Calendar.MINUTE), 0);
            picked.set(Calendar.MILLISECOND, 0);

            new TimePickerDialog(this, (tp, hour, minute) -> {
                picked.set(Calendar.HOUR_OF_DAY, hour);
                picked.set(Calendar.MINUTE, minute);
                picked.set(Calendar.SECOND, 0);
                picked.set(Calendar.MILLISECOND, 0);
                due[0] = picked.getTimeInMillis();
                label.setText(dueLabel(due[0]));
            }, base.get(Calendar.HOUR_OF_DAY), base.get(Calendar.MINUTE), true).show();
        }, base.get(Calendar.YEAR), base.get(Calendar.MONTH), base.get(Calendar.DAY_OF_MONTH)).show();
    }

    private void confirmDelete(final Task t) {
        new AlertDialog.Builder(this)
                .setMessage("تحذف المهمة دي؟")
                .setNegativeButton("إلغاء", null)
                .setPositiveButton("حذف", (d, w) -> {
                    Reminder.cancelAlarm(this, t.id);
                    Reminder.dismiss(this, t.id);
                    if (t.hasAudio()) new File(t.audio).delete();
                    db.delete(t.id);
                    refresh();
                })
                .show();
    }

    // ---------- الإملاء الصوتي ----------

    private void startDictation() {
        Intent i = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
        i.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
        i.putExtra(RecognizerIntent.EXTRA_LANGUAGE, "ar-EG");
        i.putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true);
        i.putExtra(RecognizerIntent.EXTRA_PROMPT, "قول المهمة");
        try {
            startActivityForResult(i, REQ_SPEECH);
        } catch (ActivityNotFoundException e) {
            Toast.makeText(this, "خدمة الإملاء الصوتي غير متاحة على الهاتف", Toast.LENGTH_LONG).show();
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQ_SPEECH && resultCode == RESULT_OK && data != null) {
            ArrayList<String> results = data.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS);
            if (results != null && !results.isEmpty()) openTaskDialog(null, results.get(0));
        }
    }

    // ---------- التسجيل الصوتي ----------

    private void startRecording() {
        if (recorder != null) return;
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, REQ_MIC);
            return;
        }

        File file = new File(getFilesDir(), "voice_" + System.currentTimeMillis() + ".m4a");
        try {
            recorder = Build.VERSION.SDK_INT >= 31 ? new MediaRecorder(this) : new MediaRecorder();
            recorder.setAudioSource(MediaRecorder.AudioSource.MIC);
            recorder.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4);
            recorder.setAudioEncoder(MediaRecorder.AudioEncoder.AAC);
            recorder.setOutputFile(file.getAbsolutePath());
            recorder.prepare();
            recorder.start();
        } catch (IOException | RuntimeException e) {
            releaseRecorder();
            file.delete();
            Toast.makeText(this, "تعذر بدء التسجيل", Toast.LENGTH_SHORT).show();
            return;
        }

        recordingPath = file.getAbsolutePath();
        recordingDialog = new AlertDialog.Builder(this)
                .setTitle("التسجيل شغال 🎙")
                .setMessage("اضغط «إيقاف وحفظ» لما تخلص.")
                .setCancelable(false)
                .setPositiveButton("إيقاف وحفظ", (d, w) -> stopRecording(true))
                .setNegativeButton("إلغاء", (d, w) -> stopRecording(false))
                .show();
    }

    private void stopRecording(boolean save) {
        if (recorder == null) return;
        String path = recordingPath;
        boolean ok = true;
        try {
            recorder.stop();
        } catch (RuntimeException e) {
            ok = false; // التسجيل كان قصير أوي أو اتقطع
        }
        releaseRecorder();
        recordingPath = null;

        if (recordingDialog != null && recordingDialog.isShowing()) recordingDialog.dismiss();
        recordingDialog = null;

        if (save && ok && path != null) {
            db.add("تسجيل صوتي - " + format(System.currentTimeMillis()),
                    "ملاحظة صوتية محفوظة على الهاتف", 0, path);
            Toast.makeText(this, "تم حفظ التسجيل", Toast.LENGTH_SHORT).show();
        } else {
            if (path != null) new File(path).delete();
            if (save && !ok) Toast.makeText(this, "التسجيل كان قصير، جرّب تاني", Toast.LENGTH_SHORT).show();
        }
        refresh();
    }

    private void releaseRecorder() {
        if (recorder != null) {
            recorder.release();
            recorder = null;
        }
    }

    private void playAudio(String path) {
        releasePlayer();
        try {
            player = new MediaPlayer();
            player.setDataSource(path);
            player.setOnCompletionListener(mp -> releasePlayer());
            player.prepare();
            player.start();
        } catch (IOException | RuntimeException e) {
            releasePlayer();
            Toast.makeText(this, "تعذر تشغيل التسجيل", Toast.LENGTH_SHORT).show();
        }
    }

    private void releasePlayer() {
        if (player != null) {
            player.release();
            player = null;
        }
    }

    // ---------- أدوات مساعدة ----------

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQ_MIC) {
            if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                startRecording();
            } else {
                Toast.makeText(this, "محتاج إذن الميكروفون عشان التسجيل", Toast.LENGTH_LONG).show();
            }
        }
    }

    private String format(long millis) {
        return new SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault()).format(new Date(millis));
    }
}
