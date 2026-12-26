package com.example.core;

import android.os.Build;
import android.os.Process;

import java.io.File;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.CompletionService;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorCompletionService;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Pure-Java Multi-Core Acceleration & Directory Snapshot Cache Engine for ApkSplit dev.
 *
 * Adapts thread pools to the device CPU core count, separates CPU-bound work (DEX/ZIP/AXML/ARSC/signing)
 * from background disk I/O (directory scans/thumbnails), reads directory entries in a single POSIX pass
 * on Android 8.0+ (java.nio.file.Files), and caches directory snapshots with mtime validation so folder
 * navigation, Back/Forward, and tab switching respond instantaneously.
 */
public final class TkTurboEngine {

    private static final int CPU_CORES = Math.max(2, Runtime.getRuntime().availableProcessors());
    private static final int IO_THREADS = Math.max(2, Math.min(6, CPU_CORES));
    private static final int MAX_DIR_CACHE_ENTRIES = 96;
    private static final long DEFAULT_CACHE_TTL_MS = 8_000L;

    private static final Comparator<WorkspaceStorageEngine.FileEntry> ENTRY_COMPARATOR =
            new Comparator<WorkspaceStorageEngine.FileEntry>() {
                @Override
                public int compare(WorkspaceStorageEngine.FileEntry a, WorkspaceStorageEngine.FileEntry b) {
                    if (a.isDirectory != b.isDirectory) {
                        return a.isDirectory ? -1 : 1;
                    }
                    return a.name.compareToIgnoreCase(b.name);
                }
            };

    private static final class CachedDirSnapshot {
        final List<WorkspaceStorageEngine.FileEntry> entries;
        final long dirLastModified;
        final long cachedAtMs;

        CachedDirSnapshot(List<WorkspaceStorageEngine.FileEntry> entries, long dirLastModified, long cachedAtMs) {
            this.entries = entries;
            this.dirLastModified = dirLastModified;
            this.cachedAtMs = cachedAtMs;
        }
    }

    private static final Map<String, CachedDirSnapshot> DIR_CACHE =
            new LinkedHashMap<String, CachedDirSnapshot>(32, 0.75f, true) {
                @Override
                protected boolean removeEldestEntry(Map.Entry<String, CachedDirSnapshot> eldest) {
                    return size() > MAX_DIR_CACHE_ENTRIES;
                }
            };

    private static final AtomicLong CACHE_HITS = new AtomicLong(0L);
    private static final AtomicLong CACHE_MISSES = new AtomicLong(0L);

    private static final ExecutorService CPU_POOL = Executors.newFixedThreadPool(
            CPU_CORES,
            new PriorityThreadFactory("tk-cpu", Process.THREAD_PRIORITY_DEFAULT)
    );

    private static final ExecutorService IO_POOL = Executors.newFixedThreadPool(
            IO_THREADS,
            new PriorityThreadFactory("tk-io", Process.THREAD_PRIORITY_BACKGROUND)
    );

    private static final ExecutorService PREFETCH_POOL = Executors.newSingleThreadExecutor(
            new PriorityThreadFactory("tk-prefetch", Process.THREAD_PRIORITY_LOWEST)
    );

    private TkTurboEngine() {}

    public static int getCpuCoreCount() {
        return CPU_CORES;
    }

    public static int getIoThreadCount() {
        return IO_THREADS;
    }

    public static ExecutorService cpuExecutor() {
        return CPU_POOL;
    }

    public static ExecutorService ioExecutor() {
        return IO_POOL;
    }

    public static long getCacheHits() {
        return CACHE_HITS.get();
    }

    public static long getCacheMisses() {
        return CACHE_MISSES.get();
    }

    public static int getCachedDirectoryCount() {
        synchronized (DIR_CACHE) {
            return DIR_CACHE.size();
        }
    }

    private static String cacheKey(String dirPath, boolean showHidden) {
        return (showHidden ? "H|" : "V|") + normalizePath(dirPath);
    }

    private static String normalizePath(String path) {
        if (path == null) return "";
        if (path.length() > 1 && path.endsWith("/")) {
            return path.substring(0, path.length() - 1);
        }
        return path;
    }

    /**
     * Returns an instant cached snapshot without touching disk (O(1)), or null on cache miss.
     */
    public static List<WorkspaceStorageEngine.FileEntry> getCachedDirectory(String dirPath, boolean showHidden) {
        if (dirPath == null || dirPath.isEmpty()) return null;
        String key = cacheKey(dirPath, showHidden);
        synchronized (DIR_CACHE) {
            CachedDirSnapshot snap = DIR_CACHE.get(key);
            if (snap != null) {
                CACHE_HITS.incrementAndGet();
                return snap.entries;
            }
        }
        return null;
    }

    /**
     * Returns a cached snapshot only if it is younger than {@code maxAgeMs} and the folder's
     * modification timestamp has not changed.
     */
    public static List<WorkspaceStorageEngine.FileEntry> getFreshCachedDirectory(
            String dirPath,
            boolean showHidden,
            long maxAgeMs
    ) {
        if (dirPath == null || dirPath.isEmpty()) return null;
        CachedDirSnapshot snap;
        String key = cacheKey(dirPath, showHidden);
        synchronized (DIR_CACHE) {
            snap = DIR_CACHE.get(key);
        }
        if (snap == null) return null;
        long age = System.currentTimeMillis() - snap.cachedAtMs;
        if (age > maxAgeMs) return null;
        long currentMod = new File(dirPath).lastModified();
        if (currentMod != snap.dirLastModified) return null;
        CACHE_HITS.incrementAndGet();
        return snap.entries;
    }

    public static void putCachedDirectory(
            String dirPath,
            boolean showHidden,
            List<WorkspaceStorageEngine.FileEntry> entries,
            long dirLastModified
    ) {
        if (dirPath == null || dirPath.isEmpty() || entries == null) return;
        putCachedDirectoryImmutable(dirPath, showHidden, Collections.unmodifiableList(entries), dirLastModified);
    }

    private static void putCachedDirectoryImmutable(
            String dirPath,
            boolean showHidden,
            List<WorkspaceStorageEngine.FileEntry> immutableEntries,
            long dirLastModified
    ) {
        String key = cacheKey(dirPath, showHidden);
        CachedDirSnapshot snap = new CachedDirSnapshot(
                immutableEntries,
                dirLastModified,
                System.currentTimeMillis()
        );
        synchronized (DIR_CACHE) {
            DIR_CACHE.put(key, snap);
        }
    }

    public static void invalidateDirectory(String dirPath) {
        if (dirPath == null || dirPath.isEmpty()) return;
        String norm = normalizePath(dirPath);
        synchronized (DIR_CACHE) {
            DIR_CACHE.remove("H|" + norm);
            DIR_CACHE.remove("V|" + norm);
        }
    }

    public static void invalidateParentOf(String childPath) {
        if (childPath == null || childPath.isEmpty()) return;
        File parent = new File(childPath).getParentFile();
        if (parent != null) {
            invalidateDirectory(parent.getPath());
        }
    }

    public static void invalidateAllDirectories() {
        synchronized (DIR_CACHE) {
            DIR_CACHE.clear();
        }
    }

    /**
     * Fast single-pass directory reader that checks the mtime-validated cache first and falls
     * back to java.nio.file.Files.newDirectoryStream + BasicFileAttributes on Android 8.0+.
     */
    public static List<WorkspaceStorageEngine.FileEntry> readDirectoryFast(String dirPath, boolean showHidden) {
        return readDirectoryFast(dirPath, showHidden, false);
    }

    public static List<WorkspaceStorageEngine.FileEntry> readDirectoryFast(
            String dirPath,
            boolean showHidden,
            boolean forceRefresh
    ) {
        if (dirPath == null || dirPath.isEmpty()) {
            return Collections.emptyList();
        }
        if (!forceRefresh) {
            List<WorkspaceStorageEngine.FileEntry> cached =
                    getFreshCachedDirectory(dirPath, showHidden, DEFAULT_CACHE_TTL_MS);
            if (cached != null) {
                return cached;
            }
        }
        CACHE_MISSES.incrementAndGet();

        File dir = new File(dirPath);
        long dirMod = dir.lastModified();
        List<WorkspaceStorageEngine.FileEntry> entries;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            entries = listWithNio(dir, showHidden);
        } else {
            entries = listWithLegacyIo(dir, showHidden);
        }
        if (!entries.isEmpty()) {
            Collections.sort(entries, ENTRY_COMPARATOR);
        }
        List<WorkspaceStorageEngine.FileEntry> unmodifiable =
                entries.isEmpty() ? Collections.<WorkspaceStorageEngine.FileEntry>emptyList()
                        : Collections.unmodifiableList(entries);
        putCachedDirectoryImmutable(dirPath, showHidden, unmodifiable, dirMod);
        return unmodifiable;
    }

    @androidx.annotation.RequiresApi(api = Build.VERSION_CODES.O)
    private static List<WorkspaceStorageEngine.FileEntry> listWithNio(File dir, boolean showHidden) {
        Path dirPathObj;
        try {
            dirPathObj = dir.toPath();
        } catch (Throwable t) {
            return listWithLegacyIo(dir, showHidden);
        }
        List<WorkspaceStorageEngine.FileEntry> entries = new ArrayList<>();
        final boolean dirWritable = dir.canWrite();
        try (DirectoryStream<Path> stream = Files.newDirectoryStream(dirPathObj)) {
            for (Path child : stream) {
                String name = child.getFileName() != null ? child.getFileName().toString() : "";
                if (name.isEmpty()) continue;
                boolean hidden = name.charAt(0) == '.';
                if (!showHidden && hidden && !".recycle".equals(name)) {
                    continue;
                }
                boolean isDir;
                long size;
                long lastMod;
                boolean canWrite;
                try {
                    BasicFileAttributes attrs = Files.readAttributes(
                            child,
                            BasicFileAttributes.class,
                            LinkOption.NOFOLLOW_LINKS
                    );
                    if (attrs.isSymbolicLink()) {
                        File cf = child.toFile();
                        isDir = cf.isDirectory();
                        size = isDir ? 0L : cf.length();
                        lastMod = cf.lastModified();
                        canWrite = cf.canWrite();
                    } else {
                        isDir = attrs.isDirectory();
                        size = isDir ? 0L : attrs.size();
                        lastMod = attrs.lastModifiedTime().toMillis();
                        canWrite = dirWritable;
                    }
                } catch (Throwable ignored) {
                    File cf = child.toFile();
                    isDir = cf.isDirectory();
                    size = isDir ? 0L : cf.length();
                    lastMod = cf.lastModified();
                    canWrite = cf.canWrite();
                }
                String ext = extractExtension(name, isDir);
                entries.add(new WorkspaceStorageEngine.FileEntry(
                        name,
                        child.toString(),
                        isDir,
                        size,
                        lastMod,
                        ext,
                        hidden,
                        canWrite,
                        0
                ));
            }
            return entries;
        } catch (Throwable t) {
            return listWithLegacyIo(dir, showHidden);
        }
    }

    private static List<WorkspaceStorageEngine.FileEntry> listWithLegacyIo(File dir, boolean showHidden) {
        File[] children = dir.listFiles();
        if (children == null || children.length == 0) {
            try {
                File canonical = dir.getCanonicalFile();
                if (!canonical.equals(dir)) {
                    children = canonical.listFiles();
                }
            } catch (Throwable ignored) {
            }
        }
        if (children == null || children.length == 0) {
            return listWithShellFallback(dir, showHidden);
        }
        List<WorkspaceStorageEngine.FileEntry> entries = new ArrayList<>(children.length);
        for (File f : children) {
            String name = f.getName();
            boolean hidden = name.startsWith(".") || f.isHidden();
            if (!showHidden && hidden && !".recycle".equals(name)) {
                continue;
            }
            boolean isDir = f.isDirectory();
            String ext = extractExtension(name, isDir);
            entries.add(new WorkspaceStorageEngine.FileEntry(
                    name,
                    f.getPath(),
                    isDir,
                    isDir ? 0L : f.length(),
                    f.lastModified(),
                    ext,
                    hidden,
                    f.canWrite(),
                    0
            ));
        }
        return entries;
    }

    /**
     * Fallback for Rockchip / quirky Android vendor kernels where File.listFiles() and NIO
     * DirectoryStream return null or empty despite the directory being readable.
     */
    private static List<WorkspaceStorageEngine.FileEntry> listWithShellFallback(File dir, boolean showHidden) {
        if (dir == null || !dir.exists() || !dir.isDirectory()) {
            return Collections.emptyList();
        }
        List<WorkspaceStorageEngine.FileEntry> out = new ArrayList<>();
        java.lang.Process proc = null;
        try {
            proc = new ProcessBuilder("ls", "-a1", "--", dir.getAbsolutePath())
                    .redirectErrorStream(false)
                    .start();
            try (java.io.BufferedReader br = new java.io.BufferedReader(
                    new java.io.InputStreamReader(proc.getInputStream()))) {
                String line;
                while ((line = br.readLine()) != null) {
                    String name = line.trim();
                    if (name.isEmpty() || ".".equals(name) || "..".equals(name)) continue;
                    boolean hidden = name.startsWith(".");
                    if (!showHidden && hidden && !".recycle".equals(name)) continue;
                    File f = new File(dir, name);
                    boolean isDir = f.isDirectory();
                    out.add(new WorkspaceStorageEngine.FileEntry(
                            name,
                            f.getPath(),
                            isDir,
                            isDir ? 0L : f.length(),
                            f.lastModified(),
                            extractExtension(name, isDir),
                            hidden,
                            f.canWrite(),
                            0
                    ));
                }
            }
            proc.waitFor();
        } catch (Throwable ignored) {
        } finally {
            if (proc != null) proc.destroy();
        }
        return out;
    }

    private static String extractExtension(String name, boolean isDir) {
        if (isDir) return "";
        int dot = name.lastIndexOf('.');
        if (dot >= 0 && dot < name.length() - 1) {
            return name.substring(dot + 1).toLowerCase(Locale.US);
        }
        return "";
    }

    /**
     * Warm-loads a directory into cache on a low-priority background thread (e.g. parent folder)
     * so tapping Back or Up is instantaneous.
     */
    public static void prefetchDirectory(final String dirPath, final boolean showHidden) {
        if (dirPath == null || dirPath.isEmpty()) return;
        PREFETCH_POOL.execute(new Runnable() {
            @Override
            public void run() {
                try {
                    if (getFreshCachedDirectory(dirPath, showHidden, DEFAULT_CACHE_TTL_MS) == null) {
                        readDirectoryFast(dirPath, showHidden, false);
                    }
                } catch (Throwable ignored) {
                }
            }
        });
    }

    /**
     * Runs a batch of CPU-bound tasks across all available CPU cores while preserving result order.
     */
    public static <T> List<T> runParallelCpu(List<? extends Callable<T>> tasks)
            throws InterruptedException, ExecutionException {
        return runParallel(CPU_POOL, tasks);
    }

    /**
     * Runs a batch of I/O-bound tasks across the bounded I/O pool while preserving result order.
     */
    public static <T> List<T> runParallelIo(List<? extends Callable<T>> tasks)
            throws InterruptedException, ExecutionException {
        return runParallel(IO_POOL, tasks);
    }

    private static <T> List<T> runParallel(ExecutorService pool, List<? extends Callable<T>> tasks)
            throws InterruptedException, ExecutionException {
        if (tasks == null || tasks.isEmpty()) {
            return Collections.emptyList();
        }
        if (tasks.size() == 1) {
            try {
                return Collections.singletonList(tasks.get(0).call());
            } catch (Exception e) {
                throw new ExecutionException(e);
            }
        }
        CompletionService<IndexedResult<T>> cs = new ExecutorCompletionService<>(pool);
        int n = tasks.size();
        for (int i = 0; i < n; i++) {
            final int index = i;
            final Callable<T> task = tasks.get(i);
            cs.submit(new Callable<IndexedResult<T>>() {
                @Override
                public IndexedResult<T> call() throws Exception {
                    return new IndexedResult<>(index, task.call());
                }
            });
        }
        ArrayList<T> ordered = new ArrayList<>(Collections.<T>nCopies(n, null));
        for (int i = 0; i < n; i++) {
            Future<IndexedResult<T>> future = cs.take();
            IndexedResult<T> res = future.get();
            ordered.set(res.index, res.value);
        }
        return ordered;
    }

    private static final class IndexedResult<T> {
        final int index;
        final T value;

        IndexedResult(int index, T value) {
            this.index = index;
            this.value = value;
        }
    }

    private static final class PriorityThreadFactory implements ThreadFactory {
        private final String prefix;
        private final int osPriority;
        private final AtomicInteger seq = new AtomicInteger(1);

        PriorityThreadFactory(String prefix, int osPriority) {
            this.prefix = prefix;
            this.osPriority = osPriority;
        }

        @Override
        public Thread newThread(final Runnable r) {
            Thread t = new Thread(new Runnable() {
                @Override
                public void run() {
                    try {
                        Process.setThreadPriority(osPriority);
                    } catch (Throwable ignored) {
                    }
                    r.run();
                }
            }, prefix + "-" + seq.getAndIncrement());
            t.setDaemon(true);
            return t;
        }
    }
}
