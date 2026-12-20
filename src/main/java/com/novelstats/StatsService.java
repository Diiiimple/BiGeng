package com.novelstats;

import com.intellij.openapi.application.ApplicationManager;
import com.intellij.openapi.components.Service;
import com.intellij.openapi.diagnostic.Logger;
import com.intellij.openapi.editor.Document;
import com.intellij.openapi.editor.Editor;
import com.intellij.openapi.editor.EditorFactory;
import com.intellij.openapi.fileEditor.FileDocumentManager;
import com.intellij.openapi.vfs.VirtualFile;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.concurrent.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 统计数据服务（应用级单例）。
 *
 * 数据结构：
 * {
 *   "lastCount": { "<文件绝对路径>": 上次统计到的字数 },
 *   "daily": { "<文件绝对路径>": { "yyyy-MM-dd": 当天净变化字数（可正可负） } },
 *   "chapterNames": { "<文件绝对路径>": 章节标题 }
 * }
 *
 * 统计口径：中文按"字"计数（每个汉字/标点算 1），数字每个算 1，英文按连续单词算 1，忽略空白。
 * 自动监测：定时轮询所有打开的编辑器 + 文档变化事件双驱动，净变化 = 当前字数 - 上次字数，
 * 可正可负（删字为负），累加到当天。累计总字数 = 文件当前真实字数。
 */
@Service
public final class StatsService {

    private static final Logger LOG = Logger.getInstance(StatsService.class);
    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd");
    private static final Pattern HEADING = Pattern.compile("^#{1,6}\\s+(.+?)\\s*$", Pattern.MULTILINE);

    // 数据文件放在用户主目录，跨项目共享，避免污染小说工程目录
    private static final Path DATA_DIR = Paths.get(System.getProperty("user.home"), ".novel-writer-stats");
    private static final Path DATA_FILE = DATA_DIR.resolve("stats.json");
    private static final Path DEBUG_FILE = DATA_DIR.resolve("debug.log");

    private final Map<String, Integer> lastCount = new LinkedHashMap<>();
    private final Map<String, Map<String, Integer>> daily = new LinkedHashMap<>();
    private final Map<String, String> chapterNames = new LinkedHashMap<>();

    // 数据变更监听器：实时统计后通知看板刷新
    private final CopyOnWriteArrayList<Runnable> changeListeners = new CopyOnWriteArrayList<>();

    // 延迟写盘 + 定时轮询共用调度器
    private final ScheduledExecutorService scheduler = Executors.newSingleThreadScheduledExecutor(r -> {
        Thread t = new Thread(r, "bigeng-stats");
        t.setDaemon(true);
        return t;
    });
    private final Object saveLock = new Object();
    private ScheduledFuture<?> pendingSave;

    private static int debugCount = 0;

    public static StatsService getInstance() {
        return ApplicationManager.getApplication().getService(StatsService.class);
    }

    public StatsService() {
        load();
        debug("service started, polling enabled");
        startPolling();
    }

    // ---------- 自动监测：定时轮询所有打开的编辑器 ----------

    /**
     * 定时轮询不受"编辑器创建时机"限制：无论编辑器是插件加载前恢复的、还是之后新建的，
     * 都能被扫描到。每 500ms 检查一次所有打开的小说文件字数，有变化就记账。
     */
    private void startPolling() {
        scheduler.scheduleWithFixedDelay(() -> {
            try {
                Runnable scan = () -> {
                    Editor[] editors = EditorFactory.getInstance().getAllEditors();
                    for (Editor editor : editors) {
                        try {
                            Document doc = editor.getDocument();
                            VirtualFile file = FileDocumentManager.getInstance().getFile(doc);
                            if (file == null || !file.isInLocalFileSystem()) continue;
                            if (!isNovelFile(file.getName())) continue;
                            String text = doc.getText();
                            int count = countWords(text);
                            String chapter = extractChapter(text, file.getName());
                            recordChange(file.getPath(), count, chapter);
                        } catch (Throwable inner) {
                            // 单个文档异常不影响其它
                        }
                    }
                };
                // 文档读取需在读动作中执行
                ApplicationManager.getApplication().runReadAction(scan);
            } catch (Throwable t) {
                debug("poll error: " + t.getMessage());
            }
        }, 1200, 500, TimeUnit.MILLISECONDS);
    }

    // ---------- 持久化 ----------

    private synchronized void load() {
        if (!Files.exists(DATA_FILE)) return;
        try {
            String text = new String(Files.readAllBytes(DATA_FILE), StandardCharsets.UTF_8);
            Map<String, Object> root = JsonUtil.parseObject(text);
            readIntMap(root.get("lastCount"), lastCount);
            readNestedIntMap(root.get("daily"), daily);
            readStringMap(root.get("chapterNames"), chapterNames);
        } catch (Exception e) {
            LOG.warn("读取写作统计失败: " + e.getMessage(), e);
        }
    }

    private synchronized void save() {
        try {
            Files.createDirectories(DATA_DIR);
            Map<String, Object> root = new LinkedHashMap<>();
            root.put("lastCount", new LinkedHashMap<>(lastCount));
            root.put("daily", new LinkedHashMap<>(daily));
            root.put("chapterNames", new LinkedHashMap<>(chapterNames));
            String json = JsonUtil.stringify(root);
            Path tmp = DATA_FILE.resolveSibling("stats.json.tmp");
            Files.write(tmp, json.getBytes(StandardCharsets.UTF_8));
            try {
                Files.move(tmp, DATA_FILE, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException am) {
                Files.move(tmp, DATA_FILE, StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException e) {
            LOG.warn("保存写作统计失败: " + e.getMessage(), e);
        }
    }

    /** 防抖写盘：250ms 内的连续变化合并成一次磁盘写入。 */
    private void scheduleSave() {
        synchronized (saveLock) {
            if (pendingSave != null) pendingSave.cancel(false);
            pendingSave = scheduler.schedule(() -> {
                save();
                synchronized (saveLock) { pendingSave = null; }
            }, 250, TimeUnit.MILLISECONDS);
        }
    }

    /** 立即写盘（关闭/刷新时调用），取消待执行的延迟写入。 */
    public void flush() {
        synchronized (saveLock) {
            if (pendingSave != null) { pendingSave.cancel(false); pendingSave = null; }
        }
        save();
    }

    @SuppressWarnings("unchecked")
    private static void readIntMap(Object o, Map<String, Integer> out) {
        if (!(o instanceof Map)) return;
        for (Map.Entry<?, ?> e : ((Map<?, ?>) o).entrySet()) {
            out.put(String.valueOf(e.getKey()), toInt(e.getValue()));
        }
    }

    @SuppressWarnings("unchecked")
    private static void readNestedIntMap(Object o, Map<String, Map<String, Integer>> out) {
        if (!(o instanceof Map)) return;
        for (Map.Entry<?, ?> e : ((Map<?, ?>) o).entrySet()) {
            Map<String, Integer> inner = new LinkedHashMap<>();
            readIntMap(e.getValue(), inner);
            out.put(String.valueOf(e.getKey()), inner);
        }
    }

    @SuppressWarnings("unchecked")
    private static void readStringMap(Object o, Map<String, String> out) {
        if (!(o instanceof Map)) return;
        for (Map.Entry<?, ?> e : ((Map<?, ?>) o).entrySet()) {
            out.put(String.valueOf(e.getKey()), String.valueOf(e.getValue()));
        }
    }

    private static int toInt(Object o) {
        if (o instanceof Number) return ((Number) o).intValue();
        if (o instanceof String) {
            try { return Integer.parseInt((String) o); } catch (NumberFormatException ignored) {}
        }
        return 0;
    }

    // ---------- 核心统计 ----------

    /**
     * 记录字数变化：净变化 = 当前字数 - 上次字数，可正可负。
     * 首次纳入时 previous=0，因此当前字数整体计入当天（作为起点）。
     * 幂等：同一字数重复调用 delta=0，不会重复计数。
     */
    public synchronized int recordChange(String filePath, int currentCount, String chapterName) {
        int previous = lastCount.getOrDefault(filePath, 0);
        int delta = currentCount - previous;
        lastCount.put(filePath, currentCount);

        if (chapterName != null && !chapterName.isBlank()) {
            chapterNames.put(filePath, chapterName);
        }

        if (delta != 0) {
            String today = LocalDate.now().format(DATE_FMT);
            daily.computeIfAbsent(filePath, k -> new LinkedHashMap<>())
                  .merge(today, delta, Integer::sum);
            scheduleSave();
            debug("change " + baseName(filePath) + " delta=" + delta + " current=" + currentCount);
            notifyChanged();
        }
        return delta;
    }

    private void notifyChanged() {
        for (Runnable r : changeListeners) {
            try { r.run(); } catch (Throwable t) { LOG.warn("刷新统计看板失败", t); }
        }
    }

    public void addChangeListener(Runnable r) { changeListeners.add(r); }
    public void removeChangeListener(Runnable r) { changeListeners.remove(r); }

    /** 数据文件完整路径（供 UI 展示）。 */
    public String getDataFilePath() {
        return DATA_FILE.toString();
    }

    // ---------- 查询 ----------

    /** 某天的净变化字数（可能为负）。 */
    public synchronized int wordsOn(LocalDate date) {
        String key = date.format(DATE_FMT);
        int sum = 0;
        for (Map<String, Integer> m : daily.values()) {
            sum += m.getOrDefault(key, 0);
        }
        return sum;
    }

    /** 某天有变化记录的文件数。 */
    public synchronized int filesOn(LocalDate date) {
        String key = date.format(DATE_FMT);
        int count = 0;
        for (Map<String, Integer> m : daily.values()) {
            if (m.getOrDefault(key, 0) != 0) count++;
        }
        return count;
    }

    /** 某月的净变化字数（可能为负）。 */
    public synchronized int wordsInMonth(int year, int month) {
        String prefix = String.format("%04d-%02d-", year, month);
        int sum = 0;
        for (Map<String, Integer> m : daily.values()) {
            for (Map.Entry<String, Integer> e : m.entrySet()) {
                if (e.getKey().startsWith(prefix)) sum += e.getValue();
            }
        }
        return sum;
    }

    /** 某月有写作/删改记录的天数。 */
    public synchronized int activeDaysInMonth(int year, int month) {
        String prefix = String.format("%04d-%02d-", year, month);
        Set<String> days = new HashSet<>();
        for (Map<String, Integer> m : daily.values()) {
            for (Map.Entry<String, Integer> e : m.entrySet()) {
                if (e.getKey().startsWith(prefix) && e.getValue() != 0) days.add(e.getKey());
            }
        }
        return days.size();
    }

    /** 累计净字数 = 各文件当前字数之和（删掉的字已扣回）。 */
    public synchronized int totalWords() {
        int sum = 0;
        for (Map<String, Integer> m : daily.values()) {
            for (int v : m.values()) sum += v;
        }
        return sum;
    }

    /** 当前连续有变化的天数（从今天或昨天往前推）。 */
    public synchronized int currentStreak() {
        LocalDate d = LocalDate.now();
        if (wordsOn(d) == 0) {
            d = d.minusDays(1);
            if (wordsOn(d) == 0) return 0;
        }
        int streak = 0;
        while (wordsOn(d) != 0) {
            streak++;
            d = d.minusDays(1);
        }
        return streak;
    }

    /** 该文件是否已纳入统计。 */
    public synchronized boolean isKnown(String filePath) {
        return lastCount.containsKey(filePath);
    }

    /** 每个文件的统计信息。 */
    public synchronized List<FileStat> fileStats() {
        List<FileStat> list = new ArrayList<>();
        for (Map.Entry<String, Integer> e : lastCount.entrySet()) {
            String path = e.getKey();
            Map<String, Integer> m = daily.get(path);
            int total = 0;
            if (m != null) {
                for (int v : m.values()) total += v;
            }
            String chapter = chapterNames.getOrDefault(path, "");
            list.add(new FileStat(path, chapter, e.getValue(), total));
        }
        list.sort((a, b) -> b.wordsTotal - a.wordsTotal);
        return list;
    }

    /** 单个文件的统计。 */
    public static final class FileStat {
        public final String path;
        public final String chapter;
        public final int currentCount;
        public final int wordsTotal;

        FileStat(String path, String chapter, int currentCount, int wordsTotal) {
            this.path = path;
            this.chapter = chapter;
            this.currentCount = currentCount;
            this.wordsTotal = wordsTotal;
        }
    }

    // ---------- 工具方法 ----------

    static boolean isNovelFile(String name) {
        String lower = name.toLowerCase(Locale.ROOT);
        return lower.endsWith(".md") || lower.endsWith(".txt") || lower.endsWith(".markdown");
    }

    /** 取 Markdown 第一个标题作为章节名，否则用文件名。 */
    static String extractChapter(String text, String fileName) {
        Matcher m = HEADING.matcher(text);
        if (m.find()) {
            String title = m.group(1).trim();
            if (!title.isEmpty()) return title;
        }
        int dot = fileName.lastIndexOf('.');
        return dot > 0 ? fileName.substring(0, dot) : fileName;
    }

    private static String baseName(String path) {
        String n = path.replace('\\', '/');
        int i = n.lastIndexOf('/');
        return i >= 0 ? n.substring(i + 1) : n;
    }

    /** 轻量诊断日志（写入 stats.json 同目录，最多 200 行），便于排查实时监测是否工作。 */
    private static synchronized void debug(String msg) {
        if (debugCount++ > 200) return;
        try {
            Files.createDirectories(DATA_DIR);
            String line = LocalDateTime.now().format(DateTimeFormatter.ofPattern("HH:mm:ss")) + " " + msg + "\n";
            Files.write(DEBUG_FILE, line.getBytes(StandardCharsets.UTF_8),
                    StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        } catch (Throwable ignored) {}
    }

    /** 字数统计：中文逐字，数字逐字，英文按单词，忽略空白。 */
    static int countWords(String text) {
        if (text == null || text.isEmpty()) return 0;
        int count = 0;
        boolean inAsciiWord = false;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (Character.isWhitespace(c)) {
                inAsciiWord = false;
            } else if (c >= '0' && c <= '9') {
                // 数字：每个数字算 1 个字（与中文口径统一），并打断英文单词
                count++;
                inAsciiWord = false;
            } else if (c < 128) {
                // ASCII 字母：连续字母算一个"单词"；标点每个算 1
                if (Character.isLetter(c)) {
                    if (!inAsciiWord) { count++; inAsciiWord = true; }
                } else {
                    count++;
                    inAsciiWord = false;
                }
            } else {
                // 非 ASCII（中文汉字、中文标点）：每个算一个字
                count++;
                inAsciiWord = false;
            }
        }
        return count;
    }
}
