package app.verity.cartoonblocks;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;
import android.media.AudioManager;
import android.media.ToneGenerator;
import android.view.MotionEvent;
import android.view.View;

import java.util.Random;

/** Offline falling-block game rendered with the face-free tile crops in tile_atlas.jpg. */
public final class GameView extends View {
    private static final int C = 10, ROWS = 20, TILE = 56;
    private static final int[][][] SHAPES = {
        {{1,1,1,1}}, {{1,1},{1,1}}, {{0,1,0},{1,1,1}},
        {{0,1,1},{1,1,0}}, {{1,1,0},{0,1,1}},
        {{1,0,0},{1,1,1}}, {{0,0,1},{1,1,1}}
    };
    // Atlas order: green, red, orange, yellow, blue, pink, purple.
    private static final int[] TEXTURE_FOR_PIECE = {1, 3, 6, 0, 5, 4, 2};
    private static final int[] FALLBACK = {
        0xFFFF454C,0xFFFFE34E,0xFFB36BFF,0xFF65D96C,
        0xFFFF75C8,0xFF5595F4,0xFFFF941D
    };

    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Rect source = new Rect();
    private final Random random = new Random();
    private final ToneGenerator sound = new ToneGenerator(AudioManager.STREAM_MUSIC, 35);
    private final int[][] board = new int[ROWS][C];
    private final RectF[] controls = new RectF[5];
    private Bitmap atlas;
    private Piece current, next;
    private int score, lines, level = 1;
    private boolean gameOver;
    private long lastDrop;
    private float scale = 1f, cell, boardX, boardY, boardW, boardH, downX, downY;

    private static final class Piece {
        final int type;
        int x, y;
        int[][] shape;
        Piece(int type) {
            this.type = type;
            shape = new int[SHAPES[type].length][];
            for (int i = 0; i < shape.length; i++) shape[i] = SHAPES[type][i].clone();
            x = C / 2 - shape[0].length / 2;
            y = -1;
        }
    }

    public GameView(Context context) {
        super(context);
        setLayerType(View.LAYER_TYPE_SOFTWARE, null);
        for (int i = 0; i < controls.length; i++) controls[i] = new RectF();
        try { atlas = BitmapFactory.decodeResource(context.getResources(), R.drawable.tile_atlas); }
        catch (Exception ignored) { atlas = null; }
        newGame();
    }

    private void beep(int tone) {
        try { sound.startTone(tone, 55); } catch (Exception ignored) { }
    }

    private void newGame() {
        for (int y = 0; y < ROWS; y++) for (int x = 0; x < C; x++) board[y][x] = 0;
        score = 0; lines = 0; level = 1; gameOver = false;
        current = new Piece(random.nextInt(SHAPES.length));
        next = new Piece(random.nextInt(SHAPES.length));
        lastDrop = System.currentTimeMillis();
        invalidate();
    }

    @Override protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        canvas.drawColor(0xFF090615);
        scale = Math.min(getWidth() / 360f, getHeight() / 650f);
        scale = Math.max(0.65f, scale);
        canvas.save();
        canvas.scale(scale, scale);
        float w = getWidth() / scale, h = getHeight() / scale;

        p.setStyle(Paint.Style.FILL);
        p.setFakeBoldText(true);
        p.setTextAlign(Paint.Align.LEFT);
        p.setColor(0xFF7DEBFA); p.setTextSize(10);
        canvas.drawText("VERITY ARCADE", 15, 18, p);
        p.setColor(0xFFFFFFFF); p.setTextSize(22);
        canvas.drawText("BLOCK TETRIS", 15, 46, p);
        p.setColor(0xFFFFD56D); p.setTextSize(12);
        canvas.drawText("SCORE  " + score, 15, 73, p);
        p.setColor(0xFFB9C4DD); p.setTextSize(10);
        canvas.drawText("LINES  " + lines + "    LEVEL  " + level, 15, 91, p);

        cell = Math.min((w - 34f) / C, (h - 225f) / ROWS);
        cell = Math.max(18f, Math.min(31f, cell));
        boardW = cell * C; boardH = cell * ROWS;
        boardX = (w - boardW) / 2f;
        boardY = 108f;

        drawNextPanel(canvas, w);
        drawBoard(canvas);
        drawControls(canvas, w, h);

        if (gameOver) {
            p.setColor(0xD9080713); canvas.drawRect(0, 0, w, h, p);
            p.setTextAlign(Paint.Align.CENTER);
            p.setColor(0xFFFFA0B1); p.setTextSize(24);
            canvas.drawText("ИГРА ОКОНЧЕНА", w / 2f, h / 2f, p);
            p.setColor(0xFFFFFFFF); p.setTextSize(12);
            canvas.drawText("Нажми DROP, чтобы начать заново", w / 2f, h / 2f + 24f, p);
            p.setTextAlign(Paint.Align.LEFT);
        }
        canvas.restore();

        if (!gameOver) {
            long now = System.currentTimeMillis();
            if (now - lastDrop >= Math.max(105L, 650L - (level - 1L) * 48L)) {
                stepDown();
                lastDrop = now;
            }
            postInvalidateDelayed(32);
        }
    }

    private void drawNextPanel(Canvas canvas, float w) {
        RectF panel = new RectF(w - 78f, 18f, w - 10f, 93f);
        p.setColor(0xFF160D35); canvas.drawRoundRect(panel, 9f, 9f, p);
        p.setColor(0xFF75DDF4); p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(2f);
        canvas.drawRoundRect(panel, 9f, 9f, p);
        p.setStyle(Paint.Style.FILL); p.setColor(0xFFFFD94E);
        p.setTextSize(15); p.setTextAlign(Paint.Align.CENTER); p.setFakeBoldText(true);
        canvas.drawText("NEXT", panel.centerX(), 37f, p);
        if (next != null) {
            float u = 11.5f, shapeW = next.shape[0].length * u;
            float sx = panel.centerX() - shapeW / 2f, sy = 47f;
            for (int y = 0; y < next.shape.length; y++)
                for (int x = 0; x < next.shape[y].length; x++)
                    if (next.shape[y][x] != 0) drawBlock(canvas, sx + x * u, sy + y * u, u, next.type);
        }
        p.setTextAlign(Paint.Align.LEFT);
    }

    private void drawBoard(Canvas canvas) {
        RectF frame = new RectF(boardX - 7, boardY - 7, boardX + boardW + 7, boardY + boardH + 7);
        p.setColor(0xFF25345D); p.setStyle(Paint.Style.FILL);
        canvas.drawRoundRect(frame, 12, 12, p);
        p.setColor(0xFF7CE6F2); p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(2.5f);
        canvas.drawRoundRect(frame, 12, 12, p);
        p.setStyle(Paint.Style.FILL); p.setColor(0xFF160D2C);
        canvas.drawRect(boardX, boardY, boardX + boardW, boardY + boardH, p);

        for (int y = 0; y < ROWS; y++) for (int x = 0; x < C; x++) {
            float px = boardX + x * cell, py = boardY + y * cell;
            if (board[y][x] != 0) drawBlock(canvas, px, py, cell, board[y][x] - 1);
            else {
                p.setColor(0xFF211938); p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(0.55f);
                canvas.drawRect(px, py, px + cell, py + cell, p);
                p.setStyle(Paint.Style.FILL);
            }
        }

        if (current != null && !gameOver) {
            Piece ghost = new Piece(current.type);
            ghost.shape = current.shape; ghost.x = current.x; ghost.y = current.y;
            while (valid(ghost, ghost.x, ghost.y + 1)) ghost.y++;
            p.setColor(0xAA70EAF4); p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(1.3f);
            for (int y = 0; y < ghost.shape.length; y++) for (int x = 0; x < ghost.shape[y].length; x++)
                if (ghost.shape[y][x] != 0 && ghost.y + y >= 0) {
                    float px = boardX + (ghost.x + x) * cell, py = boardY + (ghost.y + y) * cell;
                    canvas.drawRoundRect(px + 3, py + 3, px + cell - 3, py + cell - 3, 4, 4, p);
                }
            p.setStyle(Paint.Style.FILL);
            for (int y = 0; y < current.shape.length; y++) for (int x = 0; x < current.shape[y].length; x++)
                if (current.shape[y][x] != 0 && current.y + y >= 0)
                    drawBlock(canvas, boardX + (current.x + x) * cell,
                        boardY + (current.y + y) * cell, cell, current.type);
        }
    }

    private void drawBlock(Canvas canvas, float x, float y, float side, int pieceType) {
        int texture = TEXTURE_FOR_PIECE[pieceType % TEXTURE_FOR_PIECE.length];
        RectF destination = new RectF(x + 0.3f, y + 0.3f, x + side - 0.3f, y + side - 0.3f);
        p.setStyle(Paint.Style.FILL); p.setAlpha(255); p.setColor(0xFFFFFFFF);
        if (atlas != null && atlas.getWidth() >= TILE * 7 && atlas.getHeight() >= TILE) {
            source.set(texture * TILE, 0, (texture + 1) * TILE, TILE);
            canvas.drawBitmap(atlas, source, destination, p);
        } else {
            p.setColor(FALLBACK[pieceType % FALLBACK.length]);
            canvas.drawRoundRect(destination, 4, 4, p);
        }
    }

    private void drawControls(Canvas canvas, float w, float h) {
        String[] names = {"◀", "▶", "↻", "▼", "DROP"};
        float gap = 7f, left = 12f, bw = (w - 24f - gap * 4f) / 5f, y = h - 61f;
        for (int i = 0; i < controls.length; i++) {
            float x = left + i * (bw + gap);
            controls[i].set(x, y, x + bw, y + 46f);
            p.setColor(i == 4 ? 0xFF304B70 : 0xFF22213D);
            canvas.drawRoundRect(controls[i], 10, 10, p);
            p.setColor(i == 4 ? 0xFF7CEAF4 : 0xFF655E91);
            p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(1.2f);
            canvas.drawRoundRect(controls[i], 10, 10, p);
            p.setStyle(Paint.Style.FILL); p.setColor(0xFFFFFFFF);
            p.setTextAlign(Paint.Align.CENTER); p.setTextSize(i == 4 ? 10 : 21);
            p.setFakeBoldText(true);
            canvas.drawText(names[i], controls[i].centerX(), controls[i].centerY() + (i == 4 ? 4 : 7), p);
        }
        p.setTextAlign(Paint.Align.CENTER); p.setTextSize(8); p.setColor(0xFF9CA8C1);
        canvas.drawText("СВАЙП ВЛЕВО/ВПРАВО · ВВЕРХ — ПОВОРОТ · ВНИЗ — ШАГ", w / 2f, h - 9f, p);
        p.setTextAlign(Paint.Align.LEFT);
    }

    private boolean valid(Piece a, int px, int py) {
        for (int y = 0; y < a.shape.length; y++) for (int x = 0; x < a.shape[y].length; x++)
            if (a.shape[y][x] != 0) {
                int bx = px + x, by = py + y;
                if (bx < 0 || bx >= C || by >= ROWS) return false;
                if (by >= 0 && board[by][bx] != 0) return false;
            }
        return true;
    }

    private void stepDown() {
        if (current == null || gameOver) return;
        if (valid(current, current.x, current.y + 1)) current.y++;
        else lockPiece();
        invalidate();
    }

    private void lockPiece() {
        for (int y = 0; y < current.shape.length; y++) for (int x = 0; x < current.shape[y].length; x++)
            if (current.shape[y][x] != 0) {
                int by = current.y + y, bx = current.x + x;
                if (by < 0) { gameOver = true; beep(ToneGenerator.TONE_CDMA_ABBR_ALERT); return; }
                if (by < ROWS && bx >= 0 && bx < C) board[by][bx] = current.type + 1;
            }

        int cleared = 0;
        for (int y = ROWS - 1; y >= 0; y--) {
            boolean full = true;
            for (int x = 0; x < C; x++) if (board[y][x] == 0) { full = false; break; }
            if (full) {
                cleared++;
                for (int yy = y; yy > 0; yy--) System.arraycopy(board[yy - 1], 0, board[yy], 0, C);
                for (int x = 0; x < C; x++) board[0][x] = 0;
                y++;
            }
        }
        if (cleared > 0) {
            lines += cleared;
            score += new int[]{0, 100, 300, 500, 800}[cleared] * level;
            level = 1 + lines / 10;
            beep(ToneGenerator.TONE_PROP_ACK);
        } else beep(ToneGenerator.TONE_PROP_BEEP);

        current = next;
        next = new Piece(random.nextInt(SHAPES.length));
        if (!valid(current, current.x, current.y)) gameOver = true;
    }

    private void rotate() {
        if (current == null || gameOver) return;
        int h = current.shape.length, w = current.shape[0].length;
        int[][] rotated = new int[w][h];
        for (int y = 0; y < h; y++) for (int x = 0; x < w; x++)
            rotated[x][h - 1 - y] = current.shape[y][x];
        int[][] old = current.shape;
        current.shape = rotated;
        if (valid(current, current.x, current.y)) beep(ToneGenerator.TONE_PROP_ACK);
        else if (valid(current, current.x - 1, current.y)) current.x--;
        else if (valid(current, current.x + 1, current.y)) current.x++;
        else current.shape = old;
        invalidate();
    }

    private void move(int dx) {
        if (current != null && !gameOver && valid(current, current.x + dx, current.y)) {
            current.x += dx; beep(ToneGenerator.TONE_DTMF_2); invalidate();
        }
    }

    private void hardDrop() {
        if (gameOver) { newGame(); return; }
        while (valid(current, current.x, current.y + 1)) current.y++;
        lockPiece(); beep(ToneGenerator.TONE_PROP_ACK);
        lastDrop = System.currentTimeMillis(); invalidate();
    }

    @Override public boolean onTouchEvent(MotionEvent event) {
        if (event.getAction() == MotionEvent.ACTION_DOWN) {
            downX = event.getX(); downY = event.getY(); return true;
        }
        if (event.getAction() == MotionEvent.ACTION_UP) {
            float x = event.getX() / scale, y = event.getY() / scale;
            float logicalH = getHeight() / scale;
            if (y > logicalH - 75f) {
                if (controls[0].contains(x, y)) move(-1);
                else if (controls[1].contains(x, y)) move(1);
                else if (controls[2].contains(x, y)) { if (gameOver) newGame(); else rotate(); }
                else if (controls[3].contains(x, y)) stepDown();
                else if (controls[4].contains(x, y)) hardDrop();
                return true;
            }
            if (gameOver) { newGame(); return true; }
            float dx = event.getX() - downX, dy = event.getY() - downY;
            if (Math.abs(dx) > 28) move(dx > 0 ? 1 : -1);
            else if (dy > 32) stepDown();
            else rotate();
            return true;
        }
        return true;
    }

    @Override protected void onDetachedFromWindow() {
        try { sound.release(); } catch (Exception ignored) { }
        super.onDetachedFromWindow();
    }
}