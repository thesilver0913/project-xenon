package io.github.thesilver0913.xenon.model;

import java.util.concurrent.atomic.AtomicInteger;

import io.github.thesilver0913.xenon.ProjectXenon;

/** A9b の件数（複製を省いた数、確認モードで確かめた数と外れた数） */
public final class SkipInitCopyStats {

    public static final AtomicInteger SKIPPED = new AtomicInteger();
    public static final AtomicInteger VERIFIED = new AtomicInteger();
    public static final AtomicInteger MISSES = new AtomicInteger();

    private SkipInitCopyStats() {}

    public static void log() {
        if (VERIFIED.get() > 0) {
            ProjectXenon.LOG.info(
                "[skip_init_copy] verify: {} model objects looked untouched, {} of them changed the model",
                VERIFIED.get(),
                MISSES.get());
        } else {
            ProjectXenon.LOG.info("[skip_init_copy] skipped the init copy for {} model objects", SKIPPED.get());
        }
    }
}
