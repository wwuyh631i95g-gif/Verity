package com.verity.pixelbearflight;

import android.opengl.GLES20;
import android.opengl.GLSurfaceView;
import android.opengl.Matrix;
import android.util.Log;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;
import java.util.ArrayList;
import java.util.List;

import javax.microedition.khronos.egl.EGLConfig;
import javax.microedition.khronos.opengles.GL10;

public final class BearRenderer implements GLSurfaceView.Renderer {
    private static final String TAG = "PixelBearFlight";
    private static final int ROOM_HALF = 9;
    private static final float ROOM_HEIGHT = 12f;
    private static final float BEAR_HEIGHT = 4.2f;
    private static final float BEAR_WIDTH = 2.46f;
    private static final float BEAR_DEPTH = 0.72f;
    private static final String[] PIXELS = {
        "....KKKK........KKKK....",
        "...KGGGKK......KGGGKK...",
        "...KGLKKKKKKKKKKKKGKK...",
        "...KGLKGGGGGGGGGGKGK....",
        "....KKKPPPpPPPPpPKKK....",
        ".....KPGPpPGPPpPGPK.....",
        "......KGPpPGpppPGK......",
        "......KGpPPGppPPGK......",
        "......KGggggggggGK......",
        "......KGKKKKKKKKGK......",
        "......KGKLKKKKLKGK......",
        "......KGKLLLLLLKGK......",
        "......KGKLLLLLLKGK......",
        "......KKKKKKKKKKKK......",
        "......KKGGGGGGGGKK......",
        "........................",
        "......K..RR.RRR.RK......",
        "......K.RRRRRRR.RK......",
        "......K.RRWRWWRRRK......",
        "......KGWRWRpWWRGK......",
        "......KGGWRRRRRGGK......",
        "......KGKLRWWWLKGK......",
        "......KGKLLRRLLKGK......",
        "......KGKLLLLLLKGK......",
        "......KGKLLLLLLKGK......",
        "......KGKLLLLLLKGK......",
        ".KKK..KGKLLLLLLKGK..KKK.",
        "KMMMK.KGKLLLLLLKGK.KMMMK",
        "KMMMK.KGKGLLLLLKGK.KMMMK",
        "KMMMK.KGKLLLLLLKGK.KMMMK",
        ".KKK..KGKLLLLLLKGK..KKK.",
        "......KGKLLLLLLKGK......",
        ".......ggKLLLLLKGK......",
        ".......ggKLLLLLKGK......",
        ".......KKKKKKKKKKK......",
        ".......KKKK..KKKK.......",
        ".......KKKK..KKKK.......",
        ".......KKKK..KKKK.......",
        ".......KKKK..KKKK.......",
        ".......KLLK..KKLK.......",
        ".......KKKK...KKK......."
    };

    private static final int COLOR_BACK = 0x397a78;
    private static final int COLOR_ROOM_WALL = 0xfafcff;
    private static final int COLOR_ROOM_FLOOR = 0xf3f6f9;
    private static final int COLOR_ROOM_GRID = 0xe7edf2;

    private final Object stateLock = new Object();
    private float moveX;
    private float moveY;
    private float vertical;
    private float yaw;
    private float pitch = 0.16f;
    private float playerX;
    private float playerY = 2.3f;
    private float playerZ;
    private float velocityX;
    private float velocityY;
    private float velocityZ;
    private boolean paused;
    private float aspect = 16f / 9f;
    private long lastFrameNanos;
    private float animationTime;

    private int program;
    private int positionHandle;
    private int colorHandle;
    private int mvpHandle;
    private Mesh roomMesh;
    private Mesh bearMesh;

    private final float[] projection = new float[16];
    private final float[] view = new float[16];
    private final float[] model = new float[16];
    private final float[] vp = new float[16];
    private final float[] mvp = new float[16];

    private static final class Mesh {
        final FloatBuffer vertices;
        final int count;

        Mesh(List<Float> values) {
            float[] data = new float[values.size()];
            for (int i = 0; i < values.size(); i++) data[i] = values.get(i);
            ByteBuffer bb = ByteBuffer.allocateDirect(data.length * 4).order(ByteOrder.nativeOrder());
            vertices = bb.asFloatBuffer();
            vertices.put(data);
            vertices.position(0);
            count = data.length / 6;
        }
    }

    @Override public void onSurfaceCreated(GL10 gl, EGLConfig config) {
        GLES20.glClearColor(0.98f, 0.99f, 1f, 1f);
        GLES20.glEnable(GLES20.GL_DEPTH_TEST);
        GLES20.glDepthFunc(GLES20.GL_LEQUAL);
        GLES20.glDisable(GLES20.GL_CULL_FACE);
        GLES20.glDisable(GLES20.GL_DITHER);

        program = createProgram(VERTEX_SHADER, FRAGMENT_SHADER);
        positionHandle = GLES20.glGetAttribLocation(program, "aPosition");
        colorHandle = GLES20.glGetAttribLocation(program, "aColor");
        mvpHandle = GLES20.glGetUniformLocation(program, "uMVP");
        roomMesh = buildRoom();
        bearMesh = buildBear();
        lastFrameNanos = System.nanoTime();
        Log.i(TAG, "Native OpenGL ES 2 renderer initialized; bear voxels=" + bearMesh.count);
    }

    @Override public void onSurfaceChanged(GL10 gl, int width, int height) {
        GLES20.glViewport(0, 0, width, height);
        aspect = (float) width / Math.max(1, height);
        Matrix.perspectiveM(projection, 0, 52f, aspect, 0.1f, 65f);
    }

    @Override public void onDrawFrame(GL10 gl) {
        long now = System.nanoTime();
        float dt = Math.min(0.05f, Math.max(0.001f, (now - lastFrameNanos) / 1_000_000_000f));
        lastFrameNanos = now;
        update(dt);
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT | GLES20.GL_DEPTH_BUFFER_BIT);
        GLES20.glUseProgram(program);

        float px, py, pz, cameraYaw, cameraPitch, bob;
        synchronized (stateLock) {
            px = playerX;
            py = playerY;
            pz = playerZ;
            cameraYaw = yaw;
            cameraPitch = pitch;
            bob = paused ? 0f : (float) Math.sin(animationTime * 2.1f) * 0.025f;
        }

        float targetY = py + BEAR_HEIGHT * 0.50f;
        float distance = 7.8f;
        float horizontal = (float) Math.cos(cameraPitch) * distance;
        float cameraX = px + (float) Math.sin(cameraYaw) * horizontal;
        float cameraY = targetY + (float) Math.sin(cameraPitch) * distance;
        float cameraZ = pz + (float) Math.cos(cameraYaw) * horizontal;

        Matrix.setLookAtM(view, 0, cameraX, cameraY, cameraZ, px, targetY, pz, 0f, 1f, 0f);
        Matrix.multiplyMM(vp, 0, projection, 0, view, 0);

        Matrix.setIdentityM(model, 0);
        Matrix.multiplyMM(mvp, 0, vp, 0, model, 0);
        drawMesh(roomMesh, mvp);

        Matrix.setIdentityM(model, 0);
        Matrix.translateM(model, 0, px, py + bob, pz);
        Matrix.multiplyMM(mvp, 0, vp, 0, model, 0);
        drawMesh(bearMesh, mvp);
    }

    private void update(float dt) {
        synchronized (stateLock) {
            if (paused) return;
            animationTime += dt;
            float forwardX = -(float) Math.sin(yaw);
            float forwardZ = -(float) Math.cos(yaw);
            float rightX = (float) Math.cos(yaw);
            float rightZ = -(float) Math.sin(yaw);
            float targetX = (rightX * moveX + forwardX * moveY) * 4.0f;
            float targetZ = (rightZ * moveX + forwardZ * moveY) * 4.0f;
            float targetY = vertical * 3.2f;
            float smoothing = Math.min(1f, dt * 5.2f);
            velocityX += (targetX - velocityX) * smoothing;
            velocityY += (targetY - velocityY) * smoothing;
            velocityZ += (targetZ - velocityZ) * smoothing;
            playerX = clamp(playerX + velocityX * dt, -6.25f, 6.25f);
            playerY = clamp(playerY + velocityY * dt, 0.25f, ROOM_HEIGHT - BEAR_HEIGHT - 0.35f);
            playerZ = clamp(playerZ + velocityZ * dt, -6.25f, 6.25f);
        }
    }

    public void setMovement(float x, float y) {
        synchronized (stateLock) {
            moveX = clamp(x, -1f, 1f);
            moveY = clamp(y, -1f, 1f);
        }
    }

    public void setVertical(float direction) {
        synchronized (stateLock) {
            vertical = clamp(direction, -1f, 1f);
        }
    }

    public void orbit(float dx, float dy) {
        synchronized (stateLock) {
            if (paused) return;
            yaw -= dx * 0.006f;
            pitch = clamp(pitch + dy * 0.004f, -0.42f, 0.62f);
        }
    }

    public void setPaused(boolean value) {
        synchronized (stateLock) {
            paused = value;
            if (value) {
                moveX = moveY = vertical = 0f;
                velocityX = velocityY = velocityZ = 0f;
            }
            lastFrameNanos = System.nanoTime();
        }
    }

    public void resetPlayer() {
        synchronized (stateLock) {
            playerX = 0f;
            playerY = 2.3f;
            playerZ = 0f;
            velocityX = velocityY = velocityZ = 0f;
            moveX = moveY = vertical = 0f;
            yaw = 0f;
            pitch = 0.16f;
            animationTime = 0f;
        }
    }

    public float getPlayerHeight() {
        synchronized (stateLock) {
            return playerY;
        }
    }

    private void drawMesh(Mesh mesh, float[] matrix) {
        if (mesh == null) return;
        GLES20.glUniformMatrix4fv(mvpHandle, 1, false, matrix, 0);
        mesh.vertices.position(0);
        GLES20.glEnableVertexAttribArray(positionHandle);
        GLES20.glVertexAttribPointer(positionHandle, 3, GLES20.GL_FLOAT, false, 24, mesh.vertices);
        mesh.vertices.position(3);
        GLES20.glEnableVertexAttribArray(colorHandle);
        GLES20.glVertexAttribPointer(colorHandle, 3, GLES20.GL_FLOAT, false, 24, mesh.vertices);
        mesh.vertices.position(0);
        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, mesh.count);
    }

    private static Mesh buildRoom() {
        List<Float> v = new ArrayList<>();
        float h = ROOM_HALF;
        addQuad(v, -h, 0f, -h,  h, 0f, -h,  h, 0f, h,  -h, 0f, h, COLOR_ROOM_FLOOR, 1f);

        int wall = COLOR_ROOM_WALL;
        addQuad(v, -h, 0f, -h, h, 0f, -h, h, ROOM_HEIGHT, -h, -h, ROOM_HEIGHT, -h, wall, 1f);
        addQuad(v, h, 0f, h, -h, 0f, h, -h, ROOM_HEIGHT, h, h, ROOM_HEIGHT, h, wall, 0.99f);
        addQuad(v, -h, 0f, h, -h, 0f, -h, -h, ROOM_HEIGHT, -h, -h, ROOM_HEIGHT, h, wall, 0.98f);
        addQuad(v, h, 0f, -h, h, 0f, h, h, ROOM_HEIGHT, h, h, ROOM_HEIGHT, -h, wall, 0.98f);
        addQuad(v, -h, ROOM_HEIGHT, h, h, ROOM_HEIGHT, h, h, ROOM_HEIGHT, -h, -h, ROOM_HEIGHT, -h, 0xf1f4f7, 1f);

        for (int i = -8; i <= 8; i += 2) {
            if (i == 0) continue;
            addBox(v, 0.014f, 0.008f, 16f, i, 0.008f, 0f, COLOR_ROOM_GRID, 1f);
            addBox(v, 16f, 0.008f, 0.014f, 0f, 0.008f, i, COLOR_ROOM_GRID, 1f);
        }
        int trim = 0xe5ebf0;
        addBox(v, 18f, 0.10f, 0.06f, 0f, 0.10f, -8.94f, trim, 1f);
        addBox(v, 18f, 0.10f, 0.06f, 0f, 0.10f, 8.94f, trim, 1f);
        addBox(v, 0.06f, 0.10f, 18f, -8.94f, 0.10f, 0f, trim, 1f);
        addBox(v, 0.06f, 0.10f, 18f, 8.94f, 0.10f, 0f, trim, 1f);
        return new Mesh(v);
    }

    private static Mesh buildBear() {
        if (PIXELS.length != 41) throw new IllegalStateException("Pixel bear grid must contain 41 rows");
        float cell = BEAR_HEIGHT / PIXELS.length;
        float cellX = BEAR_WIDTH / 24f;
        float zFront = BEAR_DEPTH * 0.5f;
        float zBack = -zFront;
        List<Float> v = new ArrayList<>();

        for (int r = 0; r < PIXELS.length; r++) {
            if (PIXELS[r].length() != 24) throw new IllegalStateException("Pixel row " + r + " has wrong width");
            for (int c = 0; c < 24; c++) {
                char symbol = PIXELS[r].charAt(c);
                if (symbol == '.') continue;
                int color = colorFor(symbol);
                float x0 = (c - 12f) * cellX;
                float x1 = x0 + cellX;
                float y1 = (41 - r) * cell;
                float y0 = y1 - cell;

                addQuad(v, x0, y0, zFront, x1, y0, zFront, x1, y1, zFront, x0, y1, zFront, color, 1f);
                addQuad(v, x1, y0, zBack, x0, y0, zBack, x0, y1, zBack, x1, y1, zBack, COLOR_BACK, 1f);

                if (c == 0 || PIXELS[r].charAt(c - 1) == '.') {
                    addQuad(v, x0, y0, zBack, x0, y0, zFront, x0, y1, zFront, x0, y1, zBack, color, 0.60f);
                }
                if (c == 23 || PIXELS[r].charAt(c + 1) == '.') {
                    addQuad(v, x1, y0, zFront, x1, y0, zBack, x1, y1, zBack, x1, y1, zFront, color, 0.72f);
                }
                if (r == 0 || PIXELS[r - 1].charAt(c) == '.') {
                    addQuad(v, x0, y1, zFront, x1, y1, zFront, x1, y1, zBack, x0, y1, zBack, color, 1.10f);
                }
                if (r == 40 || PIXELS[r + 1].charAt(c) == '.') {
                    addQuad(v, x0, y0, zBack, x1, y0, zBack, x1, y0, zFront, x0, y0, zFront, color, 0.52f);
                }
            }
        }
        return new Mesh(v);
    }

    private static int colorFor(char c) {
        switch (c) {
            case 'K': return 0x050506;
            case 'G': return 0x84b74a;
            case 'g': return 0x66863b;
            case 'P': return 0xa147b0;
            case 'p': return 0xbc84b9;
            case 'L': return 0xd4dc6f;
            case 'R': return 0xd73631;
            case 'W': return 0xf4eee6;
            case 'M': return 0xe13c74;
            default: return 0xffffff;
        }
    }

    private static void addBox(List<Float> out, float w, float h, float d,
            float cx, float cy, float cz, int color, float shade) {
        float x0 = cx - w * 0.5f, x1 = cx + w * 0.5f;
        float y0 = cy - h * 0.5f, y1 = cy + h * 0.5f;
        float z0 = cz - d * 0.5f, z1 = cz + d * 0.5f;
        addQuad(out, x0,y0,z1, x1,y0,z1, x1,y1,z1, x0,y1,z1, color, shade);
        addQuad(out, x1,y0,z0, x0,y0,z0, x0,y1,z0, x1,y1,z0, color, shade * 0.94f);
        addQuad(out, x0,y0,z0, x0,y0,z1, x0,y1,z1, x0,y1,z0, color, shade * 0.82f);
        addQuad(out, x1,y0,z1, x1,y0,z0, x1,y1,z0, x1,y1,z1, color, shade * 0.88f);
        addQuad(out, x0,y1,z1, x1,y1,z1, x1,y1,z0, x0,y1,z0, color, shade * 1.04f);
        addQuad(out, x0,y0,z0, x1,y0,z0, x1,y0,z1, x0,y0,z1, color, shade * 0.72f);
    }

    private static void addQuad(List<Float> out,
            float ax, float ay, float az, float bx, float by, float bz,
            float cx, float cy, float cz, float dx, float dy, float dz,
            int color, float shade) {
        addVertex(out, ax, ay, az, color, shade);
        addVertex(out, bx, by, bz, color, shade);
        addVertex(out, cx, cy, cz, color, shade);
        addVertex(out, ax, ay, az, color, shade);
        addVertex(out, cx, cy, cz, color, shade);
        addVertex(out, dx, dy, dz, color, shade);
    }

    private static void addVertex(List<Float> out, float x, float y, float z, int color, float shade) {
        out.add(x); out.add(y); out.add(z);
        out.add(Math.min(1f, ((color >> 16) & 255) / 255f * shade));
        out.add(Math.min(1f, ((color >> 8) & 255) / 255f * shade));
        out.add(Math.min(1f, (color & 255) / 255f * shade));
    }

    private static int createProgram(String vertex, String fragment) {
        int vs = compileShader(GLES20.GL_VERTEX_SHADER, vertex);
        int fs = compileShader(GLES20.GL_FRAGMENT_SHADER, fragment);
        int p = GLES20.glCreateProgram();
        GLES20.glAttachShader(p, vs);
        GLES20.glAttachShader(p, fs);
        GLES20.glLinkProgram(p);
        int[] status = new int[1];
        GLES20.glGetProgramiv(p, GLES20.GL_LINK_STATUS, status, 0);
        if (status[0] == 0) {
            String message = GLES20.glGetProgramInfoLog(p);
            GLES20.glDeleteProgram(p);
            throw new IllegalStateException("Shader link failed: " + message);
        }
        GLES20.glDeleteShader(vs);
        GLES20.glDeleteShader(fs);
        return p;
    }

    private static int compileShader(int type, String source) {
        int shader = GLES20.glCreateShader(type);
        GLES20.glShaderSource(shader, source);
        GLES20.glCompileShader(shader);
        int[] status = new int[1];
        GLES20.glGetShaderiv(shader, GLES20.GL_COMPILE_STATUS, status, 0);
        if (status[0] == 0) {
            String message = GLES20.glGetShaderInfoLog(shader);
            GLES20.glDeleteShader(shader);
            throw new IllegalStateException("Shader compile failed: " + message);
        }
        return shader;
    }

    private static float clamp(float value, float min, float max) {
        return Math.max(min, Math.min(max, value));
    }

    private static final String VERTEX_SHADER =
            "attribute vec3 aPosition;\n" +
            "attribute vec3 aColor;\n" +
            "uniform mat4 uMVP;\n" +
            "varying vec3 vColor;\n" +
            "void main(){ gl_Position = uMVP * vec4(aPosition, 1.0); vColor = aColor; }";

    private static final String FRAGMENT_SHADER =
            "precision mediump float;\n" +
            "varying vec3 vColor;\n" +
            "void main(){ gl_FragColor = vec4(vColor, 1.0); }";
}
