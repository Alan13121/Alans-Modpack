package dev.alan.atlas.client;

import dev.alan.atlas.AtlasMod;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

/** The one background thread. Doing things in the order they were asked for, it needs no locks, and a world opened again reads what was saved before. */
final class MapWorker {
    private static final ExecutorService THREAD = Executors.newSingleThreadExecutor(task -> {
        var thread = new Thread(task, "Atlas map");
        thread.setDaemon(true);
        thread.setPriority(Thread.NORM_PRIORITY - 1);
        return thread;
    });
    private MapWorker() {}

    static void run(Runnable task) {
        THREAD.execute(() -> {
            try {
                task.run();
            } catch (RuntimeException e) {
                AtlasMod.LOG.error("Drawing the map failed", e);
            }
        });
    }

    /** Waits until everything asked for so far is done, so that nothing is lost and no file is open any more. */
    static void finish() {
        try {
            THREAD.submit(() -> {}).get(20, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } catch (java.util.concurrent.ExecutionException | TimeoutException e) {
            AtlasMod.LOG.error("The map was not saved in time", e);
        }
    }
}
