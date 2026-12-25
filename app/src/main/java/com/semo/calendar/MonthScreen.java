package com.semo.calendar;

import android.graphics.Typeface;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.recyclerview.widget.ItemTouchHelper;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;

/** Month view: large title, the grid, and the selected day's events and tasks in a grey sheet below. */
final class MonthScreen implements DayAware {
    private final MainActivity a;
    private final LinearLayout root;
    private final TextView title, sub, dayLabel;
    private final MonthView grid;
    private RecyclerView list;
    private boolean moving;
    private final EventAdapter adapter;
    private int y, m, sel;

    MonthScreen(MainActivity act) {
        a = act;
        Calendar n = Calendar.getInstance();
        y = n.get(Calendar.YEAR);
        m = n.get(Calendar.MONTH);
        sel = n.get(Calendar.DAY_OF_MONTH);

        root = Ui.vertical(a);
        title = Ui.text(a, "", 34, R.color.text_primary, false);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setSingleLine(true);
        androidx.core.widget.TextViewCompat.setAutoSizeTextTypeUniformWithConfiguration(
                title, 20, 34, 1, android.util.TypedValue.COMPLEX_UNIT_SP);
        title.setPaddingRelative(Ui.dp(a, 20), Ui.dp(a, 2), Ui.dp(a, 12), Ui.dp(a, 2));
        root.addView(Ui.titleRow(a, title, v -> Sheets.pickDate(a, anchor(), ms -> {
            setAnchor(ms);
            refresh();
        })), new LinearLayout.LayoutParams(-1, -2));
        sub = Ui.text(a, "", 13, R.color.text_secondary, false);
        sub.setPadding(Ui.dp(a, 20), 0, Ui.dp(a, 20), Ui.dp(a, 6));
        sub.setVisibility(View.GONE);
        root.addView(sub);

        grid = new MonthView(a);
        grid.setPadding(Ui.dp(a, 8), 0, Ui.dp(a, 8), 0);
        grid.setListener(new MonthView.Listener() {
            @Override
            public void onDay(int day) {
                sel = day;
                showDay();
                Motion.swap(list);
            }

            @Override
            public void onSwipe(int dir) {
                move(dir);
            }
        });
        LongPress.set(grid, -1, (rx, ry) -> {
            int d = grid.dayAtRaw(rx, ry);
            return d < 1 ? new java.util.ArrayList<>() : Menus.day(a, dayMillis(d));
        });
        root.addView(grid, new LinearLayout.LayoutParams(-1, -2));

        LinearLayout sheet = Ui.vertical(a);
        sheet.setBackground(Ui.topRounded(Glass.ground(a, Ui.color(a, R.color.bg_group)), Ui.dp(a, 24)));
        LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(-1, 0, 1f);
        sp.topMargin = Ui.dp(a, 8);
        dayLabel = Ui.text(a, "", 13, R.color.text_secondary, true);
        dayLabel.setPadding(Ui.dp(a, 20), Ui.dp(a, 16), Ui.dp(a, 20), Ui.dp(a, 2));
        sheet.addView(dayLabel);
        final RecyclerView rv = new RecyclerView(a);
        list = rv;
        rv.setLayoutManager(new LinearLayoutManager(a));
        rv.setClipToPadding(false);
        rv.setPadding(0, 0, 0, Ui.dp(a, 160));
        rv.setOverScrollMode(View.OVER_SCROLL_NEVER);
        adapter = new EventAdapter(a, false, R.string.no_events, o -> a.showDetail(o));
        adapter.setTaskHandler(a.taskHandler());
        rv.setAdapter(adapter);
        new ItemTouchHelper(new SwipeDelete(a)).attachToRecyclerView(rv);
        sheet.addView(rv, new LinearLayout.LayoutParams(-1, 0, 1f));
        root.addView(sheet, sp);
    }

    @Override
    public View view() {
        return root;
    }

    @Override
    public long anchor() {
        return dayMillis(sel);
    }

    @Override
    public void setAnchor(long millis) {
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(millis);
        y = c.get(Calendar.YEAR);
        m = c.get(Calendar.MONTH);
        sel = c.get(Calendar.DAY_OF_MONTH);
    }

    private long dayMillis(int d) {
        Calendar c = Calendar.getInstance();
        c.clear();
        c.set(y, m, d);
        return c.getTimeInMillis();
    }

    @Override
    public void goToday() {
        Calendar n = Calendar.getInstance();
        y = n.get(Calendar.YEAR);
        m = n.get(Calendar.MONTH);
        sel = n.get(Calendar.DAY_OF_MONTH);
        refresh();
    }

    private void move(int dir) {
        if (moving) return;
        moving = true;
        m += dir;
        if (m < 0) {
            m = 11;
            y--;
        } else if (m > 11) {
            m = 0;
            y++;
        }
        Calendar n = Calendar.getInstance();
        sel = (n.get(Calendar.YEAR) == y && n.get(Calendar.MONTH) == m) ? n.get(Calendar.DAY_OF_MONTH) : 1;
        final float off = Ui.dp(a, 44) * dir * (grid.getLayoutDirection() == View.LAYOUT_DIRECTION_RTL ? -1 : 1);
        grid.animate().cancel();
        grid.animate().alpha(0f).translationX(-off).setDuration(120).setInterpolator(Motion.IN)
                .withEndAction(() -> {
                    moving = false;
                    refresh();
                    grid.setTranslationX(off);
                    grid.animate().alpha(1f).translationX(0f).setDuration(340).setInterpolator(Motion.OUT).start();
                    Motion.swap(list);
                }).start();
    }

    private static void addDot(int[][] dots, int d, int col) {
        int[] cur = dots[d];
        if (cur == null) {
            dots[d] = new int[]{col};
            return;
        }
        if (cur.length >= 3) return;
        for (int x : cur) if (x == col) return;
        int[] nx = new int[cur.length + 1];
        System.arraycopy(cur, 0, nx, 0, cur.length);
        nx[cur.length] = col;
        dots[d] = nx;
    }

    @Override
    public void refresh() {
        long from = dayMillis(1);
        title.setText(Fmt.date("MMMMy", from));
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(from);
        int dim = c.getActualMaximum(Calendar.DAY_OF_MONTH);
        if (sel > dim) sel = dim;
        c.add(Calendar.MONTH, 1);
        long to = c.getTimeInMillis();
        boolean hijri = Prefs.alt(a) == 1;
        if (hijri) {
            sub.setText(Hijri.range(from, dayMillis(dim)));
            sub.setVisibility(View.VISIBLE);
        } else {
            sub.setVisibility(View.GONE);
        }
        int[][] dots = new int[32][];
        Calendar t = Calendar.getInstance();
        for (Recur.Occ o : Store.between(a, from, to)) {
            long s = Math.max(o.start, from);
            long e = Math.min(Math.max(o.end - 1, o.start), to - 1);
            t.setTimeInMillis(s);
            int d1 = t.get(Calendar.DAY_OF_MONTH);
            t.setTimeInMillis(e);
            int d2 = t.get(Calendar.DAY_OF_MONTH);
            int col = Cals.color(a, o.e);
            for (int d = d1; d <= d2; d++) addDot(dots, d, col);
        }
        grid.set(y, m, Prefs.firstDay(a), sel, dots, Prefs.weekNumbers(a), hijri);
        showDay();
    }

    private void showDay() {
        long ds = dayMillis(sel);
        long de = Recur.nextDay(ds);
        List<Object> list = new ArrayList<>(Store.between(a, ds, de));
        List<Task> tasks = Tasks.between(a, ds, de);
        if (!tasks.isEmpty()) {
            list.add(a.getString(R.string.tab_tasks));
            list.addAll(tasks);
        }
        adapter.set(list);
        String label = Fmt.date("EEEEdMMMM", ds);
        String rel = Fmt.dayLabel(a, ds);
        if (rel != null) label = rel + " \u00b7 " + label;
        dayLabel.setText(label);
    }
}
