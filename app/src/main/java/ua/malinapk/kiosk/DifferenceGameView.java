package ua.malinapk.kiosk;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;
import android.view.MotionEvent;
import android.view.View;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.util.ArrayList;

/** One touchscreen round. All game data is shipped offline in assets/Games/Differences. */
final class DifferenceGameView extends View {
    static final String ASSET_DIR = "Games/Differences/";
    static final int CORRECT = 1, REPEAT = 0, MISS = -1;
    interface Listener { void onAnswer(int result, int found, int total); }

    static final class Region {
        final float x, y, rx, ry, angle;
        Region(JSONArray a) throws Exception {
            if (a.length() != 4 && a.length() != 5) throw new IllegalArgumentException("region");
            x = (float) a.getDouble(0);
            y = (float) a.getDouble(1);
            rx = (float) a.getDouble(2);
            ry = (float) a.getDouble(3);
            angle = a.length() == 5 ? (float) a.getDouble(4) : 0f;
            if (!finite(x) || !finite(y) || !finite(rx)
                    || !finite(ry) || !finite(angle) || rx <= 0 || ry <= 0)
                throw new IllegalArgumentException("invalid region");
        }
        private static boolean finite(float v) { return !Float.isNaN(v) && !Float.isInfinite(v); }
        double distance(float px, float py, float minRadius) {
            double cos = Math.cos(angle), sin = Math.sin(angle);
            double dx = px - x, dy = py - y;
            double u = (dx * cos + dy * sin) / Math.max(rx + 8f, minRadius);
            double v = (-dx * sin + dy * cos) / Math.max(ry + 8f, minRadius);
            return u * u + v * v;
        }
    }

    static final class Level {
        final String title, image;
        final int panelWidth, panelHeight;
        final Region[][] differences;
        Level(JSONObject o, int w, int h) throws Exception {
            title = o.getString("title");
            image = o.getString("image");
            if (!image.matches("pair-[0-9]+\\.webp")) throw new IllegalArgumentException("image");
            panelWidth = w;
            panelHeight = h;
            JSONArray items = o.getJSONArray("differences");
            if (items.length() != 5) throw new IllegalArgumentException("Expected exactly five differences");
            differences = new Region[items.length()][];
            for (int i = 0; i < items.length(); i++) {
                JSONArray group = items.getJSONArray(i);
                if (group.length() == 0) throw new IllegalArgumentException("Empty difference");
                differences[i] = new Region[group.length()];
                for (int j = 0; j < group.length(); j++) {
                    Region region = new Region(group.getJSONArray(j));
                    if (region.x < 0 || region.x > w || region.y < 0 || region.y > h)
                        throw new IllegalArgumentException("Difference outside its picture");
                    differences[i][j] = region;
                }
            }
        }
        int hit(float x, float y, float minRadius) {
            int best = -1;
            double nearest = 1.00001;
            for (int i = 0; i < differences.length; i++) {
                for (Region region : differences[i]) {
                    double d = region.distance(x, y, minRadius);
                    if (d < nearest) { nearest = d; best = i; }
                }
            }
            return best;
        }
    }

    static ArrayList<Level> readLevels(Context context) throws Exception {
        JSONObject manifest;
        try (InputStream in = context.getAssets().open(ASSET_DIR + "levels.json");
             ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            byte[] buffer = new byte[4096];
            int size;
            while ((size = in.read(buffer)) != -1) out.write(buffer, 0, size);
            manifest = new JSONObject(out.toString("UTF-8"));
        }
        if (manifest.getInt("schemaVersion") != 1) throw new IllegalArgumentException("schemaVersion");
        int w = manifest.getInt("panelWidth"), h = manifest.getInt("panelHeight");
        if (w <= 0 || h <= 0) throw new IllegalArgumentException("picture dimensions");
        JSONArray all = manifest.getJSONArray("levels");
        if (all.length() != 5) throw new IllegalArgumentException("Expected five levels");
        ArrayList<Level> result = new ArrayList<>();
        for (int i = 0; i < all.length(); i++) result.add(new Level(all.getJSONObject(i), w, h));
        return result;
    }

    private final Level level;
    private final Listener listener;
    private final Bitmap bitmap;
    private final Rect[] source = new Rect[2];
    private final RectF[] pictures = {new RectF(), new RectF()};
    private final boolean[] found;
    private int count, wrongSide = -1, pressedSide = -1;
    private float wrongX, wrongY;
    private float scale;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Runnable clearWrong = () -> { wrongSide = -1; invalidate(); };

    DifferenceGameView(Context context, Level level, Listener listener) throws Exception {
        super(context);
        this.level = level;
        this.listener = listener;
        found = new boolean[level.differences.length];
        try (InputStream in = context.getAssets().open(ASSET_DIR + level.image)) {
            bitmap = BitmapFactory.decodeStream(in);
        }
        if (bitmap == null || bitmap.getWidth() != level.panelWidth * 2 || bitmap.getHeight() != level.panelHeight)
            throw new IllegalArgumentException("Unexpected picture dimensions: " + level.image);
        int half = bitmap.getWidth() / 2;
        source[0] = new Rect(0, 0, half, bitmap.getHeight());
        source[1] = new Rect(half, 0, bitmap.getWidth(), bitmap.getHeight());
        setClickable(true);
        setContentDescription("Знайди відмінності. " + level.title + ". Натискай на будь-яку з двох картинок.");
    }

    private float dp(float value) { return value * getResources().getDisplayMetrics().density; }

    @Override protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        float gap = dp(10);
        if (w <= gap || h <= gap) {
            scale = 0;
            for (RectF rect : pictures) rect.setEmpty();
            return;
        }
        boolean horizontal = w >= h;
        scale = horizontal
                ? Math.min((w - gap) / (2f * level.panelWidth), h / (float) level.panelHeight)
                : Math.min(w / (float) level.panelWidth, (h - gap) / (2f * level.panelHeight));
        if (scale <= 0) return;
        float pw = level.panelWidth * scale, ph = level.panelHeight * scale;
        if (horizontal) {
            float x = (w - pw * 2 - gap) / 2, y = (h - ph) / 2;
            pictures[0].set(x, y, x + pw, y + ph);
            pictures[1].set(x + pw + gap, y, x + pw * 2 + gap, y + ph);
        } else {
            float x = (w - pw) / 2, y = (h - ph * 2 - gap) / 2;
            pictures[0].set(x, y, x + pw, y + ph);
            pictures[1].set(x, y + ph + gap, x + pw, y + ph * 2 + gap);
        }
    }

    @Override protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        if (scale <= 0) return;
        for (int side = 0; side < 2; side++) {
            RectF rect = pictures[side];
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(Color.WHITE);
            canvas.drawBitmap(bitmap, source[side], rect, paint);
            canvas.save();
            canvas.clipRect(rect);
            canvas.translate(rect.left, rect.top);
            canvas.scale(scale, scale);
            for (int i = 0; i < found.length; i++) if (found[i]) drawCorrect(canvas, level.differences[i][0]);
            if (wrongSide == side) drawWrong(canvas);
            canvas.restore();
        }
    }

    private void drawCorrect(Canvas canvas, Region region) {
        float stroke = Math.max(4f, dp(2.7f) / scale);
        canvas.save();
        canvas.rotate((float) Math.toDegrees(region.angle), region.x, region.y);
        paint.setStyle(Paint.Style.STROKE);
        // White border keeps the green circle legible against dark forest or light snow.
        paint.setColor(Color.WHITE);
        paint.setStrokeWidth(stroke * 1.75f);
        canvas.drawOval(region.x - region.rx, region.y - region.ry, region.x + region.rx, region.y + region.ry, paint);
        paint.setColor(0xFF159759);
        paint.setStrokeWidth(stroke);
        canvas.drawOval(region.x - region.rx, region.y - region.ry, region.x + region.rx, region.y + region.ry, paint);
        canvas.restore();
        float badge = Math.max(13f, dp(10) / scale);
        float bx = Math.max(badge, Math.min(level.panelWidth - badge, region.x + region.rx * .65f));
        float by = Math.max(badge, Math.min(level.panelHeight - badge, region.y - region.ry * .65f));
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(0xFF159759);
        canvas.drawCircle(bx, by, badge, paint);
        paint.setStyle(Paint.Style.STROKE);
        paint.setColor(Color.WHITE);
        paint.setStrokeWidth(stroke * .55f);
        canvas.drawCircle(bx, by, badge, paint);
        paint.setStrokeCap(Paint.Cap.ROUND);
        canvas.drawLine(bx - badge * .4f, by, bx - badge * .1f, by + badge * .3f, paint);
        canvas.drawLine(bx - badge * .1f, by + badge * .3f, bx + badge * .5f, by - badge * .4f, paint);
    }

    private void drawWrong(Canvas canvas) {
        float r = Math.max(17f, dp(12) / scale);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(0xFFFFF0F0);
        canvas.drawCircle(wrongX, wrongY, r, paint);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(Math.max(3f, dp(2) / scale));
        paint.setColor(0xFFC62535);
        paint.setStrokeCap(Paint.Cap.ROUND);
        canvas.drawCircle(wrongX, wrongY, r, paint);
        canvas.drawLine(wrongX - r * .45f, wrongY - r * .45f, wrongX + r * .45f, wrongY + r * .45f, paint);
        canvas.drawLine(wrongX + r * .45f, wrongY - r * .45f, wrongX - r * .45f, wrongY + r * .45f, paint);
    }

    private int sideAt(float x, float y) {
        for (int side = 0; side < 2; side++) if (pictures[side].contains(x, y)) return side;
        return -1;
    }

    @Override public boolean onTouchEvent(MotionEvent event) {
        if (!isEnabled() || scale <= 0) return false;
        int side = sideAt(event.getX(), event.getY());
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                pressedSide = side;
                return side >= 0;
            case MotionEvent.ACTION_MOVE:
                return pressedSide >= 0;
            case MotionEvent.ACTION_CANCEL:
                pressedSide = -1;
                return true;
            case MotionEvent.ACTION_UP:
                int pressed = pressedSide;
                pressedSide = -1;
                if (side >= 0 && side == pressed) {
                    performClick();
                    answer(side, (event.getX() - pictures[side].left) / scale,
                            (event.getY() - pictures[side].top) / scale);
                }
                return pressed >= 0;
            default:
                return pressedSide >= 0;
        }
    }
    @Override public boolean performClick() { super.performClick(); return true; }

    private void answer(int side, float x, float y) {
        if (count == found.length) return;
        removeCallbacks(clearWrong);
        wrongSide = -1;
        int i = level.hit(x, y, dp(20) / scale);
        if (i >= 0) {
            if (found[i]) listener.onAnswer(REPEAT, count, found.length);
            else {
                found[i] = true;
                count++;
                listener.onAnswer(CORRECT, count, found.length);
            }
        } else {
            wrongSide = side;
            wrongX = x;
            wrongY = y;
            listener.onAnswer(MISS, count, found.length);
            postDelayed(clearWrong, 750);
        }
        invalidate();
    }

    @Override protected void onDetachedFromWindow() {
        removeCallbacks(clearWrong);
        super.onDetachedFromWindow();
    }
}
