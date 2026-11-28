package com.example.myschool;

import android.app.TimePickerDialog;
import android.graphics.Rect;
import android.graphics.Typeface;
import android.os.Handler;
import android.os.Looper;
import android.os.Bundle;
import android.text.InputType;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.AppCompatImageButton;

import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;

import java.text.ParsePosition;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

public class SchoolTimeSetupActivity extends AppCompatActivity {

    private AppCompatImageButton btnBack;
    private EditText etStartTime, etEndTime, etPeriodMinutes;
    private Spinner spinnerBreakCount, spinnerSaturdayMode;
    private EditText etSaturdayEndTime, etMonthEndEndTime;
    private CheckBox cbMonthEndHalfDay;
    private LinearLayout breakContainer;
    private Button btnSave;

    private FirebaseFirestore db;
    private String staffId = "";
    private String schoolId = "";

    private final List<BreakRow> breakRows = new ArrayList<>();

    // Breaks loaded from Firestore: {afterPeriod, minutes}
    private final List<int[]> savedBreaks = new ArrayList<>();

    private static final String[] BREAK_COUNTS = {"0", "1", "2", "3"};
    private static final String[] SATURDAY_MODES = {
            "Full Day", "Half Day", "Holiday"
    };

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_school_time_setup);

        db = FirebaseFirestore.getInstance();

        staffId = getIntent().getStringExtra("staffId");
        if (staffId == null) {
            staffId = "";
        }

        initializeViews();
        setupSpinners();
        setupClicks();
        loadTeacherSchool();
    }

    private void initializeViews() {
        btnBack = findViewById(R.id.btnSchoolTimeBack);
        etStartTime = findViewById(R.id.etSchoolStartTime);
        etEndTime = findViewById(R.id.etSchoolEndTime);
        etPeriodMinutes = findViewById(R.id.etPeriodMinutes);
        spinnerBreakCount = findViewById(R.id.spinnerBreakCount);
        spinnerSaturdayMode = findViewById(R.id.spinnerSaturdayMode);
        etSaturdayEndTime = findViewById(R.id.etSaturdayEndTime);
        etMonthEndEndTime = findViewById(R.id.etMonthEndEndTime);
        cbMonthEndHalfDay = findViewById(R.id.cbMonthEndHalfDay);
        breakContainer = findViewById(R.id.breakContainer);
        btnSave = findViewById(R.id.btnSaveSchoolTime);

        // Time fields open a picker; make them non-focusable so the
        // picker opens on the first tap (not the second).
        EditText[] timeFields = {
                etStartTime, etEndTime, etSaturdayEndTime, etMonthEndEndTime
        };

        for (EditText field : timeFields) {
            field.setInputType(InputType.TYPE_NULL);
            field.setFocusable(false);
            field.setClickable(true);
        }
    }

    private void setupSpinners() {
        ArrayAdapter<String> breakAdapter = new ArrayAdapter<>(
                this, android.R.layout.simple_spinner_item, BREAK_COUNTS);
        breakAdapter.setDropDownViewResource(
                android.R.layout.simple_spinner_dropdown_item);
        spinnerBreakCount.setAdapter(breakAdapter);

        ArrayAdapter<String> saturdayAdapter = new ArrayAdapter<>(
                this, android.R.layout.simple_spinner_item, SATURDAY_MODES);
        saturdayAdapter.setDropDownViewResource(
                android.R.layout.simple_spinner_dropdown_item);
        spinnerSaturdayMode.setAdapter(saturdayAdapter);

        spinnerBreakCount.setSelection(0);
        spinnerSaturdayMode.setSelection(0);

        spinnerBreakCount.setOnItemSelectedListener(
                new AdapterView.OnItemSelectedListener() {
                    @Override
                    public void onItemSelected(AdapterView<?> parent, View view,
                                               int position, long id) {
                        createBreakRows(Integer.parseInt(BREAK_COUNTS[position]));
                    }

                    @Override
                    public void onNothingSelected(AdapterView<?> parent) {
                    }
                });

        spinnerSaturdayMode.setOnItemSelectedListener(
                new AdapterView.OnItemSelectedListener() {
                    @Override
                    public void onItemSelected(AdapterView<?> parent, View view,
                                               int position, long id) {
                        String mode = SATURDAY_MODES[position];
                        etSaturdayEndTime.setEnabled(
                                "Half Day".equalsIgnoreCase(mode));
                    }

                    @Override
                    public void onNothingSelected(AdapterView<?> parent) {
                    }
                });
    }

    private void setupClicks() {
        btnBack.setOnClickListener(v -> finish());
        etStartTime.setOnClickListener(v -> showTimePicker(etStartTime));
        etEndTime.setOnClickListener(v -> showTimePicker(etEndTime));
        etSaturdayEndTime.setOnClickListener(
                v -> showTimePicker(etSaturdayEndTime));
        etMonthEndEndTime.setOnClickListener(
                v -> showTimePicker(etMonthEndEndTime));
        btnSave.setOnClickListener(v -> saveSettings());
    }

    private void loadTeacherSchool() {
        if (staffId.isEmpty()) {
            showToast("Teacher ID not found");
            return;
        }

        db.collection("staff").document(staffId).get()
                .addOnSuccessListener(doc -> {
                    if (!doc.exists()) {
                        showToast("Teacher profile not found");
                        return;
                    }

                    schoolId = safe(doc.getString("schoolId"));
                    if (schoolId.isEmpty()) {
                        showToast("School ID not found");
                        return;
                    }

                    loadExistingSettings();
                })
                .addOnFailureListener(e ->
                        showToast("Error loading teacher: " + e.getMessage()));
    }

    private void loadExistingSettings() {
        db.collection("schoolTimeSettings").document(schoolId).get()
                .addOnSuccessListener(doc -> {
                    if (!doc.exists()) {
                        return;
                    }

                    String start = safe(doc.getString("startTime"));
                    String end = safe(doc.getString("endTime"));

                    if (start.isEmpty()) {
                        start = safe(doc.getString("schoolStart"));
                    }
                    if (end.isEmpty()) {
                        end = safe(doc.getString("schoolEnd"));
                    }

                    if (!start.isEmpty()) {
                        etStartTime.setText(displayTime(start));
                    }
                    if (!end.isEmpty()) {
                        etEndTime.setText(displayTime(end));
                    }

                    etPeriodMinutes.setText(String.valueOf(
                            getInt(doc.get("periodMinutes"), 45)));

                    String saturday = safe(doc.getString("saturdayMode"));
                    if (!saturday.isEmpty()) {
                        setSpinnerValue(spinnerSaturdayMode, saturday);
                    }

                    String satEnd = safe(doc.getString("saturdayEndTime"));
                    if (!satEnd.isEmpty()) {
                        etSaturdayEndTime.setText(displayTime(satEnd));
                    }

                    Boolean monthHalf = doc.getBoolean("monthEndHalfDay");
                    cbMonthEndHalfDay.setChecked(Boolean.TRUE.equals(monthHalf));

                    String monthEnd = safe(doc.getString("monthEndEndTime"));
                    if (!monthEnd.isEmpty()) {
                        etMonthEndEndTime.setText(displayTime(monthEnd));
                    }

                    loadBreaks(doc);
                })
                .addOnFailureListener(e ->
                        showToast("Settings load failed: " + e.getMessage()));
    }

    // Stores the saved breaks, then builds the rows directly.
    // (No post() race with the spinner listener.)
    private void loadBreaks(DocumentSnapshot doc) {
        savedBreaks.clear();

        Object object = doc.get("breaks");

        if (object instanceof List) {
            for (Object item : (List<?>) object) {
                if (savedBreaks.size() >= 3) {
                    break;
                }
                if (!(item instanceof Map)) {
                    continue;
                }

                Map<?, ?> map = (Map<?, ?>) item;

                savedBreaks.add(new int[]{
                        getInt(map.get("afterPeriod"), savedBreaks.size() + 1),
                        getInt(map.get("minutes"), 15)
                });
            }
        }

        spinnerBreakCount.setSelection(savedBreaks.size());
        createBreakRows(savedBreaks.size());
    }

    // Rebuilds rows but keeps values the user already typed.
    private void createBreakRows(int count) {
        List<String[]> old = new ArrayList<>();

        for (BreakRow r : breakRows) {
            old.add(new String[]{
                    r.afterPeriod.getText().toString(),
                    r.minutes.getText().toString()
            });
        }

        breakContainer.removeAllViews();
        breakRows.clear();

        for (int i = 0; i < count; i++) {
            BreakRow row = new BreakRow();

            LinearLayout box = new LinearLayout(this);
            box.setOrientation(LinearLayout.HORIZONTAL);
            box.setPadding(dp(8), dp(6), dp(8), dp(6));

            TextView title = new TextView(this);
            title.setText("Break " + (i + 1));
            title.setTextSize(14);
            title.setTypeface(null, Typeface.BOLD);

            EditText after = new EditText(this);
            after.setHint("After Period");
            after.setInputType(InputType.TYPE_CLASS_NUMBER);

            EditText minutes = new EditText(this);
            minutes.setHint("Minutes");
            minutes.setInputType(InputType.TYPE_CLASS_NUMBER);

            if (i < old.size()) {
                after.setText(old.get(i)[0]);
                minutes.setText(old.get(i)[1]);
            } else if (i < savedBreaks.size()) {
                after.setText(String.valueOf(savedBreaks.get(i)[0]));
                minutes.setText(String.valueOf(savedBreaks.get(i)[1]));
            }

            LinearLayout.LayoutParams p1 = new LinearLayout.LayoutParams(
                    0, dp(52), 1.0f);
            p1.setMargins(0, 0, dp(6), 0);

            LinearLayout.LayoutParams p2 = new LinearLayout.LayoutParams(
                    0, dp(52), 1.4f);
            p2.setMargins(0, 0, dp(6), 0);

            LinearLayout.LayoutParams p3 = new LinearLayout.LayoutParams(
                    0, dp(52), 1.0f);

            box.addView(title, p1);
            box.addView(after, p2);
            box.addView(minutes, p3);

            breakContainer.addView(box);

            row.afterPeriod = after;
            row.minutes = minutes;
            breakRows.add(row);
        }
    }

    // Shows the error on the field, shows a Toast (always visible),
    // and scrolls the field into view so the user can see what is wrong.
    private void fail(View field, String message) {
        if (field instanceof EditText) {
            ((EditText) field).setError(message);
        }
        showToast(message);
        field.requestRectangleOnScreen(
                new Rect(0, 0, field.getWidth(), field.getHeight()), true);
    }

    private void saveSettings() {
        if (schoolId.isEmpty()) {
            showToast("School ID not found. Please reopen this screen.");
            return;
        }

        String start = parseTime(etStartTime.getText().toString());
        String end = parseTime(etEndTime.getText().toString());

        if (start.isEmpty()) {
            fail(etStartTime, "Select valid start time");
            return;
        }

        if (end.isEmpty()) {
            fail(etEndTime, "Select valid end time");
            return;
        }

        int periodMinutes = getInt(
                etPeriodMinutes.getText().toString().trim(), 0);

        if (periodMinutes <= 0) {
            fail(etPeriodMinutes, "Enter valid period minutes");
            return;
        }

        if (!isEndAfterStart(start, end)) {
            fail(etEndTime, "School end time must be after start time");
            return;
        }

        List<Map<String, Object>> breaks = new ArrayList<>();
        Set<Integer> usedPeriods = new HashSet<>();

        for (int i = 0; i < breakRows.size(); i++) {
            EditText afterField = breakRows.get(i).afterPeriod;
            EditText minutesField = breakRows.get(i).minutes;

            String afterText = afterField.getText().toString().trim();
            String minutesText = minutesField.getText().toString().trim();

            if (afterText.isEmpty()) {
                fail(afterField, "Break " + (i + 1) + ": enter after period");
                return;
            }
            if (minutesText.isEmpty()) {
                fail(minutesField, "Break " + (i + 1) + ": enter minutes");
                return;
            }

            int after = getInt(afterText, 0);
            int minutes = getInt(minutesText, 0);

            if (after <= 0 || after > 20) {
                fail(afterField, "Break " + (i + 1) + ": period must be 1-20");
                return;
            }
            if (minutes <= 0) {
                fail(minutesField, "Break " + (i + 1) + ": enter valid minutes");
                return;
            }
            if (!usedPeriods.add(after)) {
                fail(afterField, "Break " + (i + 1) + ": duplicate period");
                return;
            }

            Map<String, Object> map = new HashMap<>();
            map.put("afterPeriod", after);
            map.put("minutes", minutes);
            breaks.add(map);
        }

        String saturdayMode = String.valueOf(
                spinnerSaturdayMode.getSelectedItem());
        boolean saturdayHalf = "Half Day".equalsIgnoreCase(saturdayMode);
        boolean monthHalf = cbMonthEndHalfDay.isChecked();

        String saturdayEnd = parseTime(
                etSaturdayEndTime.getText().toString());
        String monthEnd = parseTime(
                etMonthEndEndTime.getText().toString());

        // Saturday half day and month-end half day share ONE half-day time.
        // Fill whichever field is empty from the other one.
        if (saturdayHalf && saturdayEnd.isEmpty() && !monthEnd.isEmpty()) {
            saturdayEnd = monthEnd;
            etSaturdayEndTime.setText(displayTime(saturdayEnd));
        }

        if (monthHalf && monthEnd.isEmpty() && !saturdayEnd.isEmpty()) {
            monthEnd = saturdayEnd;
            etMonthEndEndTime.setText(displayTime(monthEnd));
        }

        if (saturdayHalf) {
            if (saturdayEnd.isEmpty()) {
                fail(etSaturdayEndTime, "Select half day end time");
                return;
            }
            if (!isEndAfterStart(start, saturdayEnd)) {
                fail(etSaturdayEndTime,
                        "Half day end must be after school start");
                return;
            }
        } else {
            saturdayEnd = "";
        }

        if (monthHalf) {
            if (monthEnd.isEmpty()) {
                fail(etMonthEndEndTime, "Select half day end time");
                return;
            }
            if (!isEndAfterStart(start, monthEnd)) {
                fail(etMonthEndEndTime,
                        "Half day end must be after school start");
                return;
            }
        } else {
            monthEnd = "";
        }

        Map<String, Object> data = new HashMap<>();
        data.put("schoolId", schoolId);
        data.put("startTime", start);
        data.put("endTime", end);
        data.put("periodMinutes", periodMinutes);
        data.put("breaks", breaks);
        data.put("saturdayMode", saturdayMode);
        data.put("saturdayEndTime", saturdayEnd);
        data.put("monthEndHalfDay", cbMonthEndHalfDay.isChecked());
        data.put("monthEndEndTime", monthEnd);
        data.put("updatedBy", staffId);
        data.put("updatedAt", FieldValue.serverTimestamp());

        btnSave.setEnabled(false);
        btnSave.setText("Saving...");

        // If Firestore never answers (no internet), do not stay stuck.
        final boolean[] finished = {false};

        new Handler(Looper.getMainLooper()).postDelayed(() -> {
            if (!finished[0]) {
                btnSave.setEnabled(true);
                btnSave.setText("Save");
                showToast("No response from server. Check internet and try again.");
            }
        }, 15000);

        db.collection("schoolTimeSettings")
                .document(schoolId)
                .set(data)
                .addOnSuccessListener(unused -> {
                    finished[0] = true;
                    btnSave.setEnabled(true);
                    btnSave.setText("Save");
                    showToast("School Time Saved Successfully");
                    finish();
                })
                .addOnFailureListener(e -> {
                    finished[0] = true;
                    btnSave.setEnabled(true);
                    btnSave.setText("Save");
                    showToast("Save failed: " + e.getMessage());
                });
    }

    private void showTimePicker(EditText target) {
        Calendar calendar = Calendar.getInstance();

        String current = parseTime(target.getText().toString());
        if (!current.isEmpty()) {
            String[] parts = current.split(":");
            calendar.set(Calendar.HOUR_OF_DAY, Integer.parseInt(parts[0]));
            calendar.set(Calendar.MINUTE, Integer.parseInt(parts[1]));
        }

        TimePickerDialog dialog = new TimePickerDialog(
                this,
                (view, hour, minute) -> {
                    String value = String.format(
                            Locale.US, "%02d:%02d", hour, minute);
                    target.setText(displayTime(value));
                },
                calendar.get(Calendar.HOUR_OF_DAY),
                calendar.get(Calendar.MINUTE),
                false
        );
        dialog.show();
    }

    // Accepts both 24-hour values (14:30) and 12-hour values (02:30 PM).
    // ParsePosition ensures the entire input is consumed, so AM/PM is not ignored.
    private String parseTime(String value) {
        if (value == null || value.trim().isEmpty()) {
            return "";
        }

        String inputValue = value.trim().toUpperCase(Locale.US);
        String[] formats = {"hh:mm a", "h:mm a", "HH:mm", "H:mm"};

        for (String format : formats) {
            try {
                SimpleDateFormat input =
                        new SimpleDateFormat(format, Locale.US);
                input.setLenient(false);

                ParsePosition position = new ParsePosition(0);
                Date date = input.parse(inputValue, position);

                if (date != null &&
                        position.getIndex() == inputValue.length()) {
                    return new SimpleDateFormat("HH:mm", Locale.US)
                            .format(date);
                }
            } catch (Exception ignored) {
            }
        }
        return "";
    }

    private String displayTime(String value) {
        String parsed = parseTime(value);
        if (parsed.isEmpty()) {
            return value;
        }

        try {
            SimpleDateFormat input =
                    new SimpleDateFormat("HH:mm", Locale.US);
            Date date = input.parse(parsed);

            return new SimpleDateFormat("hh:mm a", Locale.US)
                    .format(date);
        } catch (Exception e) {
            return value;
        }
    }

    private boolean isEndAfterStart(String start, String end) {
        try {
            String[] startParts = start.split(":");
            String[] endParts = end.split(":");

            int startMinutes = Integer.parseInt(startParts[0]) * 60
                    + Integer.parseInt(startParts[1]);
            int endMinutes = Integer.parseInt(endParts[0]) * 60
                    + Integer.parseInt(endParts[1]);

            return endMinutes > startMinutes;
        } catch (Exception e) {
            return false;
        }
    }

    private void setSpinnerValue(Spinner spinner, String value) {
        ArrayAdapter<?> adapter =
                (ArrayAdapter<?>) spinner.getAdapter();

        if (adapter == null) {
            return;
        }

        for (int i = 0; i < adapter.getCount(); i++) {
            if (String.valueOf(adapter.getItem(i))
                    .equalsIgnoreCase(value)) {
                spinner.setSelection(i);
                return;
            }
        }
    }

    private int getInt(Object value, int fallback) {
        if (value == null) {
            return fallback;
        }

        try {
            if (value instanceof Number) {
                return ((Number) value).intValue();
            }
            return Integer.parseInt(String.valueOf(value).trim());
        } catch (Exception e) {
            return fallback;
        }
    }

    private String safe(String value) {
        return value == null ? "" : value.trim();
    }

    private int dp(int value) {
        return (int) (value * getResources()
                .getDisplayMetrics().density);
    }

    private void showToast(String message) {
        Toast.makeText(this, message, Toast.LENGTH_LONG).show();
    }

    private static class BreakRow {
        EditText afterPeriod;
        EditText minutes;
    }
}