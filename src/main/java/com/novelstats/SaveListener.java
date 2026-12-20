package com.novelstats;

import com.intellij.openapi.diagnostic.Logger;
import com.intellij.openapi.editor.Document;
import com.intellij.openapi.fileEditor.FileDocumentManager;
import com.intellij.openapi.fileEditor.FileDocumentManagerListener;
import com.intellij.openapi.vfs.VirtualFile;
import org.jetbrains.annotations.NotNull;

/**
 * 保存监听器：字数已由 RealtimeStatsListener 实时统计，这里只负责在用户
 * 显式保存（Ctrl+S）时立即把数据刷到磁盘，保证数据及时落盘。
 */
public final class SaveListener implements FileDocumentManagerListener {

    private static final Logger LOG = Logger.getInstance(SaveListener.class);

    @Override
    public void beforeDocumentSaving(@NotNull Document document) {
        try {
            VirtualFile file = FileDocumentManager.getInstance().getFile(document);
            if (file == null || !file.isInLocalFileSystem()) return;
            String name = file.getName().toLowerCase(java.util.Locale.ROOT);
            if (!(name.endsWith(".md") || name.endsWith(".txt") || name.endsWith(".markdown"))) return;
            StatsService.getInstance().flush();
        } catch (Throwable t) {
            LOG.warn("保存统计失败: " + t.getMessage(), t);
        }
    }
}
