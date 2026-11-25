package com.example.myschool;

import android.os.Bundle;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

public class AdminTimetableActivity extends AppCompatActivity {

    private ImageButton btnBack;
    private Spinner spinnerClass, spinnerDivision, spinnerDay;
    private LinearLayout timetableContainer;

    private FirebaseFirestore db;
    private FirebaseAuth auth;
    private String schoolId = "";

    private final List<String> classList = new ArrayList<>();
    private final List<String> divisionList = new ArrayList<>();
    private final List<String> dayList = new ArrayList<>();

    private final List<String> allDays = Arrays.asList(
            "Monday", "Tuesday", "Wednesday",
            "Thursday", "Friday", "Saturday"
    );

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_admin_timetable);

        db = FirebaseFirestore.getInstance();
        auth = FirebaseAuth.getInstance();

        btnBack = findViewById(R.id.btnBack);
        spinnerClass = findViewById(R.id.spinnerAdminClass);
        spinnerDivision = findViewById(R.id.spinnerAdminDivision);
        spinnerDay = findViewById(R.id.spinnerAdminDay);
        timetableContainer = findViewById(R.id.adminTimetableContainer);

        btnBack.setOnClickListener(v -> finish());

        setupDays();
        setupSpinnerListeners();
        loadSchoolId();
    }

    private void loadSchoolId() {
        if (auth.getCurrentUser() == null) {
            Toast.makeText(this,
                    "Please login again.",
                    Toast.LENGTH_SHORT).show();
            return;
        }

        schoolId = auth.getCurrentUser().getUid();
        loadClassesAndDivisions();
    }

    private void setupDays() {
        dayList.clear();

        dayList.add("All Days");
        dayList.addAll(allDays);

        spinnerDay.setAdapter(new ArrayAdapter<>(
                this,
                android.R.layout.simple_spinner_dropdown_item,
                dayList
        ));
    }

    private void loadClassesAndDivisions() {

        db.collection("students")
                .whereEqualTo("schoolId", schoolId)
                .get()
                .addOnSuccessListener(snapshot -> {

                    Set<String> classes = new HashSet<>();
                    Set<String> divisions = new HashSet<>();

                    for (DocumentSnapshot doc : snapshot.getDocuments()) {

                        String status = safe(doc.getString("status"));

                        if ("Deleted".equalsIgnoreCase(status))
                            continue;

                        String className =
                                safe(doc.getString("className"));

                        String division =
                                safe(doc.getString("division"));

                        if (!className.isEmpty())
                            classes.add(className);

                        if (!division.isEmpty())
                            divisions.add(division);
                    }

                    classList.clear();
                    classList.add("All Classes");
                    classList.addAll(classes);
                    sortAfterFirst(classList);

                    divisionList.clear();
                    divisionList.add("All Divisions");
                    divisionList.addAll(divisions);
                    sortAfterFirst(divisionList);

                    spinnerClass.setAdapter(new ArrayAdapter<>(
                            this,
                            android.R.layout.simple_spinner_dropdown_item,
                            classList
                    ));

                    spinnerDivision.setAdapter(new ArrayAdapter<>(
                            this,
                            android.R.layout.simple_spinner_dropdown_item,
                            divisionList
                    ));

                    loadTimetable();
                })
                .addOnFailureListener(e ->
                        Toast.makeText(this,
                                "Unable to load classes: "
                                        + e.getMessage(),
                                Toast.LENGTH_LONG).show()
                );
    }

    private void setupSpinnerListeners() {

        spinnerClass.setOnItemSelectedListener(
                new SimpleItemListener() {
                    @Override
                    public void onItemSelected(int position) {
                        loadTimetable();
                    }
                });

        spinnerDivision.setOnItemSelectedListener(
                new SimpleItemListener() {
                    @Override
                    public void onItemSelected(int position) {
                        loadTimetable();
                    }
                });

        spinnerDay.setOnItemSelectedListener(
                new SimpleItemListener() {
                    @Override
                    public void onItemSelected(int position) {
                        loadTimetable();
                    }
                });
    }

    private void loadTimetable() {

        if (TextUtils.isEmpty(schoolId))
            return;

        timetableContainer.removeAllViews();
        addMessage("Loading timetable...");

        db.collection("timetables")
                .whereEqualTo("schoolId", schoolId)
                .get()
                .addOnSuccessListener(snapshot -> {

                    timetableContainer.removeAllViews();

                    String selectedClass = selected(spinnerClass);
                    String selectedDivision = selected(spinnerDivision);
                    String selectedDay = selected(spinnerDay);

                    List<DocumentSnapshot> rows =
                            new ArrayList<>();

                    Set<Integer> periodSet = new HashSet<>();

                    for (DocumentSnapshot doc :
                            snapshot.getDocuments()) {

                        String className =
                                safe(doc.getString("className"));

                        String division =
                                safe(doc.getString("division"));

                        String day =
                                safe(doc.getString("day"));

                        if (!"All Classes".equals(selectedClass)
                                && !same(className, selectedClass))
                            continue;

                        if (!"All Divisions".equals(selectedDivision)
                                && !same(division, selectedDivision))
                            continue;

                        if (!"All Days".equals(selectedDay)
                                && !same(day, selectedDay))
                            continue;

                        rows.add(doc);

                        int period = number(doc.get("periodNumber"));

                        if (period > 0 && period < 999)
                            periodSet.add(period);
                    }

                    if (rows.isEmpty()) {
                        addMessage(
                                "No timetable found for the selected filter."
                        );
                        return;
                    }

                    List<Integer> periods =
                            new ArrayList<>(periodSet);

                    Collections.sort(periods);

                    if (periods.isEmpty()) {
                        addMessage("Period information not available.");
                        return;
                    }

                    List<String> displayDays =
                            new ArrayList<>();

                    if ("All Days".equals(selectedDay)) {
                        displayDays.addAll(allDays);
                    } else {
                        displayDays.add(selectedDay);
                    }

                    Map<String,
                            Map<Integer, TimetableCanvasView.Cell>> grid =
                            new LinkedHashMap<>();

                    for (String day : displayDays) {
                        grid.put(day, new LinkedHashMap<>());
                    }

                    for (DocumentSnapshot doc : rows) {

                        String day =
                                canonicalDay(doc.getString("day"));

                        int period =
                                number(doc.get("periodNumber"));

                        if (!grid.containsKey(day) || period < 1)
                            continue;

                        String subject =
                                safe(doc.getString("subject"));

                        String teacher =
                                safe(doc.getString("teacherName"));

                        String start =
                                safe(doc.getString("startTime"));

                        String end =
                                safe(doc.getString("endTime"));

                        Boolean recessValue =
                                doc.getBoolean("recess");

                        boolean isRecess =
                                recessValue != null && recessValue;

                        String time = start;

                        if (!end.isEmpty()) {
                            time += (time.isEmpty() ? "" : " - ") + end;
                        }

                        if (isRecess) {
                            subject = "RECESS";
                            teacher = "";
                        }

                        TimetableCanvasView.Cell cell =
                                new TimetableCanvasView.Cell(
                                        subject.isEmpty() ? "—" : subject,
                                        teacher,
                                        time,
                                        isRecess
                                );

                        grid.get(day).put(period, cell);
                    }

                    TimetableCanvasView canvasView =
                            new TimetableCanvasView(this);

                    canvasView.setTimetable(
                            displayDays,
                            periods,
                            grid
                    );

                    timetableContainer.addView(canvasView);
                })
                .addOnFailureListener(e -> {

                    timetableContainer.removeAllViews();

                    addMessage("Unable to load timetable.");

                    Toast.makeText(this,
                            e.getMessage(),
                            Toast.LENGTH_LONG).show();
                });
    }

    private String canonicalDay(String day) {

        for (String value : allDays) {
            if (same(value, day))
                return value;
        }

        return safe(day);
    }

    private void addMessage(String message) {

        TextView tv = new TextView(this);

        tv.setText(message);
        tv.setTextSize(14);
        tv.setTextColor(0xFF777777);
        tv.setGravity(Gravity.CENTER);
        tv.setPadding(16, 40, 16, 40);

        timetableContainer.addView(tv);
    }

    private String selected(Spinner spinner) {

        Object item = spinner.getSelectedItem();

        return item == null ? "" : String.valueOf(item);
    }

    private boolean same(String a, String b) {

        return normalize(a).equals(normalize(b));
    }

    private String normalize(String value) {

        return safe(value)
                .replaceAll("\\s+", "")
                .toLowerCase(Locale.ROOT);
    }

    private int number(Object value) {

        if (value instanceof Number)
            return ((Number) value).intValue();

        try {
            return Integer.parseInt(safeValue(value));
        } catch (Exception ignored) {
            return 999;
        }
    }

    private String safe(String value) {

        return value == null ? "" : value.trim();
    }

    private String safeValue(Object value) {

        return value == null ? "" : String.valueOf(value).trim();
    }

    private void sortAfterFirst(List<String> list) {

        if (list.size() <= 2)
            return;

        String first = list.remove(0);

        Collections.sort(
                list,
                String.CASE_INSENSITIVE_ORDER
        );

        list.add(0, first);
    }

    private abstract static class SimpleItemListener
            implements android.widget.AdapterView.OnItemSelectedListener {

        @Override
        public void onNothingSelected(
                android.widget.AdapterView<?> parent) {
        }

        public abstract void onItemSelected(int position);

        @Override
        public void onItemSelected(
                android.widget.AdapterView<?> parent,
                View view,
                int position,
                long id) {

            onItemSelected(position);
        }
    }
}