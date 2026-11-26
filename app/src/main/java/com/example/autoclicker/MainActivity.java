package com.example.autoclicker;

import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.text.Editable;
import android.text.TextWatcher;
import android.widget.*;
import java.util.ArrayList;

public class MainActivity extends Activity {
    final ArrayList<EditText> mins = new ArrayList<>(), maxs = new ArrayList<>();
    LinearLayout pointsBox;
    SharedPreferences sp;
    boolean rebuilding = false;

    int getInt(EditText e, int fb) {
        try { return Integer.parseInt(e.getText().toString().trim()); } catch (Exception x) { return fb; }
    }

    void buildPointRows(int n, String[] initMin, String[] initMax) {
        ArrayList<String> oldMin = new ArrayList<>(), oldMax = new ArrayList<>();
        for (EditText e : mins) oldMin.add(e.getText().toString());
        for (EditText e : maxs) oldMax.add(e.getText().toString());
        mins.clear(); maxs.clear(); pointsBox.removeAllViews();
        for (int i = 0; i < n; i++) {
            TextView t = new TextView(this);
            t.setText("Point " + (i + 1) + " - delay after it (ms): min / max  (empty = default range)");
            pointsBox.addView(t);
            LinearLayout row = new LinearLayout(this);
            EditText mn = new EditText(this); mn.setInputType(android.text.InputType.TYPE_CLASS_NUMBER); mn.setHint("min");
            EditText mx = new EditText(this); mx.setInputType(android.text.InputType.TYPE_CLASS_NUMBER); mx.setHint("max");
            if (initMin != null && i < initMin.length) mn.setText(initMin[i]);
            else if (i < oldMin.size()) mn.setText(oldMin.get(i));
            if (initMax != null && i < initMax.length) mx.setText(initMax[i]);
            else if (i < oldMax.size()) mx.setText(oldMax.get(i));
            row.addView(mn, new LinearLayout.LayoutParams(0, -2, 1));
            row.addView(mx, new LinearLayout.LayoutParams(0, -2, 1));
            pointsBox.addView(row);
            mins.add(mn); maxs.add(mx);
        }
    }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        sp = getSharedPreferences("p", MODE_PRIVATE);
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setPadding(48, 48, 48, 48);
        ScrollView sv = new ScrollView(this);
        TextView t = new TextView(this);
        t.setText("1) Enable the Auto Clicker accessibility service\n2) Allow display over other apps\n3) Set the delay ranges and area shape, then start the floating panel\n4) Drag the markers, press Start. X closes and hides everything.");
        l.addView(t);
        Button a = new Button(this); a.setText("1. Accessibility settings");
        a.setOnClickListener(v -> startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)));
        l.addView(a);
        Button o = new Button(this); o.setText("2. Overlay permission");
        o.setOnClickListener(v -> startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + getPackageName()))));
        l.addView(o);
        TextView iv = new TextView(this); iv.setText("Default delay between clicks, random in range (ms): min / max"); l.addView(iv);
        LinearLayout row = new LinearLayout(this);
        final EditText e = new EditText(this); e.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
        e.setText(String.valueOf(sp.getInt("minDelay", 500)));
        final EditText e2 = new EditText(this); e2.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
        e2.setText(String.valueOf(sp.getInt("maxDelay", 1000)));
        row.addView(e, new LinearLayout.LayoutParams(0, -2, 1)); row.addView(e2, new LinearLayout.LayoutParams(0, -2, 1));
        l.addView(row);

        TextView cv = new TextView(this); cv.setText("Number of points:"); l.addView(cv);
        final EditText cnt = new EditText(this); cnt.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
        l.addView(cnt);
        TextView pv = new TextView(this);
        pv.setText("Each point gets its own min and max fields; the pause after that point is random inside its range. Point 1's row is the pause after point 1, point 2's after point 2, and the last point's pause comes before the sequence restarts. Leave both fields of a row empty to use the default range for that point.");
        l.addView(pv);
        pointsBox = new LinearLayout(this); pointsBox.setOrientation(LinearLayout.VERTICAL);
        l.addView(pointsBox);

        // initial per-point values: saved per-point fields, or migrate the old typed delay list
        String[] initMin = null, initMax = null;
        String sMin = sp.getString("perMin", null);
        if (sMin != null) {
            initMin = sMin.split(",", -1);
            initMax = sp.getString("perMax", "").split(",", -1);
        } else {
            String old = sp.getString("perDelays", "");
            if (!old.trim().isEmpty()) {
                String[] parts = old.split(",");
                initMin = new String[parts.length]; initMax = new String[parts.length];
                for (int i = 0; i < parts.length; i++) {
                    String p = parts[i].trim();
                    if (p.contains("-")) { String[] ab = p.split("-"); initMin[i] = ab[0].trim(); initMax[i] = ab[1].trim(); }
                    else { initMin[i] = p; initMax[i] = p; }
                }
            }
        }
        int initCount = sp.getInt("numPoints", initMin != null ? initMin.length : 3);
        initCount = Math.max(1, Math.min(20, initCount));
        cnt.setText(String.valueOf(initCount));
        buildPointRows(initCount, initMin, initMax);

        cnt.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b2, int c) {}
            @Override public void onTextChanged(CharSequence s, int a, int b2, int c) {}
            @Override public void afterTextChanged(Editable s) {
                if (rebuilding) return;
                int n = getInt(cnt, 0);
                if (n >= 1 && n <= 20 && n != mins.size()) buildPointRows(n, null, null);
            }
        });

        TextView sh = new TextView(this); sh.setText("Click area shape:"); l.addView(sh);
        final RadioGroup rg = new RadioGroup(this);
        String[] names = {"Exact point", "Square area", "Circle area"};
        for (int i = 0; i < 3; i++) { RadioButton rb = new RadioButton(this); rb.setText(names[i]); rb.setId(100 + i); rg.addView(rb); }
        rg.check(100 + sp.getInt("shape", 0));
        l.addView(rg);
        TextView hint = new TextView(this);
        hint.setText("In the floating panel: +pt / -pt add or remove points (clicked in order 1,2,3 then the sequence restarts), Size+ / Size- resize the area, Shape cycles point/square/circle, :: moves the panel, X stops and hides the whole overlay. Drag each numbered marker where you want it.");
        l.addView(hint);
        Button s = new Button(this); s.setText("3. Start floating panel");
        s.setOnClickListener(v -> {
            int mn = 500, mx = 1000;
            try { mn = Math.max(50, Integer.parseInt(e.getText().toString())); } catch (Exception x) {}
            try { mx = Math.max(mn, Integer.parseInt(e2.getText().toString())); } catch (Exception x) { mx = Math.max(mn, 1000); }
            StringBuilder sbMin = new StringBuilder(), sbMax = new StringBuilder();
            for (int i = 0; i < mins.size(); i++) {
                if (i > 0) { sbMin.append(','); sbMax.append(','); }
                sbMin.append(mins.get(i).getText().toString().trim());
                sbMax.append(maxs.get(i).getText().toString().trim());
            }
            int np = Math.max(1, Math.min(20, getInt(cnt, mins.size() > 0 ? mins.size() : 3)));
            sp.edit().putInt("minDelay", mn).putInt("maxDelay", mx)
                    .putString("perMin", sbMin.toString())
                    .putString("perMax", sbMax.toString())
                    .putInt("numPoints", np)
                    .putInt("shape", rg.getCheckedRadioButtonId() - 100).apply();
            if (!Settings.canDrawOverlays(this)) { Toast.makeText(this, "Allow overlay permission first", Toast.LENGTH_LONG).show(); return; }
            if (ClickService.instance == null) { Toast.makeText(this, "Enable the accessibility service first", Toast.LENGTH_LONG).show(); return; }
            stopService(new Intent(this, FloatingService.class));
            startService(new Intent(this, FloatingService.class));
            moveTaskToBack(true);
        });
        l.addView(s);
        sv.addView(l); setContentView(sv);
    }
}
