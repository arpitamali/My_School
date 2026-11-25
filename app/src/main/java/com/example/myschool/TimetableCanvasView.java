package com.example.myschool;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.view.View;

import java.util.Collections;
import java.util.List;
import java.util.Map;

public class TimetableCanvasView extends View {

    public static class Cell {

        public String subject;
        public String teacher;
        public String time;
        public boolean recess;

        public Cell(String subject, String teacher,
                    String time, boolean recess) {

            this.subject = subject;
            this.teacher = teacher;
            this.time = time;
            this.recess = recess;
        }
    }

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

    private List<String> days = Collections.emptyList();
    private List<Integer> periods = Collections.emptyList();

    private Map<String, Map<Integer, Cell>> timetable =
            Collections.emptyMap();

    private final float density;

    private final float dayWidth;
    private final float periodWidth;
    private final float headerHeight;
    private final float rowHeight;

    private final int purple = 0xFF42179B;
    private final int lightPurple = 0xFFF0EAFE;
    private final int gridColor = 0xFFD9D2E8;

    public TimetableCanvasView(Context context) {
        super(context);

        density = getResources()
                .getDisplayMetrics().density;

        dayWidth = dp(90);
        periodWidth = dp(155);
        headerHeight = dp(65);
        rowHeight = dp(105);
    }

    public void setTimetable(
            List<String> days,
            List<Integer> periods,
            Map<String, Map<Integer, Cell>> timetable) {

        this.days = days;
        this.periods = periods;
        this.timetable = timetable;

        requestLayout();
        invalidate();
    }

    @Override
    protected void onMeasure(
            int widthMeasureSpec,
            int heightMeasureSpec) {

        int desiredWidth = (int)
                (dayWidth + periodWidth * periods.size());

        int desiredHeight = (int)
                (headerHeight + rowHeight * days.size());

        setMeasuredDimension(
                desiredWidth,
                desiredHeight
        );
    }

    @Override
    protected void onDraw(Canvas canvas) {

        super.onDraw(canvas);

        float totalWidth =
                dayWidth + periodWidth * periods.size();

        float totalHeight =
                headerHeight + rowHeight * days.size();

        // Header row
        drawBackground(
                canvas, 0, 0,
                dayWidth, headerHeight, purple
        );

        drawText(
                canvas, "DAY",
                dayWidth / 2,
                headerHeight / 2,
                12, 0xFFFFFFFF, true, dayWidth
        );

        // Period columns
        for (int c = 0; c < periods.size(); c++) {

            float left = dayWidth + c * periodWidth;

            drawBackground(
                    canvas, left, 0,
                    periodWidth, headerHeight, purple
            );

            drawText(
                    canvas,
                    "PERIOD " + periods.get(c),
                    left + periodWidth / 2,
                    headerHeight / 2,
                    12, 0xFFFFFFFF, true, periodWidth
            );
        }

        // Monday to Saturday rows
        for (int r = 0; r < days.size(); r++) {

            String day = days.get(r);

            float top = headerHeight + r * rowHeight;

            // Day column
            drawBackground(
                    canvas, 0, top,
                    dayWidth, rowHeight, lightPurple
            );

            drawText(
                    canvas,
                    day.toUpperCase(),
                    dayWidth / 2,
                    top + rowHeight / 2,
                    11, purple, true, dayWidth
            );

            Map<Integer, Cell> dayCells = timetable.get(day);

            // Period cells
            for (int c = 0; c < periods.size(); c++) {

                float left = dayWidth + c * periodWidth;

                Cell cell = dayCells == null
                        ? null
                        : dayCells.get(periods.get(c));

                int bgColor = cell != null && cell.recess
                        ? 0xFFFFF3D6
                        : 0xFFFFFFFF;

                drawBackground(
                        canvas, left, top,
                        periodWidth, rowHeight, bgColor
                );

                if (cell == null) {

                    drawText(
                            canvas, "—",
                            left + periodWidth / 2,
                            top + rowHeight / 2,
                            17, 0xFFAAA5B3,
                            false, periodWidth
                    );

                } else {

                    drawText(
                            canvas,
                            cell.subject,
                            left + periodWidth / 2,
                            top + dp(28),
                            12,
                            cell.recess ? 0xFFB77900 : 0xFF29213B,
                            true, periodWidth
                    );

                    if (!cell.teacher.isEmpty()) {

                        drawText(
                                canvas,
                                cell.teacher,
                                left + periodWidth / 2,
                                top + dp(53),
                                10, 0xFF716A7C,
                                false, periodWidth
                        );
                    }

                    if (!cell.time.isEmpty()) {

                        drawText(
                                canvas,
                                cell.time,
                                left + periodWidth / 2,
                                top + dp(79),
                                9, purple,
                                false, periodWidth
                        );
                    }
                }
            }
        }
    }
    private Cell firstCell(int period) {

        for (String day : days) {

            Map<Integer, Cell> row = timetable.get(day);

            if (row != null && row.get(period) != null)
                return row.get(period);
        }

        return null;
    }

    private void drawBackground(
            Canvas canvas,
            float left,
            float top,
            float width,
            float height,
            int color) {

        paint.setStyle(Paint.Style.FILL);
        paint.setColor(color);

        canvas.drawRect(
                left,
                top,
                left + width,
                top + height,
                paint
        );

        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(dp(1));
        paint.setColor(gridColor);

        canvas.drawRect(
                left,
                top,
                left + width,
                top + height,
                paint
        );

        paint.setStyle(Paint.Style.FILL);
    }

    private void drawText(
            Canvas canvas,
            String value,
            float centerX,
            float centerY,
            float size,
            int color,
            boolean bold,
            float cellWidth) {

        if (value == null)
            return;

        paint.setColor(color);
        paint.setTextSize(sp(size));

        paint.setTypeface(
                bold
                        ? Typeface.create(
                        Typeface.DEFAULT,
                        Typeface.BOLD)
                        : Typeface.create(
                        Typeface.DEFAULT,
                        Typeface.NORMAL)
        );

        paint.setTextAlign(Paint.Align.CENTER);

        String text = value.trim();

        float maxWidth = cellWidth - dp(12);

        while (paint.measureText(text) > maxWidth
                && text.length() > 4) {

            text = text.substring(0, text.length() - 4)
                    + "...";
        }

        Paint.FontMetrics fm = paint.getFontMetrics();

        float baseline = centerY
                - (fm.ascent + fm.descent) / 2f;

        canvas.drawText(
                text,
                centerX,
                baseline,
                paint
        );
    }

    private float dp(float value) {
        return value * density;
    }

    private float sp(float value) {
        return value * getResources()
                .getDisplayMetrics().scaledDensity;
    }
}