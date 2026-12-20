package com.novelstats;

import com.intellij.openapi.diagnostic.Logger;
import com.intellij.openapi.editor.Document;
import com.intellij.openapi.editor.Editor;
import com.intellij.openapi.editor.event.DocumentEvent;
import com.intellij.openapi.editor.event.DocumentListener;
import com.intellij.openapi.editor.event.EditorFactoryEvent;
import com.intellij.openapi.editor.event.EditorFactoryListener;
import com.intellij.openapi.fileEditor.FileDocumentManager;
import com.intellij.openapi.vfs.VirtualFile;
import org.jetbrains.annotations.NotNull;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 即时统计监听器：在编辑器文档变化的第一时间记账，让看板立刻响应打字。
 * 它是 StatsService 定时轮询的补充——轮询负责兜底（覆盖插件加载前就恢复的编辑器），
 * 本监听器负责即时性。两者都走 recordChange，幂等，不会重复计数。
 */
public final class RealtimeStatsListener implements EditorFactoryListener {

    private static final Logger LOG = Logger.getInstance(RealtimeStatsListener.class);

    private final Map<Editor, DocumentListener> listeners = new ConcurrentHashMap<>();

    @Override
    public void editorCreated(@NotNull EditorFactoryEvent event) {
        Editor editor = event.getEditor();
        Document doc = editor.getDocument();
        DocumentListener listener = new DocumentListener() {
            @Override
            public void documentChanged(@NotNull DocumentEvent e) {
                try {
                    VirtualFile file = FileDocumentManager.getInstance().getFile(doc);
                    if (file == null || !file.isInLocalFileSystem()) return;
                    if (!StatsService.isNovelFile(file.getName())) return;

                    String text = doc.getText();
                    int count = StatsService.countWords(text);
                    String chapter = StatsService.extractChapter(text, file.getName());
                    StatsService.getInstance().recordChange(file.getPath(), count, chapter);
                } catch (Throwable t) {
                    LOG.warn("实时统计失败: " + t.getMessage(), t);
                }
            }
        };
        doc.addDocumentListener(listener);
        listeners.put(editor, listener);
    }

    @Override
    public void editorReleased(@NotNull EditorFactoryEvent event) {
        Editor editor = event.getEditor();
        DocumentListener listener = listeners.remove(editor);
        if (listener != null) {
            try {
                editor.getDocument().removeDocumentListener(listener);
            } catch (Throwable ignored) {
                // 文档可能已释放，忽略
            }
        }
    }
}
