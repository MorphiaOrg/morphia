package dev.morphia.test;

import org.junit.platform.launcher.LauncherSession;
import org.junit.platform.launcher.LauncherSessionListener;
import org.slf4j.LoggerFactory;

/**
 * Binds SLF4J to its provider before any test runs.
 * <p>
 * Test classes run concurrently. While SLF4J is still binding, a thread that asks for a logger gets a temporary
 * {@code SubstituteLogger} rather than logback's, so a test that casts its logger to logback's {@code Logger} to
 * capture output, such as {@code TestCollectionRoots}, fails at random when it runs early in the suite. Binding here,
 * on one thread before execution starts, closes that window.
 */
public class Slf4jInitialization implements LauncherSessionListener {
    @Override
    public void launcherSessionOpened(LauncherSession session) {
        LoggerFactory.getILoggerFactory();
    }
}
