package com.example.core;

import android.util.LruCache;

import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Refactored project storage engine for Dex Editor++.
 *
 * Uses short SHA-256 content-keyed filenames (flat 2-char bucket shard) plus an atomic
 * JSON index mapping arbitrary long/deeply-nested obfuscated Smali class descriptors
 * (e.g. Lio/a/b/c/.../VeryLongObfuscatedClassName;) without ever hitting OS path-length limits.
 * Backed by an in-memory LRU cache for fast repeated read/write performance.
 */
public final class DexProjectStorage {

    private static final int MEMORY_CACHE_BYTES = 4 * 1024 * 1024;
    private static final String INDEX_FILE = "index.json";

    private final File projectDir;
    private final Map<String, String> descriptorToKey = new LinkedHashMap<>();
    private final LruCache<String, String> memCache = new LruCache<String, String>(MEMORY_CACHE_BYTES) {
        @Override
        protected int sizeOf(String key, String value) {
            return Math.max(1, value.length() * 2);
        }
    };
    private boolean indexDirty = false;

    public DexProjectStorage(File projectsRoot, String projectId) {
        String safeId = shortHash(projectId == null ? "default" : projectId);
        this.projectDir = new File(projectsRoot, safeId);
        if (!this.projectDir.exists()) {
            //noinspection ResultOfMethodCallIgnored
            this.projectDir.mkdirs();
        }
        loadIndex();
    }

    public File getProjectDir() {
        return projectDir;
    }

    public synchronized void putClassSmali(String classDescriptor, String smaliText) {
        if (classDescriptor == null || smaliText == null) return;
        String key = descriptorToKey.get(classDescriptor);
        if (key == null) {
            key = "c_" + shortHash(classDescriptor);
            descriptorToKey.put(classDescriptor, key);
            indexDirty = true;
        }
        memCache.put(key, smaliText);
        writeShardedFile(key, smaliText);
    }

    public synchronized String getClassSmali(String classDescriptor) {
        if (classDescriptor == null) return null;
        String key = descriptorToKey.get(classDescriptor);
        if (key == null) return null;
        String cached = memCache.get(key);
        if (cached != null) return cached;
        String loaded = readShardedFile(key);
        if (loaded != null) {
            memCache.put(key, loaded);
        }
        return loaded;
    }

    public synchronized boolean containsClass(String classDescriptor) {
        return classDescriptor != null && descriptorToKey.containsKey(classDescriptor);
    }

    public synchronized List<String> listDescriptors() {
        List<String> list = new ArrayList<>(descriptorToKey.keySet());
        Collections.sort(list);
        return list;
    }

    public synchronized int size() {
        return descriptorToKey.size();
    }

    public synchronized void flushIndex() {
        if (!indexDirty) return;
        try {
            JSONObject obj = new JSONObject();
            for (Map.Entry<String, String> e : descriptorToKey.entrySet()) {
                obj.put(e.getKey(), e.getValue());
            }
            File idxFile = new File(projectDir, INDEX_FILE);
            File tmp = new File(projectDir, INDEX_FILE + ".tmp");
            try (FileOutputStream fos = new FileOutputStream(tmp)) {
                fos.write(obj.toString().getBytes(StandardCharsets.UTF_8));
                fos.flush();
            }
            if (!tmp.renameTo(idxFile)) {
                //noinspection ResultOfMethodCallIgnored
                idxFile.delete();
                //noinspection ResultOfMethodCallIgnored
                tmp.renameTo(idxFile);
            }
            indexDirty = false;
        } catch (Throwable ignored) {
        }
    }

    public synchronized void clear() {
        memCache.evictAll();
        descriptorToKey.clear();
        indexDirty = false;
        WorkspaceStorageEngine.deleteRecursively(projectDir);
        //noinspection ResultOfMethodCallIgnored
        projectDir.mkdirs();
    }

    private void loadIndex() {
        File idxFile = new File(projectDir, INDEX_FILE);
        if (!idxFile.isFile()) return;
        try {
            byte[] bytes = readAll(idxFile);
            JSONObject obj = new JSONObject(new String(bytes, StandardCharsets.UTF_8));
            Iterator<String> it = obj.keys();
            while (it.hasNext()) {
                String desc = it.next();
                String key = obj.optString(desc, "");
                if (!key.isEmpty()) descriptorToKey.put(desc, key);
            }
        } catch (Throwable ignored) {
        }
    }

    private File shardFileForKey(String key) {
        String bucket = key.length() >= 4 ? key.substring(2, 4) : "00";
        File dir = new File(projectDir, bucket);
        if (!dir.exists()) {
            //noinspection ResultOfMethodCallIgnored
            dir.mkdirs();
        }
        return new File(dir, key + ".s");
    }

    private void writeShardedFile(String key, String text) {
        try {
            File target = shardFileForKey(key);
            File tmp = new File(target.getParentFile(), target.getName() + ".tmp");
            try (FileOutputStream fos = new FileOutputStream(tmp)) {
                fos.write(text.getBytes(StandardCharsets.UTF_8));
                fos.flush();
            }
            if (!tmp.renameTo(target)) {
                //noinspection ResultOfMethodCallIgnored
                target.delete();
                //noinspection ResultOfMethodCallIgnored
                tmp.renameTo(target);
            }
        } catch (IOException ignored) {
        }
    }

    private String readShardedFile(String key) {
        File target = shardFileForKey(key);
        if (!target.isFile()) return null;
        try {
            return new String(readAll(target), StandardCharsets.UTF_8);
        } catch (IOException ignored) {
            return null;
        }
    }

    private static byte[] readAll(File f) throws IOException {
        try (FileInputStream fis = new FileInputStream(f);
             ByteArrayOutputStream baos = new ByteArrayOutputStream((int) Math.min(f.length(), 65536))) {
            byte[] buf = new byte[16 * 1024];
            int n;
            while ((n = fis.read(buf)) > 0) baos.write(buf, 0, n);
            return baos.toByteArray();
        }
    }

    public static String shortHash(String input) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] digest = md.digest(input.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder(16);
            for (int i = 0; i < 8; i++) {
                sb.append(String.format("%02x", digest[i] & 0xFF));
            }
            return sb.toString();
        } catch (Exception e) {
            return Integer.toHexString(input.hashCode());
        }
    }
}
