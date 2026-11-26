package com.example.autoclicker;

import android.app.Service;
import android.content.Intent;
import android.graphics.*;
import android.os.Handler;
import android.os.IBinder;
import android.view.*;
import android.widget.*;
import java.util.ArrayList;
import java.util.Random;

public class FloatingService extends Service {
    static final int SHAPE_POINT = 0, SHAPE_SQUARE = 1, SHAPE_CIRCLE = 2;

    WindowManager wm;
    LinearLayout panel;
    WindowManager.LayoutParams panelLp;
    final ArrayList<Marker> markers = new ArrayList<>();
    Handler h = new Handler();
    Random rnd = new Random();
    boolean running = false;
    int minDelay = 500, maxDelay = 1000, shape = SHAPE_POINT, radius = 100, next = 0;
    int[] pMin, pMax; // optional per-point delay ranges; entry N is the pause after point N
    int type = WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY;

    class Marker extends View {
        WindowManager.LayoutParams lp;
        int num;
        Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG), stroke = new Paint(Paint.ANTI_ALIAS_FLAG), txt = new Paint(Paint.ANTI_ALIAS_FLAG);
        Marker(int num) {
            super(FloatingService.this);
            this.num = num;
            fill.setColor(Color.argb(60, 255, 0, 0));
            stroke.setStyle(Paint.Style.STROKE); stroke.setStrokeWidth(4); stroke.setColor(Color.WHITE);
            txt.setColor(Color.WHITE); txt.setTextSize(36); txt.setTextAlign(Paint.Align.CENTER);
            txt.setShadowLayer(4, 0, 0, Color.BLACK);
        }
        @Override protected void onDraw(Canvas c) {
            float w = getWidth(), hh = getHeight();
            RectF r = new RectF(3, 3, w - 3, hh - 3);
            if (shape == SHAPE_SQUARE) { c.drawRect(r, fill); c.drawRect(r, stroke); }
            else { c.drawOval(r, fill); c.drawOval(r, stroke); }
            c.drawText(String.valueOf(num), w / 2, hh / 2 + 12, txt);
        }
        int side() { return shape == SHAPE_POINT ? 90 : 2 * radius; }
        float cx() { int[] l = new int[2]; getLocationOnScreen(l); return l[0] + getWidth() / 2f; }
        float cy() { int[] l = new int[2]; getLocationOnScreen(l); return l[1] + getHeight() / 2f; }
    }

    final Runnable tick = new Runnable() {
        @Override public void run() {
            if (!running) return;
            int idx = 0;
            ClickService c = ClickService.instance;
            if (c != null && !markers.isEmpty()) {
                if (next >= markers.size()) next = 0; // sequence loops 1,2,3,1,2,3...
                idx = next;
                Marker m = markers.get(next++);
                float x = m.cx(), y = m.cy();
                if (shape == SHAPE_SQUARE) {
                    x += (rnd.nextFloat() * 2 - 1) * radius;
                    y += (rnd.nextFloat() * 2 - 1) * radius;
                } else if (shape == SHAPE_CIRCLE) {
                    double a = rnd.nextDouble() * 2 * Math.PI, d = radius * Math.sqrt(rnd.nextDouble());
                    x += (float) (Math.cos(a) * d);
                    y += (float) (Math.sin(a) * d);
                }
                c.tap(x, y, 30 + rnd.nextInt(50));
            }
            h.postDelayed(this, delayFor(idx));
        }
    };

    int delayFor(int idx) {
        int mn = minDelay, mx = maxDelay;
        if (pMin != null && idx < pMin.length && pMin[idx] > 0) { mn = pMin[idx]; mx = pMax[idx]; }
        int span = mx - mn;
        return mn + (span <= 0 ? 0 : rnd.nextInt(span + 1));
    }

    void parsePerDelays(android.content.SharedPreferences sp) {
        String smin = sp.getString("perMin", ""), smax = sp.getString("perMax", "");
        if (smin.trim().isEmpty() && smax.trim().isEmpty()) { pMin = null; pMax = null; return; }
        String[] a = smin.isEmpty() ? new String[0] : smin.split(",", -1);
        String[] bb = smax.isEmpty() ? new String[0] : smax.split(",", -1);
        int n = Math.max(a.length, bb.length);
        pMin = new int[n];
        pMax = new int[n];
        for (int i = 0; i < n; i++) {
            int mn = 0, mx = 0;
            try { mn = Integer.parseInt(a[i].trim()); } catch (Exception e) {}
            try { mx = Integer.parseInt(bb[i].trim()); } catch (Exception e) {}
            // a point gets its own range only when both fields are filled; otherwise default range
            if (mn > 0 && mx > 0) {
                mn = Math.max(50, mn);
                pMin[i] = mn;
                pMax[i] = Math.max(mn, mx);
            } else { pMin[i] = 0; pMax[i] = 0; }
        }
    }

    @Override public int onStartCommand(Intent i, int f, int id) {
        android.content.SharedPreferences sp = getSharedPreferences("p", MODE_PRIVATE);
        minDelay = sp.getInt("minDelay", 500);
        maxDelay = Math.max(minDelay, sp.getInt("maxDelay", 1000));
        shape = sp.getInt("shape", SHAPE_POINT);
        radius = sp.getInt("radius", 100);
        parsePerDelays(sp);
        if (panel == null) { wm = (WindowManager) getSystemService(WINDOW_SERVICE); buildPanel(); addMarker(); }
        return START_NOT_STICKY;
    }

    void addMarker() {
        Marker m = new Marker(markers.size() + 1);
        int s = m.side();
        m.lp = new WindowManager.LayoutParams(s, s, type, WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE, PixelFormat.TRANSLUCENT);
        m.lp.gravity = Gravity.TOP | Gravity.START;
        m.lp.x = 300 + markers.size() * 40; m.lp.y = 600 + markers.size() * 40;
        drag(m, m.lp);
        wm.addView(m, m.lp);
        markers.add(m);
    }

    void removeMarker() {
        if (markers.size() <= 1) return;
        Marker m = markers.remove(markers.size() - 1);
        wm.removeView(m);
        next = 0;
    }

    void applySize() {
        for (Marker m : markers) {
            int old = m.lp.width, s = m.side();
            m.lp.x += (old - s) / 2; m.lp.y += (old - s) / 2;
            m.lp.width = s; m.lp.height = s;
            wm.updateViewLayout(m, m.lp);
            m.invalidate();
        }
    }

    void setTouchable(boolean touchable) {
        for (Marker m : markers) {
            if (touchable) m.lp.flags &= ~WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE;
            else m.lp.flags |= WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE;
            wm.updateViewLayout(m, m.lp);
        }
    }

    Button btn(LinearLayout row, String t, View.OnClickListener l) {
        Button b = new Button(this);
        b.setText(t); b.setAllCaps(false); b.setMinWidth(0); b.setMinimumWidth(0);
        b.setTextSize(12);
        b.setPadding(8, 0, 8, 0);
        b.setOnClickListener(l);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.setMargins(2, 2, 2, 2);
        row.addView(b, lp);
        return b;
    }

    void buildPanel() {
        panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setBackgroundColor(Color.argb(200, 30, 30, 30));

        LinearLayout row1 = new LinearLayout(this);
        row1.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout row2 = new LinearLayout(this);
        row2.setOrientation(LinearLayout.HORIZONTAL);
        panel.addView(row1);
        panel.addView(row2);

        // drag handle at the start of row 1
        TextView hd = new TextView(this);
        hd.setText("::"); hd.setTextColor(Color.WHITE); hd.setTextSize(22); hd.setPadding(12, 0, 12, 0);
        hd.setGravity(Gravity.CENTER);
        row1.addView(hd, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.MATCH_PARENT));

        final Button start = btn(row1, "Start", null);
        start.setOnClickListener(v -> {
            running = !running;
            start.setText(running ? "Stop" : "Start");
            setTouchable(!running);
            next = 0;
            if (running) h.postDelayed(tick, delayFor(0)); else h.removeCallbacks(tick);
        });
        btn(row1, "+pt", v -> { if (!running) addMarker(); });
        btn(row1, "-pt", v -> { if (!running) removeMarker(); });

        btn(row2, "Shape", v -> { if (!running) { shape = (shape + 1) % 3; applySize(); } });
        btn(row2, "Size+", v -> { if (!running && shape != SHAPE_POINT) { radius = Math.min(600, radius + 20); applySize(); } });
        btn(row2, "Size-", v -> { if (!running && shape != SHAPE_POINT) { radius = Math.max(30, radius - 20); applySize(); } });
        Button x = btn(row2, "X", v -> shutdown());
        x.setTextColor(Color.rgb(255, 110, 110));

        panelLp = new WindowManager.LayoutParams(WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.WRAP_CONTENT, type,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE, PixelFormat.TRANSLUCENT);
        panelLp.gravity = Gravity.TOP | Gravity.START;
        panelLp.x = 10; panelLp.y = 150;
        wm.addView(panel, panelLp);
        drag(hd, panelLp, panel);
    }

    void shutdown() {
        running = false;
        h.removeCallbacksAndMessages(null);
        removeAllViews();
        stopSelf();
    }

    void removeAllViews() {
        if (wm == null) return;
        for (Marker m : markers) { try { wm.removeView(m); } catch (Exception e) {} }
        markers.clear();
        if (panel != null) { try { wm.removeView(panel); } catch (Exception e) {} panel = null; }
    }

    void drag(final View v, final WindowManager.LayoutParams lp) { drag(v, lp, v); }

    void drag(final View touch, final WindowManager.LayoutParams lp, final View moved) {
        touch.setOnTouchListener(new View.OnTouchListener() {
            float sx, sy; int ox, oy;
            @Override public boolean onTouch(View view, MotionEvent e) {
                switch (e.getAction()) {
                    case MotionEvent.ACTION_DOWN: sx = e.getRawX(); sy = e.getRawY(); ox = lp.x; oy = lp.y; return true;
                    case MotionEvent.ACTION_MOVE:
                        lp.x = ox + (int) (e.getRawX() - sx); lp.y = oy + (int) (e.getRawY() - sy);
                        wm.updateViewLayout(moved, lp); return true;
                }
                return false;
            }
        });
    }

    @Override public void onDestroy() {
        running = false; h.removeCallbacksAndMessages(null);
        removeAllViews();
        super.onDestroy();
    }
    @Override public IBinder onBind(Intent i) { return null; }
}
