package worldsim.game;

import com.badlogic.gdx.ApplicationListener;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.backends.headless.HeadlessApplication;
import com.badlogic.gdx.backends.headless.HeadlessApplicationConfiguration;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.GL30;
import java.lang.reflect.Proxy;
import java.nio.IntBuffer;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

/**
 * Runs a libGDX {@link ApplicationListener} without a window: the headless backend supplies the
 * application, files and a mock input, and a stub GL accepts every call (shaders "compile").
 * Nothing is drawn, but every code path of create, resize and render runs for real, so crashes
 * and logic errors show up in tests. It cannot tell whether the picture looks right.
 */
final class HeadlessHarness {

    private HeadlessHarness() {}

    /** A GL that does nothing, except that shader compile and link checks report success. */
    static GL20 stubGl() {
        return (GL20) Proxy.newProxyInstance(
                HeadlessHarness.class.getClassLoader(), new Class<?>[] {GL20.class, GL30.class}, (proxy, method, args) -> {
                    switch (method.getName()) {
                        case "glCreateShader", "glCreateProgram", "glGenBuffer", "glGenTexture", "glGenFramebuffer" -> {
                            return 1;
                        }
                        case "glGetShaderiv" -> {
                            if ((int) args[1] == GL20.GL_COMPILE_STATUS) {
                                ((IntBuffer) args[2]).put(0, 1);
                            }
                            return null;
                        }
                        case "glGetProgramiv" -> {
                            if ((int) args[1] == GL20.GL_LINK_STATUS) {
                                ((IntBuffer) args[2]).put(0, 1);
                            }
                            return null;
                        }
                        case "glGetString" -> {
                            return "stub";
                        }
                        default -> {
                        }
                    }
                    Class<?> type = method.getReturnType();
                    if (type == int.class) {
                        return 0;
                    }
                    if (type == boolean.class) {
                        return false;
                    }
                    if (type == float.class) {
                        return 0f;
                    }
                    if (type == String.class) {
                        return "";
                    }
                    return null;
                });
    }

    /**
     * Creates the listener, resizes it to {@code width} x {@code height}, renders {@code frames}
     * frames, runs {@code duringFrames} once before the first frame (on the render thread, for
     * example to inject input), then disposes it. Any exception thrown inside is rethrown here.
     */
    static void run(ApplicationListener listener, int width, int height, int frames, Consumer<ApplicationListener> duringFrames) {
        CountDownLatch done = new CountDownLatch(1);
        Throwable[] failure = new Throwable[1];
        ApplicationListener wrapper = new ApplicationListener() {
            private int rendered;

            @Override
            public void create() {
                try {
                    GL20 gl = stubGl();
                    Gdx.gl = gl;
                    Gdx.gl20 = gl;
                    listener.create();
                    listener.resize(width, height);
                } catch (Throwable t) {
                    fail(t);
                }
            }

            @Override
            public void resize(int w, int h) {}

            @Override
            public void render() {
                if (done.getCount() == 0) {
                    return;
                }
                try {
                    if (rendered == 0) {
                        duringFrames.accept(listener);
                    }
                    listener.render();
                    if (++rendered >= frames) {
                        listener.dispose();
                        done.countDown();
                    }
                } catch (Throwable t) {
                    fail(t);
                }
            }

            private void fail(Throwable t) {
                failure[0] = t;
                done.countDown();
            }

            @Override
            public void pause() {}

            @Override
            public void resume() {}

            @Override
            public void dispose() {}
        };
        HeadlessApplication application = new HeadlessApplication(wrapper, new HeadlessApplicationConfiguration());
        try {
            if (!done.await(30, TimeUnit.SECONDS)) {
                throw new IllegalStateException("the headless run did not finish in 30 seconds");
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(e);
        } finally {
            application.exit();
        }
        if (failure[0] != null) {
            throw new AssertionError("headless run failed: " + failure[0], failure[0]);
        }
    }

    static void run(ApplicationListener listener, int frames) {
        run(listener, 1280, 800, frames, l -> {});
    }
}
