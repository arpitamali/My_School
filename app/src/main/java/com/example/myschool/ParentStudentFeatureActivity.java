package com.example.myschool;

import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.HorizontalScrollView;
import android.widget.TextView;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;

import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.LinkedHashMap;
import java.util.TreeSet;

public class ParentStudentFeatureActivity extends AppCompatActivity {

    private FirebaseFirestore db;
    private String feature = "", studentId = "", schoolId = "";
    private String className = "", division = "", studentName = "";

    private LinearLayout list;
    private TextView subtitle;
    private final List<ListenerRegistration> listeners = new ArrayList<>();
    private final java.util.HashSet<String> addedKeys = new java.util.HashSet<>();

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        db = FirebaseFirestore.getInstance();

        feature = safe(getIntent().getStringExtra("feature"));
        studentId = safe(getIntent().getStringExtra("studentId"));
        schoolId = safe(getIntent().getStringExtra("schoolId"));

        buildScreen();
        loadStudent();
    }


    private void buildScreen() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(0xFFF5F2FF);

        // Header
        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(android.view.Gravity.CENTER_VERTICAL);
        header.setBackgroundColor(Color.WHITE);
        header.setElevation(dp(3));

        LinearLayout.LayoutParams headerParams =
                new LinearLayout.LayoutParams(-1, dp(64));
        headerParams.topMargin = dp(24);
        headerParams.leftMargin = dp(14);
        headerParams.rightMargin = dp(14);

        // Back Button
        android.widget.ImageButton back =
                new android.widget.ImageButton(this);

        back.setImageResource(android.R.drawable.ic_menu_revert);
        back.setContentDescription("Back");
        back.setScaleType(android.widget.ImageView.ScaleType.CENTER);
        back.setColorFilter(0xFF5B3E96);
        back.setBackgroundColor(Color.TRANSPARENT);
        back.setPadding(dp(8), dp(8), dp(8), dp(8));
        back.setOnClickListener(v -> finish());

        LinearLayout.LayoutParams backParams =
                new LinearLayout.LayoutParams(dp(52), dp(52));
        backParams.leftMargin = dp(8);

        header.addView(back, backParams);

        // Screen Heading
        String title;

        switch (feature) {
            case "homework":
                title = "Homework";
                break;

            case "exam":
                title = "Exam & Marks";
                break;

            case "fees":
                title = "Fees";
                break;

            case "timetable":
                title = "Class Timetable";
                break;

            default:
                title = "Student Details";
                break;
        }

        TextView heading = text(title, 20, 0xFF5B3E96, true);

        heading.setPadding(dp(14), 0, dp(12), 0);

        LinearLayout.LayoutParams headingParams =
                new LinearLayout.LayoutParams(0, -2, 1);

        header.addView(heading, headingParams);

        root.addView(header, headerParams);

        // Student Details
        subtitle = text("Loading student details…", 13, 0xFF777777, false);
        subtitle.setPadding(dp(16), dp(12), dp(16), dp(14));
        root.addView(subtitle);

        // Content List
        ScrollView scroll = new ScrollView(this);

        list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        list.setPadding(dp(14), dp(4), dp(14), dp(24));

        scroll.addView(list);

        root.addView(
                scroll,
                new LinearLayout.LayoutParams(-1, 0, 1)
        );

        setContentView(root);
    }


    private void loadStudent() {
        if (studentId.isEmpty()) {
            message("Student ID not available.");
            return;
        }

        db.collection("students")
                .document(studentId)
                .get()
                .addOnSuccessListener(doc -> {

                    if (!doc.exists()) {
                        message("Student record not found.");
                        return;
                    }

                    studentName = join(
                            s(doc, "firstName"),
                            s(doc, "middleName"),
                            s(doc, "lastName")
                    );

                    if (studentName.isEmpty()) {
                        studentName = s(doc, "studentName");
                    }

                    className = s(doc, "className");
                    division = s(doc, "division");

                    if (schoolId.isEmpty()) {
                        schoolId = s(doc, "schoolId");
                    }

                    subtitle.setText(
                            studentName
                                    + "  •  Class "
                                    + className
                                    + (division.isEmpty()
                                    ? ""
                                    : " - " + division)
                    );

                    loadFeature();
                })
                .addOnFailureListener(
                        e -> message("Unable to load student information.")
                );
    }

    private void loadFeature() {
        list.removeAllViews();

        switch (feature) {
            case "homework":
                loadHomework();
                break;

            case "exam":
                loadExamsAndMarks();
                break;

            case "fees":
                loadFees();
                break;

            case "timetable":
                loadTimetable();
                break;

            default:
                message("Feature not available.");
                break;
        }
    }

    private void loadHomework() {
        if (schoolId.isEmpty()) {
            message("School information is missing.");
            return;
        }

        ListenerRegistration registration =
                db.collection("homework")
                        .whereEqualTo("schoolId", schoolId)
                        .addSnapshotListener((snap, error) -> {

                            if (error != null) {
                                message("Unable to load homework.");
                                return;
                            }

                            list.removeAllViews();
                            int count = 0;

                            if (snap != null) {
                                List<DocumentSnapshot> docs =
                                        new ArrayList<>(snap.getDocuments());

                                Collections.sort(
                                        docs,
                                        (a, b) -> s(b, "createdAt")
                                                .compareTo(s(a, "createdAt"))
                                );

                                for (DocumentSnapshot d : docs) {
                                    String targetClass =
                                            first(d, "className", "class");

                                    if (!sameClass(targetClass, className)) {
                                        continue;
                                    }

                                    String targetDivision =
                                            first(d, "division", "section");

                                    if (!targetDivision.isEmpty()
                                            && !sameDivision(
                                            targetDivision, division)) {
                                        continue;
                                    }

                                    String title =
                                            first(d, "title", "homeworkTitle");

                                    String subject = s(d, "subject");

                                    String description =
                                            first(d, "description", "details");

                                    String dueDate =
                                            first(
                                                    d,
                                                    "dueDate",
                                                    "submissionDate",
                                                    "lastDate"
                                            );

                                    String date =
                                            first(d, "date", "createdAt");

                                    String body =
                                            (subject.isEmpty()
                                                    ? ""
                                                    : "Subject: " + subject + "\n")
                                                    + (description.isEmpty()
                                                    ? ""
                                                    : description + "\n")
                                                    + (date.isEmpty()
                                                    ? ""
                                                    : "Assigned: " + date + "\n")
                                                    + (dueDate.isEmpty()
                                                    ? "Due date: Not specified"
                                                    : "Due date: " + dueDate);

                                    addCard(
                                            title.isEmpty()
                                                    ? "Homework"
                                                    : title,
                                            body
                                    );

                                    count++;
                                }
                            }

                            if (count == 0) {
                                message("No homework assigned to this class yet.");
                            }
                        });

        listeners.add(registration);
    }

    private void loadExamsAndMarks() {
        if (schoolId.isEmpty()) {
            message("School information is missing.");
            return;
        }

        ListenerRegistration examRegistration =
                db.collection("conductTests")
                        .whereEqualTo("schoolId", schoolId)
                        .addSnapshotListener((snap, error) -> {

                            if (error != null) {
                                message("Unable to load exam list.");
                                return;
                            }

                            if (snap == null) return;

                            for (DocumentSnapshot d : snap.getDocuments()) {
                                String targetClass =
                                        first(d, "className", "class");

                                if (!sameClass(targetClass, className)) {
                                    continue;
                                }

                                String targetDivision =
                                        first(d, "division", "section");

                                if (!targetDivision.isEmpty()
                                        && !sameDivision(
                                        targetDivision, division)) {
                                    continue;
                                }

                                String topic =
                                        first(d, "topic", "testName", "examName");

                                String subject = s(d, "subject");

                                String date =
                                        first(d, "testDate", "examDate", "date");

                                String time = s(d, "testTime");

                                String key = "test_" + d.getId();

                                if (!alreadyAdded(key)) {
                                    addCard(
                                            topic.isEmpty()
                                                    ? "Conducted Exam"
                                                    : topic,
                                            (subject.isEmpty()
                                                    ? ""
                                                    : "Subject: " + subject + "\n")
                                                    + "Exam date: "
                                                    + (date.isEmpty()
                                                    ? "Not specified"
                                                    : date)
                                                    + (time.isEmpty()
                                                    ? ""
                                                    : "\nTime: " + time)
                                                    + "\nMarks: See marks section below"
                                    );

                                    markAdded(key);
                                }
                            }
                        });

        listeners.add(examRegistration);

        ListenerRegistration marksRegistration =
                db.collection("studentMarks")
                        .whereEqualTo("schoolId", schoolId)
                        .whereEqualTo("studentId", studentId)
                        .addSnapshotListener((snap, error) -> {

                            if (error != null) {
                                message("Unable to load marks.");
                                return;
                            }

                            if (snap == null) return;

                            for (DocumentSnapshot d : snap.getDocuments()) {
                                String exam =
                                        first(d, "examName", "testName", "topic");

                                String subject = s(d, "subject");

                                String date =
                                        first(d, "examDate", "testDate", "date");

                                String obtained =
                                        first(d, "obtainedMarks", "marks");

                                String maximum =
                                        first(d, "maxMarks", "totalMarks", "outOf");

                                String percentage = s(d, "percentage");

                                String body =
                                        (subject.isEmpty()
                                                ? ""
                                                : "Subject: " + subject + "\n")
                                                + (date.isEmpty()
                                                ? ""
                                                : "Date: " + date + "\n")
                                                + "Marks: "
                                                + (obtained.isEmpty()
                                                ? "Not entered"
                                                : obtained)
                                                + (maximum.isEmpty()
                                                ? ""
                                                : " / " + maximum)
                                                + (percentage.isEmpty()
                                                ? ""
                                                : "\nPercentage: "
                                                + percentage + "%");

                                String key = "mark_" + d.getId();

                                if (!alreadyAdded(key)) {
                                    addCard(
                                            exam.isEmpty()
                                                    ? "Exam Marks"
                                                    : exam,
                                            body
                                    );

                                    markAdded(key);
                                }
                            }
                        });

        listeners.add(marksRegistration);

        message("Loading exams and marks…");
    }

    private void loadFees() {
        ListenerRegistration registration =
                db.collection("students")
                        .document(studentId)
                        .addSnapshotListener((doc, error) -> {

                            if (error != null || doc == null || !doc.exists()) {
                                message("Unable to load fee details.");
                                return;
                            }

                            list.removeAllViews();

                            double total = number(doc.get("totalFees"));
                            double paid = number(doc.get("paidFees"));

                            double remaining =
                                    doc.contains("remainingFees")
                                            ? number(doc.get("remainingFees"))
                                            : Math.max(0, total - paid);

                            addCard("Total Fees", "₹ " + money(total));
                            addCard("Paid Amount", "₹ " + money(paid));
                            addCard("Remaining Amount", "₹ " + money(remaining));

                            String paymentDate =
                                    first(doc, "lastPaymentDate", "paymentDate");

                            String paymentAmount =
                                    first(doc, "lastPaymentAmount", "paidAmount");

                            String dueDate =
                                    first(
                                            doc,
                                            "feeDueDate",
                                            "dueDate",
                                            "remainingDueDate"
                                    );

                            addCard(
                                    "Payment Details",
                                    "Last payment: "
                                            + (paymentDate.isEmpty()
                                            ? "Not recorded"
                                            : paymentDate)
                                            + "\nLast payment amount: ₹ "
                                            + (paymentAmount.isEmpty()
                                            ? "Not recorded"
                                            : paymentAmount)
                                            + "\nNext due date: "
                                            + (dueDate.isEmpty()
                                            ? "Not specified by school"
                                            : dueDate)
                            );
                        });

        listeners.add(registration);
    }

    // =========================================================
    // TIMETABLE - CANVAS GRID (DAYS AS ROWS, PERIODS AS COLUMNS)
    // =========================================================

    private void loadTimetable() {
        if (schoolId.isEmpty()) {
            message("School information is missing.");
            return;
        }

        ListenerRegistration registration =
                db.collection("timetables")
                        .whereEqualTo("schoolId", schoolId)
                        .addSnapshotListener((snap, error) -> {

                            if (error != null) {
                                message("Unable to load timetable.");
                                return;
                            }

                            list.removeAllViews();
                            List<DocumentSnapshot> docs = new ArrayList<>();

                            if (snap != null) {
                                for (DocumentSnapshot d : snap.getDocuments()) {
                                    String timetableClass = first(d, "className", "class");
                                    if (!sameClass(timetableClass, className)) continue;

                                    String timetableDivision = first(d, "division", "section");
                                    if (!timetableDivision.isEmpty()
                                            && !sameDivision(timetableDivision, division)) continue;

                                    docs.add(d);
                                }
                            }

                            if (docs.isEmpty()) {
                                message("No timetable found for this class/division.");
                                return;
                            }

                            final List<String> days = new ArrayList<>();
                            final String[] weekOrder = {
                                    "Monday", "Tuesday", "Wednesday",
                                    "Thursday", "Friday", "Saturday"
                            };
                            for (String dayName : weekOrder) {
                                for (DocumentSnapshot d : docs) {
                                    String dayValue = first(d, "day", "dayName", "weekday");
                                    if (dayValue.equalsIgnoreCase(dayName)) {
                                        if (!days.contains(dayName)) days.add(dayName);
                                        break;
                                    }
                                }
                            }

                            TreeSet<Integer> periodSet = new TreeSet<>();
                            for (DocumentSnapshot d : docs) {
                                int periodNo = (int) number(d.get("periodNumber"));
                                if (periodNo <= 0) {
                                    try {
                                        periodNo = Integer.parseInt(first(d, "period"));
                                    } catch (Exception ignored) { }
                                }
                                if (periodNo > 0) periodSet.add(periodNo);
                            }

                            if (days.isEmpty() || periodSet.isEmpty()) {
                                message("Timetable day or period information is missing.");
                                return;
                            }

                            List<Integer> periods = new ArrayList<>(periodSet);
                            Map<String, Map<Integer, TimetableCanvasView.Cell>> grid =
                                    new LinkedHashMap<>();
                            for (String dayName : days) {
                                grid.put(dayName, new LinkedHashMap<>());
                            }

                            for (DocumentSnapshot d : docs) {
                                String dayValue = first(d, "day", "dayName", "weekday");
                                String matchedDay = null;
                                for (String dayName : days) {
                                    if (dayName.equalsIgnoreCase(dayValue)) {
                                        matchedDay = dayName;
                                        break;
                                    }
                                }
                                if (matchedDay == null) continue;

                                int periodNo = (int) number(d.get("periodNumber"));
                                if (periodNo <= 0) {
                                    try {
                                        periodNo = Integer.parseInt(first(d, "period"));
                                    } catch (Exception ignored) { }
                                }
                                if (periodNo <= 0) continue;

                                String subject = first(d, "subject", "subjectName");
                                String teacher = first(d, "teacherName", "teacher");
                                String startTime = s(d, "startTime");
                                String endTime = s(d, "endTime");
                                String time = startTime;
                                if (!endTime.isEmpty()) {
                                    time += (time.isEmpty() ? "" : " - ") + endTime;
                                }
                                String normalizedSubject = subject.toLowerCase(Locale.ROOT);
                                boolean isBreak = normalizedSubject.contains("break")
                                        || normalizedSubject.contains("recess");

                                grid.get(matchedDay).put(periodNo,
                                        new TimetableCanvasView.Cell(
                                                subject.isEmpty() ? "Not set" : subject,
                                                teacher,
                                                time,
                                                isBreak
                                        ));
                            }

                            TextView gridHint = text(
                                    "Weekly timetable • Swipe horizontally to view all periods",
                                    13, 0xFF6C3BD1, true
                            );
                            gridHint.setPadding(dp(4), dp(8), dp(4), dp(10));
                            list.addView(gridHint);

                            HorizontalScrollView horizontalScroll = new HorizontalScrollView(this);
                            horizontalScroll.setFillViewport(false);
                            horizontalScroll.setHorizontalScrollBarEnabled(true);

                            TimetableCanvasView canvasView = new TimetableCanvasView(this);
                            canvasView.setTimetable(days, periods, grid);
                            horizontalScroll.addView(canvasView,
                                    new HorizontalScrollView.LayoutParams(-2, -2));

                            LinearLayout.LayoutParams gridParams =
                                    new LinearLayout.LayoutParams(-1, -2);
                            gridParams.setMargins(0, 0, 0, dp(16));
                            list.addView(horizontalScroll, gridParams);
                        });

        listeners.add(registration);
    }

    private boolean alreadyAdded(String key) {
        return addedKeys.contains(key);
    }

    private void markAdded(String key) {
        addedKeys.add(key);
    }

    private void addCard(String title, String body) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(15), dp(13), dp(15), dp(13));
        android.graphics.drawable.GradientDrawable cardBg = new android.graphics.drawable.GradientDrawable();
        cardBg.setColor(Color.WHITE);
        cardBg.setCornerRadius(dp(16));
        cardBg.setStroke(dp(1), 0xFFE4D7FF);
        card.setBackground(cardBg);
        card.setElevation(dp(1));

        LinearLayout.LayoutParams params =
                new LinearLayout.LayoutParams(-1, -2);

        params.setMargins(0, 0, 0, dp(10));
        card.setLayoutParams(params);

        TextView titleView = text(title, 16, 0xFF222222, true);
        card.addView(titleView);

        TextView bodyView = text(
                body == null || body.trim().isEmpty()
                        ? "Details not provided."
                        : body,
                14,
                0xFF666666,
                false
        );

        bodyView.setPadding(0, dp(7), 0, 0);
        card.addView(bodyView);

        list.addView(card);
    }

    private void message(String value) {
        if (list == null) return;

        if (list.getChildCount() == 0) {
            TextView textView = text(value, 14, 0xFF777777, false);
            textView.setPadding(dp(8), dp(16), dp(8), dp(16));
            list.addView(textView);
        }
    }

    private TextView text(
            String value,
            int size,
            int color,
            boolean bold
    ) {
        TextView textView = new TextView(this);
        textView.setText(value);
        textView.setTextSize(size);
        textView.setTextColor(color);

        if (bold) {
            textView.setTypeface(null, Typeface.BOLD);
        }

        return textView;
    }

    private String s(DocumentSnapshot doc, String key) {
        Object value = doc.get(key);
        return value == null ? "" : String.valueOf(value).trim();
    }

    private String first(DocumentSnapshot doc, String... keys) {
        for (String key : keys) {
            String value = s(doc, key);

            if (!value.isEmpty()) {
                return value;
            }
        }

        return "";
    }

    private String safe(String value) {
        return value == null ? "" : value.trim();
    }

    private String join(String... values) {
        StringBuilder builder = new StringBuilder();

        for (String value : values) {
            if (value != null && !value.trim().isEmpty()) {
                if (builder.length() > 0) {
                    builder.append(' ');
                }

                builder.append(value.trim());
            }
        }

        return builder.toString();
    }

    private boolean same(String a, String b) {
        return a != null
                && b != null
                && a.trim().equalsIgnoreCase(b.trim());
    }

    private boolean sameClass(String a, String b) {
        if (same(a, b)) return true;

        String normalizedA = normalizeClass(a);
        String normalizedB = normalizeClass(b);

        return !normalizedA.isEmpty()
                && normalizedA.equals(normalizedB);
    }

    private String normalizeClass(String value) {
        if (value == null) return "";

        String normalized = value.trim().toLowerCase(Locale.ROOT);

        normalized = normalized.replaceAll("^class\\s*", "");
        normalized = normalized.replaceAll("(st|nd|rd|th)$", "");
        normalized = normalized.replaceAll("\\s+", "");

        return normalized;
    }

    private boolean sameDivision(String a, String b) {
        if (same(a, b)) return true;
        if (a == null || b == null) return false;

        return a.trim().replaceAll("\\s+", "")
                .equalsIgnoreCase(b.trim().replaceAll("\\s+", ""));
    }

    private double number(Object value) {
        if (value instanceof Number) {
            return ((Number) value).doubleValue();
        }

        try {
            return Double.parseDouble(String.valueOf(value));
        } catch (Exception e) {
            return 0;
        }
    }

    private String money(double value) {
        return String.format(Locale.getDefault(), "%.2f", value);
    }

    private int dayOrder(String day) {
        String value = day == null
                ? ""
                : day.trim().toLowerCase(Locale.ROOT);

        switch (value) {
            case "mon":
            case "monday":
                return 1;

            case "tue":
            case "tues":
            case "tuesday":
                return 2;

            case "wed":
            case "wednesday":
                return 3;

            case "thu":
            case "thur":
            case "thurs":
            case "thursday":
                return 4;

            case "fri":
            case "friday":
                return 5;

            case "sat":
            case "saturday":
                return 6;

            case "sun":
            case "sunday":
                return 7;

            default:
                return 8;
        }
    }

    private int dp(int value) {
        return (int) (
                value * getResources().getDisplayMetrics().density + 0.5f
        );
    }

    @Override
    protected void onDestroy() {
        for (ListenerRegistration registration : listeners) {
            if (registration != null) {
                registration.remove();
            }
        }

        super.onDestroy();
    }
}