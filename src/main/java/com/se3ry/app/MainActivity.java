package com.se3ry.app;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.text.InputType;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import java.util.Calendar;
import java.util.Locale;

public class MainActivity extends Activity {

    private static final String PREFS = "se3ry_discipline_prefs";
    private static final String KEY_STUDY_ENABLED = "study_enabled";
    private static final String KEY_STUDY_HOUR = "study_hour";
    private static final String KEY_STUDY_MINUTE = "study_minute";
    private static final String KEY_STUDY_LOCKED_NOW = "study_locked_now";
    private static final String KEY_PRAYER_ENABLED = "prayer_enabled";
    private static final String KEY_PRAYER_LOCKED_NOW = "prayer_locked_now";
    private static final String KEY_PRAYER_TIMES = "prayer_times";
    private static final String KEY_OATH_COUNT = "oath_count";

    private final Handler handler = new Handler(Looper.getMainLooper());
    private Runnable tickRunnable;

    private TextView statusBanner;
    private TextView clockText;
    private TextView studyTimeText;
    private TextView prayerTimesText;
    private TextView oathCountText;
    private Switch studySwitch;
    private Switch prayerSwitch;

    private boolean isLockDialogShowing = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        buildUi();
        startWatcher();
    }

    @Override
    protected void onResume() {
        super.onResume();
        refreshUi();
        checkLocksAndShowIfNeeded(false);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        handler.removeCallbacksAndMessages(null);
    }

    private int dp(int v) {
        return (int) (v * getResources().getDisplayMetrics().density);
    }

    private GradientDrawable box(int bg, int stroke, int radiusDp) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(bg);
        d.setCornerRadius(dp(radiusDp));
        if (stroke != Color.TRANSPARENT) {
            d.setStroke(dp(1), stroke);
        }
        return d;
    }

    private SharedPreferences prefs() {
        return getSharedPreferences(PREFS, MODE_PRIVATE);
    }

    private void buildUi() {
        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(Color.parseColor("#0B1120"));
        scroll.setLayoutParams(new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT
        ));

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(16), dp(22), dp(16), dp(28));
        scroll.addView(root);

        // Header
        TextView title = new TextView(this);
        title.setText("Se3ry • الانضباط");
        title.setTextColor(Color.WHITE);
        title.setTextSize(24f);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        root.addView(title);

        clockText = new TextView(this);
        clockText.setTextColor(Color.parseColor("#94A3B8"));
        clockText.setTextSize(13f);
        clockText.setPadding(0, dp(4), 0, dp(12));
        root.addView(clockText);

        // Status banner
        statusBanner = new TextView(this);
        statusBanner.setTextColor(Color.WHITE);
        statusBanner.setTextSize(14f);
        statusBanner.setTypeface(Typeface.DEFAULT_BOLD);
        statusBanner.setPadding(dp(14), dp(12), dp(14), dp(12));
        statusBanner.setBackground(box(Color.parseColor("#1E293B"), Color.parseColor("#38BDF8"), 12));
        root.addView(statusBanner);

        // Permission card
        LinearLayout permCard = createCard();
        TextView permTitle = cardTitle("صلاحية الظهور فوق التطبيقات");
        TextView permDesc = cardDesc("مطلوبة عشان القفل يظهر فوق أي تطبيق وقت المذاكرة أو الصلاة.");
        Button permBtn = actionButton("فتح إعدادات السماح", "#334155", "#FFFFFF");
        permBtn.setOnClickListener(v -> openOverlayPermission());
        permCard.addView(permTitle);
        permCard.addView(permDesc);
        permCard.addView(permBtn);
        root.addView(permCard);

        // Study Lock card
        LinearLayout studyCard = createCard();
        LinearLayout studyTop = new LinearLayout(this);
        studyTop.setOrientation(LinearLayout.HORIZONTAL);
        studyTop.setGravity(Gravity.CENTER_VERTICAL);

        TextView studyTitle = cardTitle("قفل المذاكرة التلقائي");
        studyTitle.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        studySwitch = new Switch(this);
        studySwitch.setChecked(prefs().getBoolean(KEY_STUDY_ENABLED, true));
        studySwitch.setOnCheckedChangeListener((b, checked) -> {
            prefs().edit().putBoolean(KEY_STUDY_ENABLED, checked).apply();
            refreshUi();
        });
        studyTop.addView(studyTitle);
        studyTop.addView(studySwitch);
        studyCard.addView(studyTop);

        studyTimeText = cardDesc("");
        studyCard.addView(studyTimeText);

        LinearLayout studyBtns = new LinearLayout(this);
        studyBtns.setOrientation(LinearLayout.HORIZONTAL);
        Button setTimeBtn = actionButton("تغيير وقت القفل", "#1D4ED8", "#FFFFFF");
        setTimeBtn.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        setTimeBtn.setOnClickListener(v -> showStudyTimeDialog());

        Button lockStudyNowBtn = actionButton("قفل المذاكرة الآن", "#991B1B", "#FECACA");
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        lp.setMarginStart(dp(8));
        lockStudyNowBtn.setLayoutParams(lp);
        lockStudyNowBtn.setOnClickListener(v -> {
            prefs().edit().putBoolean(KEY_STUDY_LOCKED_NOW, true).apply();
            checkLocksAndShowIfNeeded(true);
        });

        studyBtns.addView(setTimeBtn);
        studyBtns.addView(lockStudyNowBtn);
        studyCard.addView(studyBtns);
        root.addView(studyCard);

        // Prayer Lock card
        LinearLayout prayerCard = createCard();
        LinearLayout prayerTop = new LinearLayout(this);
        prayerTop.setOrientation(LinearLayout.HORIZONTAL);
        prayerTop.setGravity(Gravity.CENTER_VERTICAL);

        TextView prayerTitle = cardTitle("قفل مواعيد الصلاة");
        prayerTitle.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        prayerSwitch = new Switch(this);
        prayerSwitch.setChecked(prefs().getBoolean(KEY_PRAYER_ENABLED, true));
        prayerSwitch.setOnCheckedChangeListener((b, checked) -> {
            prefs().edit().putBoolean(KEY_PRAYER_ENABLED, checked).apply();
            refreshUi();
        });
        prayerTop.addView(prayerTitle);
        prayerTop.addView(prayerSwitch);
        prayerCard.addView(prayerTop);

        prayerTimesText = cardDesc("");
        prayerCard.addView(prayerTimesText);

        LinearLayout prayerBtns = new LinearLayout(this);
        prayerBtns.setOrientation(LinearLayout.HORIZONTAL);
        Button editPrayersBtn = actionButton("تعديل المواعيد", "#0F766E", "#FFFFFF");
        editPrayersBtn.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        editPrayersBtn.setOnClickListener(v -> showPrayerTimesDialog());

        Button lockPrayerNowBtn = actionButton("وضع الصلاة الآن", "#78350F", "#FDE68A");
        LinearLayout.LayoutParams plp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        plp.setMarginStart(dp(8));
        lockPrayerNowBtn.setLayoutParams(plp);
        lockPrayerNowBtn.setOnClickListener(v -> {
            prefs().edit().putBoolean(KEY_PRAYER_LOCKED_NOW, true).apply();
            checkLocksAndShowIfNeeded(true);
        });

        prayerBtns.addView(editPrayersBtn);
        prayerBtns.addView(lockPrayerNowBtn);
        prayerCard.addView(prayerBtns);
        root.addView(prayerCard);

        // Oath stats
        LinearLayout statsCard = createCard();
        oathCountText = cardTitle("عدد مرات الحلفان والالتزام: 0");
        TextView statsNote = cardDesc("فك القفل يتطلب إقراراً واضحاً وحلفاناً قبل فتح التطبيقات.");
        statsCard.addView(oathCountText);
        statsCard.addView(statsNote);
        root.addView(statsCard);

        setContentView(scroll);
    }

    private LinearLayout createCard() {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(16), dp(14), dp(16), dp(14));
        card.setBackground(box(Color.parseColor("#111827"), Color.parseColor("#1F2937"), 14));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        );
        lp.setTopMargin(dp(12));
        card.setLayoutParams(lp);
        return card;
    }

    private TextView cardTitle(String text) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextColor(Color.WHITE);
        tv.setTextSize(16f);
        tv.setTypeface(Typeface.DEFAULT_BOLD);
        return tv;
    }

    private TextView cardDesc(String text) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextColor(Color.parseColor("#94A3B8"));
        tv.setTextSize(13f);
        tv.setPadding(0, dp(6), 0, dp(10));
        return tv;
    }

    private Button actionButton(String text, String bgHex, String fgHex) {
        Button b = new Button(this);
        b.setText(text);
        b.setTextColor(Color.parseColor(fgHex));
        b.setTextSize(13f);
        b.setTypeface(Typeface.DEFAULT_BOLD);
        b.setBackground(box(Color.parseColor(bgHex), Color.TRANSPARENT, 10));
        b.setPadding(dp(12), dp(10), dp(12), dp(10));
        return b;
    }

    private void openOverlayPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            Intent intent = new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:" + getPackageName()));
            startActivity(intent);
        }
    }

    private boolean hasOverlayPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            return Settings.canDrawOverlays(this);
        }
        return true;
    }

    private void startWatcher() {
        tickRunnable = new Runnable() {
            @Override
            public void run() {
                refreshUi();
                checkLocksAndShowIfNeeded(false);
                handler.postDelayed(this, 15000);
            }
        };
        handler.post(tickRunnable);
    }

    private void refreshUi() {
        Calendar now = Calendar.getInstance();
        int h = now.get(Calendar.HOUR_OF_DAY);
        int m = now.get(Calendar.MINUTE);
        clockText.setText(String.format(Locale.ROOT, "الوقت الآن: %02d:%02d  |  الظهور فوق التطبيقات: %s",
                h, m, hasOverlayPermission() ? "مفعّل" : "غير مفعّل"));

        int studyH = prefs().getInt(KEY_STUDY_HOUR, 22);
        int studyM = prefs().getInt(KEY_STUDY_MINUTE, 0);
        studyTimeText.setText(String.format(Locale.ROOT, "الموعد التلقائي: %02d:%02d (يقفل التطبيقات ويطلب الحلفان بعد المذاكرة)", studyH, studyM));

        String prayers = prefs().getString(KEY_PRAYER_TIMES, "05:10,12:00,15:00,17:05,18:30");
        prayerTimesText.setText("المواعيد (فجر، ظهر، عصر، مغرب، عشاء): " + prayers);

        int oaths = prefs().getInt(KEY_OATH_COUNT, 0);
        oathCountText.setText("عدد مرات الحلفان والالتزام: " + oaths);

        boolean studyLocked = isStudyLockedNow(h, m);
        boolean prayerLocked = prefs().getBoolean(KEY_PRAYER_LOCKED_NOW, false);

        if (prayerLocked) {
            statusBanner.setText("وضع الصلاة مفعّل — لازم تحلف إنك صليت لفك القفل");
            statusBanner.setBackground(box(Color.parseColor("#451A03"), Color.parseColor("#F59E0B"), 12));
        } else if (studyLocked) {
            statusBanner.setText("وضع المذاكرة مفعّل — ذاكر ولما تخلص احلف لفك القفل");
            statusBanner.setBackground(box(Color.parseColor("#450A0A"), Color.parseColor("#EF4444"), 12));
        } else {
            statusBanner.setText("الحالة: التطبيقات مفتوحة (مراقبة المذاكرة والصلاة شغالة)");
            statusBanner.setBackground(box(Color.parseColor("#052E16"), Color.parseColor("#10B981"), 12));
        }
    }

    private boolean isStudyLockedNow(int hour, int minute) {
        if (prefs().getBoolean(KEY_STUDY_LOCKED_NOW, false)) return true;
        if (!prefs().getBoolean(KEY_STUDY_ENABLED, true)) return false;
        int targetH = prefs().getInt(KEY_STUDY_HOUR, 22);
        int targetM = prefs().getInt(KEY_STUDY_MINUTE, 0);
        int nowMins = hour * 60 + minute;
        int targetMins = targetH * 60 + targetM;
        return nowMins >= targetMins;
    }

    private void checkLocksAndShowIfNeeded(boolean force) {
        if (isLockDialogShowing) return;
        Calendar now = Calendar.getInstance();
        boolean prayerLocked = prefs().getBoolean(KEY_PRAYER_LOCKED_NOW, false);
        boolean studyLocked = isStudyLockedNow(now.get(Calendar.HOUR_OF_DAY), now.get(Calendar.MINUTE));

        if (prayerLocked) {
            showOathLockDialog("قفل الصلاة", "الصلاة أولاً — اكتب وأكّد الحلفان إنك صليت عشان تفتح التطبيقات.", true);
        } else if (studyLocked || force) {
            showOathLockDialog("قفل المذاكرة", "ذاكر ولما تخلص لازم تحلف إنك ذاكرت بجد قبل فك القفل.", false);
        }
    }

    private void showOathLockDialog(String title, String message, boolean isPrayer) {
        isLockDialogShowing = true;

        LinearLayout boxView = new LinearLayout(this);
        boxView.setOrientation(LinearLayout.VERTICAL);
        boxView.setPadding(dp(18), dp(12), dp(18), dp(6));

        TextView msg = new TextView(this);
        msg.setText(message);
        msg.setTextSize(14f);
        boxView.addView(msg);

        final CheckBox confirmBox = new CheckBox(this);
        confirmBox.setText(isPrayer ? "أحلف بالله أنني أديت الصلاة" : "أحلف بالله أنني ذاكرت وأنهيت المطلوب");
        confirmBox.setPadding(0, dp(10), 0, dp(8));
        boxView.addView(confirmBox);

        final EditText oathInput = new EditText(this);
        oathInput.setHint(isPrayer ? "اكتب: صليت" : "اكتب: ذاكرت");
        boxView.addView(oathInput);

        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle(title)
                .setView(boxView)
                .setCancelable(false)
                .setPositiveButton("تأكيد الحلفان وفك القفل", null)
                .setNegativeButton("رجوع للشاشة الرئيسية", (d, w) -> {
                    isLockDialogShowing = false;
                    Intent home = new Intent(Intent.ACTION_MAIN);
                    home.addCategory(Intent.CATEGORY_HOME);
                    startActivity(home);
                })
                .create();

        dialog.setOnShowListener(d -> {
            Button btn = dialog.getButton(AlertDialog.BUTTON_POSITIVE);
            btn.setOnClickListener(v -> {
                String expected = isPrayer ? "صليت" : "ذاكرت";
                String typed = oathInput.getText().toString().trim();
                if (!confirmBox.isChecked() || !typed.equals(expected)) {
                    Toast.makeText(this, "لازم تعلّم على الحلفان وتكتب (" + expected + ")", Toast.LENGTH_SHORT).show();
                    return;
                }

                SharedPreferences.Editor ed = prefs().edit();
                ed.putInt(KEY_OATH_COUNT, prefs().getInt(KEY_OATH_COUNT, 0) + 1);
                if (isPrayer) {
                    ed.putBoolean(KEY_PRAYER_LOCKED_NOW, false);
                } else {
                    ed.putBoolean(KEY_STUDY_LOCKED_NOW, false);
                    ed.putBoolean(KEY_STUDY_ENABLED, false);
                }
                ed.apply();

                studySwitch.setChecked(prefs().getBoolean(KEY_STUDY_ENABLED, false));
                isLockDialogShowing = false;
                dialog.dismiss();
                refreshUi();
                Toast.makeText(this, "تم فك القفل بعد الحلفان", Toast.LENGTH_SHORT).show();
            });
        });

        dialog.show();
    }

    private void showStudyTimeDialog() {
        LinearLayout form = new LinearLayout(this);
        form.setOrientation(LinearLayout.VERTICAL);
        form.setPadding(dp(18), dp(12), dp(18), dp(6));

        final EditText hourEt = new EditText(this);
        hourEt.setHint("الساعة (0 - 23) مثال: 22");
        hourEt.setInputType(InputType.TYPE_CLASS_NUMBER);
        hourEt.setText(String.valueOf(prefs().getInt(KEY_STUDY_HOUR, 22)));
        form.addView(hourEt);

        final EditText minEt = new EditText(this);
        minEt.setHint("الدقيقة (0 - 59) مثال: 0");
        minEt.setInputType(InputType.TYPE_CLASS_NUMBER);
        minEt.setText(String.valueOf(prefs().getInt(KEY_STUDY_MINUTE, 0)));
        form.addView(minEt);

        new AlertDialog.Builder(this)
                .setTitle("تحديد موعد قفل المذاكرة")
                .setView(form)
                .setPositiveButton("حفظ", (d, w) -> {
                    try {
                        int h = Integer.parseInt(hourEt.getText().toString().trim());
                        int m = Integer.parseInt(minEt.getText().toString().trim());
                        if (h < 0 || h > 23 || m < 0 || m > 59) throw new NumberFormatException();
                        prefs().edit()
                                .putInt(KEY_STUDY_HOUR, h)
                                .putInt(KEY_STUDY_MINUTE, m)
                                .putBoolean(KEY_STUDY_ENABLED, true)
                                .apply();
                        studySwitch.setChecked(true);
                        refreshUi();
                    } catch (NumberFormatException e) {
                        Toast.makeText(this, "اكتب ساعة ودقيقة صحيحة", Toast.LENGTH_SHORT).show();
                    }
                })
                .setNegativeButton("إلغاء", null)
                .show();
    }

    private void showPrayerTimesDialog() {
        final EditText et = new EditText(this);
        et.setText(prefs().getString(KEY_PRAYER_TIMES, "05:10,12:00,15:00,17:05,18:30"));
        et.setPadding(dp(16), dp(12), dp(16), dp(12));

        new AlertDialog.Builder(this)
                .setTitle("مواعيد الصلاة (مفصولة بفاصلة)")
                .setView(et)
                .setPositiveButton("حفظ", (d, w) -> {
                    prefs().edit().putString(KEY_PRAYER_TIMES, et.getText().toString().trim()).apply();
                    refreshUi();
                })
                .setNegativeButton("إلغاء", null)
                .show();
    }
}
