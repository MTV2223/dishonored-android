package ch.plum.dishonoredrecomp;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;

/**
 * On-screen Xbox-style stealth/action gamepad overlay for Dishonored:
 *   - left: floating analog stick (move), wherever the thumb drags in the lower-left area
 *   - right: dragging on free screen turns the camera (right stick); dragging while holding
 *     STRIKE (RT) or POWER (LT) also steers the camera
 *   - smart menu tap-through: short taps anywhere on free screen (not on a button) are forwarded
 *     as Windows mouse clicks so menus can be tapped directly
 *   - Dishonored XInput layout: STRIKE (RT, right hand/sword), POWER (LT, left hand/Blink),
 *     A (Jump/OK), B (Sneak/Back), X (Interact/Skip), Y (Lean), LB (Quick Wheel),
 *     RB (Block/Choke), L3 (Sprint), D-pad (Quick Slots), BACK (Journal), START (Pause)
 */
public class TouchPad extends View {
    /** Callbacks of the layout editor. */
    public interface EditListener {
        void onSelect(float radiusFraction, boolean toggle);
        void onChanged();
    }

    public interface Listener {
        void onPad(int buttons, int lt, int rt, int lx, int ly, int rx, int ry);
        void onTap(float nx, float ny);
    }

    static final int DUP = 0x0001, DDOWN = 0x0002, DLEFT = 0x0004, DRIGHT = 0x0008,
            START = 0x0010, BACK = 0x0020, L3 = 0x0040, R3 = 0x0080,
            LB = 0x0100, RB = 0x0200, A = 0x1000, B = 0x2000, X = 0x4000, Y = 0x8000;
    static final int LT = -1, RT = -2;

    static final class Btn {
        String label; final int bit; final boolean right; float fx, fy, fr; final float dfx, dfy, dfr; final int color;
        float cx, cy, r; int pointer = -1;
        boolean toggle, latched;
        Btn(String label, int bit, boolean right, float fx, float fy, float fr, int color) {
            this.label = label; this.bit = bit; this.right = right; this.fx = dfx = fx; this.fy = dfy = fy; this.fr = dfr = fr; this.color = color;
        }
    }

    private static final int GREEN = Color.rgb(96, 186, 70), RED = Color.rgb(220, 68, 56),
            BLUE = Color.rgb(78, 197, 212), YELLOW = Color.rgb(212, 163, 89),
            BRASS = Color.rgb(218, 158, 66), GREY = Color.rgb(200, 204, 212);

    private final Btn[] btns = {
            new Btn("A", A, true, 0.30f, 0.82f, 0.070f, GREEN),
            new Btn("B", B, true, 0.14f, 0.68f, 0.070f, RED),
            new Btn("X", X, true, 0.45f, 0.68f, 0.070f, BLUE),
            new Btn("Y", Y, true, 0.30f, 0.54f, 0.070f, YELLOW),
            new Btn(S.t(R.string.touch_strike), RT, true, 0.14f, 0.34f, 0.088f, BRASS),
            new Btn(S.t(R.string.touch_power), LT, true, 0.36f, 0.30f, 0.072f, BLUE),
            new Btn("RB", RB, true, 0.14f, 0.13f, 0.052f, GREY),
            new Btn("LB", LB, true, 0.36f, 0.11f, 0.052f, GREY),
            new Btn("☰", START, true, 0.62f, 0.08f, 0.046f, GREY),
            new Btn("◫", BACK, false, 0.62f, 0.08f, 0.046f, GREY),
            new Btn("L3", L3, false, 0.14f, 0.48f, 0.050f, GREY),
            new Btn("▲", DUP, false, 0.22f, 0.12f, 0.048f, GREY),
            new Btn("▼", DDOWN, false, 0.22f, 0.32f, 0.048f, GREY),
            new Btn("◀", DLEFT, false, 0.11f, 0.22f, 0.048f, GREY),
            new Btn("▶", DRIGHT, false, 0.33f, 0.22f, 0.048f, GREY),
            new Btn("", 0, false, 0.24f, 0.72f, 0.13f, GREY),   // fixed-stick base (index 15)
    };
    private final Btn stickBtn = btns[15];

    void refreshLabels() {
        for (Btn b : btns) {
            if (b.bit == RT) b.label = S.t(R.string.touch_strike);
            else if (b.bit == LT) b.label = S.t(R.string.touch_power);
        }
        invalidate();
    }

    private final Listener listener;
    private EditListener editListener;
    private boolean editMode, dragging;
    private Btn selected;
    private float dragDx, dragDy;
    private int opacityPct = 100;
    private boolean fixedStick;
    private float camSens = 1f;
    private int gyroMode;            // 0 off, 1 only while a trigger is held, 2 always
    private int gyroRx, gyroRy;
    private float gyroSmX, gyroSmY;
    private int profile = 1;
    private String editHint = "";
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG), ring = new Paint(Paint.ANTI_ALIAS_FLAG), text = new Paint(Paint.ANTI_ALIAS_FLAG);

    private int stickPointer = -1, camPointer = -1;
    private int pendingPointer = -1;
    private float pendingX0, pendingY0;
    private long pendingDownAt;
    private int fireAimPointer = -1;
    private float fireAimX, fireAimY;
    private long fireAimLast;

    private float stickX0, stickY0, stickX, stickY, camX, camY;
    private float camDx, camDy;
    private long camLast;
    private int lastButtons, lastLt, lastRt, lastLx, lastLy, lastRx, lastRy;

    public TouchPad(Context c, Listener l) {
        super(c);
        listener = l;
        ring.setStyle(Paint.Style.STROKE);
        text.setTextAlign(Paint.Align.CENTER);
        text.setTypeface(Typeface.create(Typeface.DEFAULT_BOLD, Typeface.BOLD));
        setHapticFeedbackEnabled(true);
    }

    private float stickRadius() { return fixedStick ? stickBtn.r : getHeight() * 0.13f; }
    private float tapSlop() { return Math.max(14f, getHeight() * 0.018f); }
    private boolean inStickZone(float x, float y) {
        if (fixedStick) { float dx = x - stickBtn.cx, dy = y - stickBtn.cy, rr = stickBtn.r * 1.5f; return dx * dx + dy * dy <= rr * rr; }
        return x < getWidth() * 0.42f && y > getHeight() * 0.42f;
    }

    @Override protected void onSizeChanged(int w, int h, int ow, int oh) {
        relayout();
        ring.setStrokeWidth(Math.max(2f, h * 0.004f));
    }

    private void relayout() {
        int w = getWidth(), h = getHeight();
        if (w <= 0 || h <= 0) return;
        for (Btn b : btns) { b.r = b.fr * h; b.cx = b.right ? w - b.fx * h : b.fx * h; b.cy = b.fy * h; }
    }

    // ---- layout editor ----
    void setEditListener(EditListener l) { editListener = l; }
    void setEditHint(String s) { editHint = s; invalidate(); }
    boolean isEditMode() { return editMode; }
    int getOpacityPct() { return opacityPct; }

    void setEditMode(boolean on) {
        reset();
        editMode = on;
        dragging = false;
        selected = null;
        invalidate();
    }

    void setSelectedToggle(boolean on) {
        if (selected == null || selected == stickBtn) return;
        selected.toggle = on;
        selected.latched = false;
        invalidate();
    }

    void setFixedStick(boolean on) { if (fixedStick != on) { fixedStick = on; invalidate(); } }
    void setCamSens(float s) { camSens = Math.max(0.2f, Math.min(3f, s)); }
    int getProfile() { return profile; }

    void setGyroMode(int m) {
        gyroMode = m;
        if (m == 0 && (gyroRx != 0 || gyroRy != 0)) { gyroRx = gyroRy = 0; gyroSmX = gyroSmY = 0; report(); }
    }

    /** Angular rates in rad/s: turnRight is positive when the player should turn right, lookUp when aiming up. */
    void setGyro(float turnRight, float lookUp) {
        if (gyroMode == 0 || editMode) return;
        gyroSmX = gyroSmX * 0.5f + turnRight * 0.5f;
        gyroSmY = gyroSmY * 0.5f + lookUp * 0.5f;
        float k = 0.5f * camSens;
        int nx = gyroOut(gyroSmX, k);
        int ny = gyroOut(gyroSmY, k);
        if (nx != gyroRx || ny != gyroRy) { gyroRx = nx; gyroRy = ny; report(); }
    }

    /** Skips the game's own stick dead zone (about 0.27), otherwise slow movements do nothing. */
    private static int gyroOut(float rate, float k) {
        if (Math.abs(rate) < 0.03f) return 0;
        float f = Math.max(-1f, Math.min(1f, rate * k));
        float mag = 0.28f + 0.72f * Math.abs(f);
        return clamp(Math.signum(f) * mag * 32767f);
    }

    String getGyroDebug() { return gyroRx + " " + gyroRy; }

    void selectProfile(SharedPreferences p, int n) {
        p.edit().putInt("touchprofile", Math.max(1, Math.min(3, n))).apply();
        resetLayout();
        loadLayout(p);
        invalidate();
    }

    private static String layoutKey(int p) { return p == 1 ? "touchlayout" : "touchlayout" + p; }
    private static String alphaKey(int p) { return p == 1 ? "touchalpha" : "touchalpha" + p; }

    void setOpacityPct(int pct) { opacityPct = Math.max(20, Math.min(100, pct)); invalidate(); }

    void setSelectedRadius(float fr) {
        if (selected == null) return;
        selected.fr = fr;
        selected.r = fr * getHeight();
        moveTo(selected, selected.cx, selected.cy);
        invalidate();
    }

    private void moveTo(Btn b, float x, float y) {
        float w = getWidth(), h = getHeight();
        if (w <= 0 || h <= 0) return;
        b.cx = Math.max(b.r, Math.min(w - b.r, x));
        b.cy = Math.max(b.r, Math.min(h - b.r, y));
        b.fy = b.cy / h;
        b.fx = b.right ? (w - b.cx) / h : b.cx / h;
    }

    void resetLayout() {
        for (Btn b : btns) { b.fx = b.dfx; b.fy = b.dfy; b.fr = b.dfr; b.toggle = false; b.latched = false; }
        opacityPct = 100;
        selected = null;
        relayout();
        invalidate();
    }

    void saveLayout(SharedPreferences p) {
        StringBuilder sb = new StringBuilder();
        for (Btn b : btns) sb.append(b.bit).append(',').append(b.fx).append(',').append(b.fy).append(',').append(b.fr).append(',').append(b.toggle ? 1 : 0).append(';');
        p.edit().putString(layoutKey(profile), sb.toString()).putInt(alphaKey(profile), opacityPct).apply();
    }

    void loadLayout(SharedPreferences p) {
        profile = Math.max(1, Math.min(3, p.getInt("touchprofile", 1)));
        opacityPct = Math.max(20, Math.min(100, p.getInt(alphaKey(profile), 100)));
        String s = p.getString(layoutKey(profile), "");
        if (s == null || s.isEmpty()) return;
        try {
            for (String item : s.split(";")) {
                String[] f = item.split(",");
                if (f.length != 4 && f.length != 5) continue;
                int bit = Integer.parseInt(f[0]);
                for (Btn b : btns) if (b.bit == bit) {
                    float fx = Float.parseFloat(f[1]), fy = Float.parseFloat(f[2]), fr = Float.parseFloat(f[3]);
                    if (fx >= 0f && fx <= 3f && fy >= 0f && fy <= 1f && fr >= 0.02f && fr <= 0.2f) { b.fx = fx; b.fy = fy; b.fr = fr; }
                    b.toggle = f.length == 5 && "1".equals(f[4]);
                }
            }
        } catch (RuntimeException ignored) { }
        relayout();
    }

    private boolean editTouch(MotionEvent e) {
        float x = e.getX(), y = e.getY();
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN: {
                Btn b = hit(x, y);
                dragging = b != null;
                if (b != null) {
                    selected = b; dragDx = x - b.cx; dragDy = y - b.cy;
                    if (editListener != null) editListener.onSelect(b.fr, b.toggle);
                }
                break;
            }
            case MotionEvent.ACTION_MOVE:
                if (dragging && selected != null) moveTo(selected, x - dragDx, y - dragDy);
                break;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                if (dragging && editListener != null) editListener.onChanged();
                dragging = false;
                break;
        }
        invalidate();
        return true;
    }

    private int a(int alpha) { return Math.round(alpha * opacityPct / 100f); }

    private Btn hit(float x, float y) {
        for (Btn b : btns) {
            if (b == stickBtn && !(fixedStick && editMode)) continue;
            float dx = x - b.cx, dy = y - b.cy, rr = b.r * 1.22f;
            if (dx * dx + dy * dy <= rr * rr) return b;
        }
        return null;
    }

    @Override public boolean onTouchEvent(MotionEvent e) {
        if (editMode) return editTouch(e);
        int act = e.getActionMasked(), idx = e.getActionIndex(), id = e.getPointerId(idx);
        switch (act) {
            case MotionEvent.ACTION_DOWN:
            case MotionEvent.ACTION_POINTER_DOWN: {
                float x = e.getX(idx), y = e.getY(idx);
                Btn b = hit(x, y);
                if (b != null && b.pointer < 0) {
                    b.pointer = id;
                    if (b.toggle) b.latched = !b.latched;
                    if ((b.bit == RT || b.bit == LT) && camPointer < 0 && fireAimPointer < 0) {
                        fireAimPointer = id; fireAimX = x; fireAimY = y; fireAimLast = e.getEventTime();
                    }
                    performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
                } else if (b == null) {
                    if (fixedStick && stickPointer < 0 && inStickZone(x, y)) {
                        stickPointer = id; stickX0 = stickBtn.cx; stickY0 = stickBtn.cy; stickX = x; stickY = y;
                    } else if (pendingPointer < 0) {
                        pendingPointer = id;
                        pendingX0 = x; pendingY0 = y;
                        pendingDownAt = e.getEventTime();
                    } else if (stickPointer < 0 && inStickZone(x, y)) {
                        stickPointer = id; stickX0 = stickX = x; stickY0 = stickY = y;
                    } else if (camPointer < 0 && !inStickZone(x, y)) {
                        camPointer = id; camX = x; camY = y; camDx = camDy = 0; camLast = e.getEventTime();
                    }
                }
                break;
            }
            case MotionEvent.ACTION_MOVE: {
                float slop = tapSlop();
                for (int i = 0; i < e.getPointerCount(); i++) {
                    int pid = e.getPointerId(i);
                    float x = e.getX(i), y = e.getY(i);
                    if (pid == pendingPointer) {
                        float dx = x - pendingX0, dy = y - pendingY0;
                        if (dx * dx + dy * dy >= slop * slop) {
                            pendingPointer = -1;
                            if (inStickZone(pendingX0, pendingY0) && stickPointer < 0) {
                                stickPointer = pid; stickX0 = pendingX0; stickY0 = pendingY0; stickX = x; stickY = y;
                            } else if (camPointer < 0) {
                                camPointer = pid; camX = x; camY = y; camDx = camDy = 0; camLast = e.getEventTime();
                                if (fireAimPointer >= 0) { fireAimPointer = -1; }
                            }
                        }
                    } else if (pid == stickPointer) {
                        stickX = x; stickY = y;
                    } else if (pid == camPointer) {
                        float dt = Math.max(6f, e.getEventTime() - camLast);
                        float vx = (x - camX) / dt, vy = (y - camY) / dt;
                        camDx = camDx * 0.45f + vx * 0.55f; camDy = camDy * 0.45f + vy * 0.55f;
                        camX = x; camY = y; camLast = e.getEventTime();
                    } else if (pid == fireAimPointer && camPointer < 0) {
                        float dt = Math.max(6f, e.getEventTime() - fireAimLast);
                        float vx = (x - fireAimX) / dt, vy = (y - fireAimY) / dt;
                        camDx = camDx * 0.45f + vx * 0.55f; camDy = camDy * 0.45f + vy * 0.55f;
                        fireAimX = x; fireAimY = y; fireAimLast = e.getEventTime();
                    }
                }
                break;
            }
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_POINTER_UP:
            case MotionEvent.ACTION_CANCEL:
                if (act == MotionEvent.ACTION_CANCEL) { reset(); break; }
                if (id == pendingPointer) {
                    pendingPointer = -1;
                    long held = e.getEventTime() - pendingDownAt;
                    if (held <= 260 && getWidth() > 0 && getHeight() > 0) {
                        listener.onTap(e.getX(idx) / getWidth(), e.getY(idx) / getHeight());
                    }
                }
                if (id == stickPointer) stickPointer = -1;
                if (id == camPointer) { camPointer = -1; camDx = camDy = 0; }
                if (id == fireAimPointer) { fireAimPointer = -1; if (camPointer < 0) { camDx = camDy = 0; } }
                for (Btn b : btns) if (b.pointer == id) b.pointer = -1;
                break;
        }
        report();
        invalidate();
        return true;
    }

    void reset() {
        stickPointer = camPointer = pendingPointer = fireAimPointer = -1;
        camDx = camDy = 0;
        for (Btn b : btns) { b.pointer = -1; b.latched = false; }
        report();
        invalidate();
    }

    private static int clamp(float v) { return Math.max(-32767, Math.min(32767, Math.round(v))); }

    private void report() {
        int buttons = 0, lt = 0, rt = 0, lx = 0, ly = 0, rx = 0, ry = 0;
        for (Btn b : btns) {
            if (b.pointer < 0 && !b.latched) continue;
            if (b.bit == LT) lt = 255;
            else if (b.bit == RT) rt = 255;
            else buttons |= b.bit;
        }
        if (stickPointer >= 0) {
            float r = stickRadius(), dx = (stickX - stickX0) / r, dy = (stickY - stickY0) / r;
            float len = (float) Math.hypot(dx, dy);
            if (len > 1f) { dx /= len; dy /= len; }
            lx = clamp(dx * 32767f); ly = clamp(-dy * 32767f);
        }
        if (camPointer >= 0 || fireAimPointer >= 0) {
            rx = clamp(camDx * camSens / 0.85f * 32767f); ry = clamp(-camDy * camSens / 0.85f * 32767f);
        }
        if (gyroMode == 2 || (gyroMode == 1 && (lt > 0 || rt > 0))) { rx = clamp(rx + gyroRx); ry = clamp(ry + gyroRy); }
        if (buttons != lastButtons || lt != lastLt || rt != lastRt || lx != lastLx || ly != lastLy || rx != lastRx || ry != lastRy) {
            lastButtons = buttons; lastLt = lt; lastRt = rt; lastLx = lx; lastLy = ly; lastRx = rx; lastRy = ry;
            listener.onPad(buttons, lt, rt, lx, ly, rx, ry);
        }
        if ((camPointer >= 0 || fireAimPointer >= 0) && (camDx != 0 || camDy != 0)) {
            removeCallbacks(decay); postDelayed(decay, 35);
        }
    }

    private final Runnable decay = () -> {
        if (camPointer < 0 && fireAimPointer < 0) return;
        camDx *= 0.55f; camDy *= 0.55f;
        if (Math.abs(camDx) < 0.02f && Math.abs(camDy) < 0.02f) { camDx = camDy = 0; }
        report();
    };

    @Override protected void onDraw(Canvas c) {
        float h = getHeight();
        if (editMode) c.drawColor(Color.argb(110, 0, 0, 0));
        for (Btn b : btns) {
            if (b == stickBtn) {
                if (fixedStick && editMode) {
                    boolean sel = b == selected;
                    float sw = ring.getStrokeWidth();
                    fill.setColor(Color.argb(a(46), 255, 255, 255));
                    c.drawCircle(b.cx, b.cy, b.r, fill);
                    ring.setColor(Color.argb(sel ? 255 : 150, 255, 255, 255));
                    ring.setStrokeWidth(sel ? sw * 2.5f : sw);
                    c.drawCircle(b.cx, b.cy, b.r, ring);
                    ring.setStrokeWidth(sw);
                }
                continue;
            }
            boolean on = b.pointer >= 0 || b.latched;
            fill.setColor(on ? Color.argb(a(165), Color.red(b.color), Color.green(b.color), Color.blue(b.color)) : Color.argb(a(46), 255, 255, 255));
            c.drawCircle(b.cx, b.cy, b.r, fill);
            ring.setColor(Color.argb(a(on ? 235 : 125), Color.red(b.color), Color.green(b.color), Color.blue(b.color)));
            c.drawCircle(b.cx, b.cy, b.r, ring);
            text.setColor(Color.argb(a(on ? 255 : 210), 255, 255, 255));
            text.setTextSize(h * (b.label.length() > 2 ? 0.022f : 0.038f));
            c.drawText(b.label, b.cx, b.cy + text.getTextSize() * 0.36f, text);
            if (b.toggle) {
                fill.setColor(Color.argb(a(230), 255, 255, 255));
                c.drawCircle(b.cx + b.r * 0.72f, b.cy - b.r * 0.72f, b.r * 0.15f, fill);
            }
            if (editMode) {
                boolean sel = b == selected;
                float sw = ring.getStrokeWidth();
                ring.setStrokeWidth(sel ? sw * 2.5f : sw);
                ring.setColor(Color.argb(sel ? 255 : 150, 255, 255, 255));
                c.drawCircle(b.cx, b.cy, b.r + sw * 2f, ring);
                ring.setStrokeWidth(sw);
            }
        }
        if (editMode) {
            text.setColor(Color.WHITE);
            text.setTextSize(h * 0.034f);
            c.drawText(editHint, getWidth() / 2f, h * 0.12f, text);
            return;
        }
        if (stickPointer >= 0) {
            float r = stickRadius();
            fill.setColor(Color.argb(40, 255, 255, 255)); c.drawCircle(stickX0, stickY0, r, fill);
            ring.setColor(Color.argb(140, 255, 255, 255)); c.drawCircle(stickX0, stickY0, r, ring);
            float dx = stickX - stickX0, dy = stickY - stickY0, len = (float) Math.hypot(dx, dy);
            if (len > r) { dx = dx / len * r; dy = dy / len * r; }
            fill.setColor(Color.argb(150, 255, 255, 255)); c.drawCircle(stickX0 + dx, stickY0 + dy, r * 0.42f, fill);
        } else {
            float r = stickRadius() * 0.85f, cx = fixedStick ? stickBtn.cx : h * 0.25f, cy = fixedStick ? stickBtn.cy : h * 0.78f;
            ring.setColor(Color.argb(55, 255, 255, 255)); c.drawCircle(cx, cy, r, ring);
            fill.setColor(Color.argb(45, 255, 255, 255)); c.drawCircle(cx, cy, r * 0.35f, fill);
        }
    }
}
