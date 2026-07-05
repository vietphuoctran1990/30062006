package com.kids.catchfruit;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import android.media.AudioManager;
import android.media.ToneGenerator;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.Locale;
import java.util.Random;

/**
 * Game "Hứng Trái Cây" cho bé: di chuyển giỏ bằng nút trái/phải trên điều
 * khiển tivi để hứng trái cây rơi xuống. Nhấn OK để bắt đầu / chơi lại.
 */
public class GameView extends View {

    private static final int STATE_START = 0;
    private static final int STATE_PLAYING = 1;
    private static final int STATE_OVER = 2;

    private static final String[] FRUITS = {
            "🍎", // 🍎
            "🍌", // 🍌
            "🍊", // 🍊
            "🍉", // 🍉
            "🍇", // 🍇
            "🍓", // 🍓
            "🍍", // 🍍
            "🥝", // 🥝
    };

    private static final String BASKET = "🧺";   // 🧺
    private static final String HEART = "❤️";    // ❤️
    private static final String STAR = "⭐";           // ⭐
    private static final String TROPHY = "🏆";   // 🏆

    private static final String[] CHEERS = {
            "Giỏi quá! 👏",
            "Tuyệt vời! 🌟",
            "Siêu quá! 🚀",
            "Bé giỏi lắm! 💖",
    };

    private int state = STATE_START;
    private final Random rnd = new Random();

    private static class Fruit {
        float x, y, speed;
        String emoji;
    }

    private final ArrayList<Fruit> fruits = new ArrayList<>();

    private float basketX = -1f;
    private boolean movingLeft, movingRight;

    private int score, hearts, highScore;
    private boolean newRecord;
    private float spawnTimer;
    private long lastFrameNs;

    private float cheerTimer;
    private String cheerText = "";
    private float flashTimer;
    private float cloudShift;

    private ToneGenerator tone;
    private final SharedPreferences prefs;

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private LinearGradient skyGradient;

    public GameView(Context context) {
        super(context);
        setFocusable(true);
        setFocusableInTouchMode(true);
        prefs = context.getSharedPreferences("game", Context.MODE_PRIVATE);
        highScore = prefs.getInt("high", 0);
        try {
            tone = new ToneGenerator(AudioManager.STREAM_MUSIC, 85);
        } catch (Exception ignored) {
            tone = null;
        }
    }

    void onGamePause() {
        // Đang chơi mà rời app thì quay về màn hình bắt đầu cho công bằng
        if (state == STATE_PLAYING) {
            state = STATE_START;
        }
    }

    private void beep(int toneType, int durationMs) {
        if (tone != null) {
            try {
                tone.startTone(toneType, durationMs);
            } catch (Exception ignored) {
            }
        }
    }

    private void startGame() {
        score = 0;
        hearts = 3;
        newRecord = false;
        fruits.clear();
        spawnTimer = 0f;
        cheerTimer = 0f;
        flashTimer = 0f;
        basketX = getWidth() / 2f;
        state = STATE_PLAYING;
        beep(ToneGenerator.TONE_PROP_ACK, 120);
    }

    private void gameOver() {
        state = STATE_OVER;
        if (score > highScore) {
            highScore = score;
            newRecord = true;
            prefs.edit().putInt("high", highScore).apply();
        }
        beep(ToneGenerator.TONE_SUP_ERROR, 400);
    }

    // ------------------------------------------------------------------
    // Điều khiển bằng remote tivi
    // ------------------------------------------------------------------

    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        switch (keyCode) {
            case KeyEvent.KEYCODE_DPAD_LEFT:
                movingLeft = true;
                return true;
            case KeyEvent.KEYCODE_DPAD_RIGHT:
                movingRight = true;
                return true;
            case KeyEvent.KEYCODE_DPAD_CENTER:
            case KeyEvent.KEYCODE_ENTER:
            case KeyEvent.KEYCODE_NUMPAD_ENTER:
            case KeyEvent.KEYCODE_BUTTON_A:
                if (state != STATE_PLAYING) {
                    startGame();
                }
                return true;
            case KeyEvent.KEYCODE_BACK:
                if (state == STATE_PLAYING) {
                    // Nút Back khi đang chơi: về màn hình bắt đầu thay vì thoát
                    state = STATE_START;
                    movingLeft = movingRight = false;
                    return true;
                }
                return super.onKeyDown(keyCode, event);
        }
        return super.onKeyDown(keyCode, event);
    }

    @Override
    public boolean onKeyUp(int keyCode, KeyEvent event) {
        if (keyCode == KeyEvent.KEYCODE_DPAD_LEFT) {
            movingLeft = false;
            return true;
        }
        if (keyCode == KeyEvent.KEYCODE_DPAD_RIGHT) {
            movingRight = false;
            return true;
        }
        return super.onKeyUp(keyCode, event);
    }

    // Hỗ trợ thêm màn hình cảm ứng (nếu cài trên điện thoại)
    @Override
    public boolean onTouchEvent(MotionEvent event) {
        if (event.getAction() == MotionEvent.ACTION_DOWN && state != STATE_PLAYING) {
            startGame();
            return true;
        }
        if (state == STATE_PLAYING) {
            basketX = event.getX();
            return true;
        }
        return super.onTouchEvent(event);
    }

    // ------------------------------------------------------------------
    // Vòng lặp game
    // ------------------------------------------------------------------

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        if (basketX < 0) {
            basketX = w / 2f;
        }
        skyGradient = new LinearGradient(0, 0, 0, h,
                0xFF7EC8F5, 0xFFD8F3FF, Shader.TileMode.CLAMP);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        int w = getWidth();
        int h = getHeight();
        if (w == 0 || h == 0) {
            postInvalidateOnAnimation();
            return;
        }

        long now = System.nanoTime();
        float dt = lastFrameNs == 0 ? 0f : Math.min(0.05f, (now - lastFrameNs) / 1_000_000_000f);
        lastFrameNs = now;

        cloudShift += dt * w * 0.015f;
        if (cheerTimer > 0) cheerTimer -= dt;
        if (flashTimer > 0) flashTimer -= dt;

        if (state == STATE_PLAYING) {
            update(dt, w, h);
        }

        drawBackground(canvas, w, h);

        if (state == STATE_PLAYING) {
            drawPlaying(canvas, w, h);
        } else if (state == STATE_START) {
            drawStartScreen(canvas, w, h);
        } else {
            drawGameOver(canvas, w, h);
        }

        postInvalidateOnAnimation();
    }

    private void update(float dt, int w, int h) {
        // Di chuyển giỏ
        float basketSpeed = w * 0.62f;
        if (movingLeft) basketX -= basketSpeed * dt;
        if (movingRight) basketX += basketSpeed * dt;
        float margin = h * 0.08f;
        if (basketX < margin) basketX = margin;
        if (basketX > w - margin) basketX = w - margin;

        // Sinh trái cây mới, càng nhiều điểm rơi càng dày
        spawnTimer -= dt;
        if (spawnTimer <= 0) {
            float interval = Math.max(0.55f, 1.35f - score * 0.018f);
            spawnTimer = interval * (0.7f + rnd.nextFloat() * 0.6f);
            Fruit f = new Fruit();
            f.emoji = FRUITS[rnd.nextInt(FRUITS.length)];
            f.x = margin + rnd.nextFloat() * (w - 2 * margin);
            float base = h * 0.16f + Math.min(score, 60) * h * 0.0035f;
            f.speed = base * (0.85f + rnd.nextFloat() * 0.4f);
            f.y = -h * 0.05f;
            fruits.add(f);
        }

        // Rơi + va chạm
        float catchY = h * 0.86f;
        float catchHalfW = h * 0.10f;
        Iterator<Fruit> it = fruits.iterator();
        while (it.hasNext()) {
            Fruit f = it.next();
            f.y += f.speed * dt;
            boolean caught = f.y >= catchY - h * 0.05f && f.y <= catchY + h * 0.06f
                    && Math.abs(f.x - basketX) <= catchHalfW;
            if (caught) {
                it.remove();
                score++;
                beep(ToneGenerator.TONE_PROP_BEEP, 60);
                if (score % 10 == 0) {
                    cheerText = CHEERS[rnd.nextInt(CHEERS.length)];
                    cheerTimer = 1.6f;
                    beep(ToneGenerator.TONE_PROP_ACK, 150);
                }
            } else if (f.y > h + h * 0.06f) {
                it.remove();
                hearts--;
                flashTimer = 0.35f;
                beep(ToneGenerator.TONE_PROP_NACK, 150);
                if (hearts <= 0) {
                    gameOver();
                    return;
                }
            }
        }
    }

    // ------------------------------------------------------------------
    // Vẽ
    // ------------------------------------------------------------------

    private void drawBackground(Canvas canvas, int w, int h) {
        // Bầu trời
        paint.setShader(skyGradient);
        canvas.drawRect(0, 0, w, h, paint);
        paint.setShader(null);

        // Mây trôi
        paint.setColor(Color.WHITE);
        paint.setAlpha(235);
        for (int i = 0; i < 3; i++) {
            float cx = ((cloudShift * (0.6f + i * 0.25f)) + i * w / 3f) % (w + w * 0.3f) - w * 0.15f;
            float cy = h * (0.10f + i * 0.07f);
            float r = h * 0.045f;
            canvas.drawCircle(cx, cy, r * 1.3f, paint);
            canvas.drawCircle(cx - r * 1.4f, cy + r * 0.4f, r, paint);
            canvas.drawCircle(cx + r * 1.4f, cy + r * 0.4f, r, paint);
        }
        paint.setAlpha(255);

        // Bãi cỏ
        paint.setColor(0xFF66BB6A);
        canvas.drawRect(0, h * 0.94f, w, h, paint);
        paint.setColor(0xFF81C784);
        canvas.drawRect(0, h * 0.94f, w, h * 0.955f, paint);
    }

    private void drawPlaying(Canvas canvas, int w, int h) {
        // Trái cây
        textPaint.setTextAlign(Paint.Align.CENTER);
        textPaint.setTextSize(h * 0.085f);
        for (Fruit f : fruits) {
            canvas.drawText(f.emoji, f.x, f.y, textPaint);
        }

        // Giỏ
        textPaint.setTextSize(h * 0.13f);
        canvas.drawText(BASKET, basketX, h * 0.92f, textPaint);

        // Điểm
        textPaint.setTextAlign(Paint.Align.LEFT);
        textPaint.setTextSize(h * 0.065f);
        textPaint.setColor(0xFF1B4965);
        textPaint.setFakeBoldText(true);
        canvas.drawText(STAR + " " + score, w * 0.03f, h * 0.10f, textPaint);

        // Tim
        textPaint.setTextAlign(Paint.Align.RIGHT);
        StringBuilder lives = new StringBuilder();
        for (int i = 0; i < hearts; i++) lives.append(HEART);
        canvas.drawText(lives.toString(), w * 0.97f, h * 0.10f, textPaint);
        textPaint.setFakeBoldText(false);

        // Lời khen
        if (cheerTimer > 0 && cheerText.length() > 0) {
            textPaint.setTextAlign(Paint.Align.CENTER);
            textPaint.setTextSize(h * 0.075f);
            textPaint.setColor(0xFFE65100);
            textPaint.setFakeBoldText(true);
            canvas.drawText(cheerText, w / 2f, h * 0.32f, textPaint);
            textPaint.setFakeBoldText(false);
        }

        // Nháy đỏ khi rơi mất trái cây
        if (flashTimer > 0) {
            paint.setColor(Color.RED);
            paint.setAlpha((int) (110 * (flashTimer / 0.35f)));
            canvas.drawRect(0, 0, w, h, paint);
            paint.setAlpha(255);
        }
        textPaint.setColor(Color.BLACK);
    }

    private void drawCenteredPanel(Canvas canvas, int w, int h) {
        paint.setColor(Color.WHITE);
        paint.setAlpha(215);
        RectF panel = new RectF(w * 0.14f, h * 0.14f, w * 0.86f, h * 0.86f);
        canvas.drawRoundRect(panel, h * 0.05f, h * 0.05f, paint);
        paint.setAlpha(255);
    }

    private void drawStartScreen(Canvas canvas, int w, int h) {
        drawCenteredPanel(canvas, w, h);

        textPaint.setTextAlign(Paint.Align.CENTER);
        textPaint.setFakeBoldText(true);
        textPaint.setColor(0xFFD84315);
        textPaint.setTextSize(h * 0.10f);
        canvas.drawText("🍎 Hứng Trái Cây 🍌", w / 2f, h * 0.30f, textPaint);

        textPaint.setFakeBoldText(false);
        textPaint.setColor(0xFF37474F);
        textPaint.setTextSize(h * 0.048f);
        canvas.drawText("Dùng nút ◀ ▶ trên điều khiển để di chuyển giỏ", w / 2f, h * 0.44f, textPaint);
        canvas.drawText("Hứng thật nhiều trái cây, đừng để rơi nhé!", w / 2f, h * 0.52f, textPaint);

        if (highScore > 0) {
            textPaint.setColor(0xFF6A1B9A);
            canvas.drawText(TROPHY + " Kỷ lục: " + highScore, w / 2f, h * 0.62f, textPaint);
        }

        // Chữ "Nhấn OK" nhấp nháy
        float blink = (float) (0.6 + 0.4 * Math.sin(System.nanoTime() / 3.0e8));
        textPaint.setColor(0xFF2E7D32);
        textPaint.setAlpha((int) (255 * blink));
        textPaint.setFakeBoldText(true);
        textPaint.setTextSize(h * 0.062f);
        canvas.drawText("Nhấn OK để bắt đầu", w / 2f, h * 0.76f, textPaint);
        textPaint.setAlpha(255);
        textPaint.setFakeBoldText(false);
        textPaint.setColor(Color.BLACK);
    }

    private void drawGameOver(Canvas canvas, int w, int h) {
        drawCenteredPanel(canvas, w, h);

        textPaint.setTextAlign(Paint.Align.CENTER);
        textPaint.setFakeBoldText(true);
        textPaint.setColor(0xFF1565C0);
        textPaint.setTextSize(h * 0.09f);
        canvas.drawText("Hết lượt rồi! 🎈", w / 2f, h * 0.30f, textPaint);

        textPaint.setColor(0xFFD84315);
        textPaint.setTextSize(h * 0.07f);
        canvas.drawText(String.format(Locale.getDefault(),
                "Bé hứng được %d trái cây %s", score, STAR), w / 2f, h * 0.45f, textPaint);

        textPaint.setFakeBoldText(false);
        textPaint.setTextSize(h * 0.05f);
        if (newRecord) {
            textPaint.setColor(0xFF6A1B9A);
            canvas.drawText(TROPHY + " Kỷ lục mới! Bé giỏi quá!", w / 2f, h * 0.57f, textPaint);
        } else if (highScore > 0) {
            textPaint.setColor(0xFF546E7A);
            canvas.drawText(TROPHY + " Kỷ lục: " + highScore, w / 2f, h * 0.57f, textPaint);
        }

        float blink = (float) (0.6 + 0.4 * Math.sin(System.nanoTime() / 3.0e8));
        textPaint.setColor(0xFF2E7D32);
        textPaint.setAlpha((int) (255 * blink));
        textPaint.setFakeBoldText(true);
        textPaint.setTextSize(h * 0.062f);
        canvas.drawText("Nhấn OK để chơi lại", w / 2f, h * 0.74f, textPaint);
        textPaint.setAlpha(255);
        textPaint.setFakeBoldText(false);
        textPaint.setColor(Color.BLACK);
    }
}
