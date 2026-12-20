package com.novelstats;

import com.intellij.openapi.Disposable;
import com.intellij.ui.JBColor;
import com.intellij.util.ui.JBUI;

import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.time.LocalDate;
import java.time.YearMonth;

/**
 * 小说写作统计工具窗口主面板。
 * 包含：月份导航、统计卡片、月历热力图、每日柱状图、章节文件列表。
 */
public final class StatsPanel extends JPanel implements Disposable {

    private YearMonth viewMonth = YearMonth.now();

    private final JLabel monthLabel = new JLabel();
    private final JLabel cardMonthWords = new JLabel();
    private final JLabel cardActiveDays = new JLabel();
    private final JLabel cardStreak = new JLabel();
    private final JLabel cardTotal = new JLabel();
    private final JLabel footerLabel = new JLabel();

    private final HeatmapPanel heatmap = new HeatmapPanel();
    private final BarChartPanel barChart = new BarChartPanel();
    private final DefaultTableModel fileTableModel = new DefaultTableModel(
            new String[]{"章节", "累计字数", "当前字数", "文件"}, 0) {
        @Override public boolean isCellEditable(int row, int col) { return false; }
    };

    // 实时刷新：数据变化时防抖重绘，避免每次按键都重建整个面板
    private final Timer refreshTimer = new Timer(150, e -> refresh());
    private final Runnable changeListener = this::scheduleRefresh;

    private void scheduleRefresh() {
        if (SwingUtilities.isEventDispatchThread()) {
            refreshTimer.restart();
        } else {
            SwingUtilities.invokeLater(refreshTimer::restart);
        }
    }

    public StatsPanel() {
        refreshTimer.setRepeats(false);
        StatsService.getInstance().addChangeListener(changeListener);

        setLayout(new BorderLayout());
        setBorder(JBUI.Borders.empty(8));
        setBackground(JBColor.background());

        add(buildTopBar(), BorderLayout.NORTH);

        JPanel body = new JPanel();
        body.setLayout(new BoxLayout(body, BoxLayout.Y_AXIS));
        body.setBackground(JBColor.background());

        body.add(buildCards());
        body.add(Box.createVerticalStrut(10));
        body.add(sectionTitle("月历热力图"));
        body.add(heatmap);
        body.add(Box.createVerticalStrut(10));
        body.add(sectionTitle("每日字数"));
        body.add(barChart);
        body.add(Box.createVerticalStrut(10));
        body.add(sectionTitle("章节 / 文件"));
        body.add(buildFileTable());
        body.add(Box.createVerticalStrut(8));
        footerLabel.setFont(footerLabel.getFont().deriveFont(10f));
        footerLabel.setForeground(JBColor.GRAY);
        footerLabel.setAlignmentX(LEFT_ALIGNMENT);
        body.add(footerLabel);

        JScrollPane scroll = new JScrollPane(body);
        scroll.setBorder(null);
        scroll.getVerticalScrollBar().setUnitIncrement(16);
        add(scroll, BorderLayout.CENTER);

        refresh();
    }

    // ---------- 顶部导航 ----------

    private JPanel buildTopBar() {
        JPanel bar = new JPanel(new BorderLayout());
        bar.setBackground(JBColor.background());

        JButton prev = new JButton("◀");
        JButton next = new JButton("▶");
        prev.setToolTipText("上个月");
        next.setToolTipText("下个月");
        prev.addActionListener(e -> { viewMonth = viewMonth.minusMonths(1); refresh(); });
        next.addActionListener(e -> { viewMonth = viewMonth.plusMonths(1); refresh(); });

        JPanel nav = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 0));
        nav.setBackground(JBColor.background());
        nav.add(prev);
        monthLabel.setFont(monthLabel.getFont().deriveFont(Font.BOLD, 15f));
        monthLabel.setHorizontalAlignment(SwingConstants.CENTER);
        monthLabel.setPreferredSize(new Dimension(110, 28));
        nav.add(monthLabel);
        nav.add(next);

        JLabel hint = new JLabel("字数自动实时统计");
        hint.setFont(hint.getFont().deriveFont(11f));
        hint.setForeground(JBColor.GRAY);
        hint.setToolTipText("边写边记，无需手动保存或刷新");

        bar.add(nav, BorderLayout.WEST);
        bar.add(hint, BorderLayout.EAST);
        return bar;
    }

    private JLabel sectionTitle(String text) {
        JLabel l = new JLabel(text);
        l.setFont(l.getFont().deriveFont(Font.BOLD, 12f));
        l.setAlignmentX(LEFT_ALIGNMENT);
        l.setBorder(JBUI.Borders.emptyBottom(4));
        return l;
    }

    // ---------- 统计卡片 ----------

    private JPanel buildCards() {
        JPanel cards = new JPanel(new GridLayout(2, 2, 8, 8));
        cards.setBackground(JBColor.background());
        cards.add(card("本月净增", cardMonthWords, new JBColor(0x2E7D32, 0x66BB6A)));
        cards.add(card("写作天数", cardActiveDays, new JBColor(0x1565C0, 0x64B5F6)));
        cards.add(card("连续天数", cardStreak, new JBColor(0xEF6C00, 0xFFB74D)));
        cards.add(card("累计字数", cardTotal, new JBColor(0x6A1B9A, 0xAB47BC)));
        return cards;
    }

    private JPanel card(String title, JLabel value, Color color) {
        JPanel p = new JPanel();
        p.setLayout(new BoxLayout(p, BoxLayout.Y_AXIS));
        p.setBackground(JBColor.background());
        p.setBorder(BorderFactory.createCompoundBorder(
                JBUI.Borders.customLine(JBColor.border(), 1),
                JBUI.Borders.empty(8, 10)));
        JLabel t = new JLabel(title);
        t.setFont(t.getFont().deriveFont(11f));
        t.setForeground(JBColor.GRAY);
        value.setFont(value.getFont().deriveFont(Font.BOLD, 18f));
        value.setForeground(color);
        p.add(t);
        p.add(Box.createVerticalStrut(2));
        p.add(value);
        return p;
    }

    // ---------- 文件列表 ----------

    private JComponent buildFileTable() {
        JTable table = new JTable(fileTableModel);
        table.setRowHeight(22);
        table.setAutoCreateRowSorter(true);
        table.getColumnModel().getColumn(0).setPreferredWidth(90);
        table.getColumnModel().getColumn(1).setPreferredWidth(70);
        table.getColumnModel().getColumn(2).setPreferredWidth(70);
        table.getColumnModel().getColumn(3).setPreferredWidth(240);
        table.addMouseListener(new MouseAdapter() {
            @Override public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2) {
                    int row = table.getSelectedRow();
                    if (row >= 0) {
                        String path = (String) fileTableModel.getValueAt(row, 3);
                        footerLabel.setText("路径: " + path);
                    }
                }
            }
        });
        return new JScrollPane(table);
    }

    // ---------- 刷新 ----------

    public void refresh() {
        StatsService s = StatsService.getInstance();
        int year = viewMonth.getYear();
        int month = viewMonth.getMonthValue();

        monthLabel.setText(String.format("%d年%02d月", year, month));
        cardMonthWords.setText(String.format("%d 字", s.wordsInMonth(year, month)));
        cardActiveDays.setText(s.activeDaysInMonth(year, month) + " 天");
        cardStreak.setText(s.currentStreak() + " 天");
        cardTotal.setText(String.format("%d 字", s.totalWords()));

        heatmap.setMonth(viewMonth, s);
        barChart.setMonth(viewMonth, s);

        fileTableModel.setRowCount(0);
        for (StatsService.FileStat f : s.fileStats()) {
            fileTableModel.addRow(new Object[]{
                    f.chapter.isEmpty() ? baseName(f.path) : f.chapter,
                    f.wordsTotal,
                    f.currentCount,
                    f.path
            });
        }
        footerLabel.setText("数据文件: " + s.getDataFilePath());
        revalidate();
        repaint();
    }

    private static String baseName(String path) {
        String n = path.replace('\\', '/');
        int i = n.lastIndexOf('/');
        return i >= 0 ? n.substring(i + 1) : n;
    }

    // ============================================================
    // 月历热力图
    // ============================================================
    private static final class HeatmapPanel extends JPanel {
        private YearMonth month;
        private StatsService service;
        private int cell = 34;
        private int gap = 4;

        HeatmapPanel() {
            setBackground(JBColor.background());
            setFont(getFont().deriveFont(10f));
        }

        void setMonth(YearMonth m, StatsService s) {
            this.month = m;
            this.service = s;
            revalidate();
            repaint();
        }

        @Override
        public Dimension getPreferredSize() {
            return new Dimension(7 * (cell + gap) + gap, 7 * (cell + gap) + 34);
        }

        @Override
        protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            if (month == null || service == null) return;
            Graphics2D g2 = (Graphics2D) g.create();
            try {
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                String[] heads = {"一", "二", "三", "四", "五", "六", "日"};
                for (int i = 0; i < 7; i++) {
                    g2.setColor(JBColor.GRAY);
                    g2.drawString(heads[i], gap + i * (cell + gap) + cell / 2 - 4, 14);
                }

                LocalDate first = month.atDay(1);
                int startOffset = first.getDayOfWeek().getValue() - 1; // 周一=0
                int daysInMonth = month.lengthOfMonth();

                for (int d = 1; d <= daysInMonth; d++) {
                    int idx = startOffset + d - 1;
                    int col = idx % 7;
                    int row = idx / 7;
                    int x = gap + col * (cell + gap);
                    int y = 22 + row * (cell + gap);

                    LocalDate date = month.atDay(d);
                    int words = service.wordsOn(date);
                    Color fill = heatColor(words);
                    g2.setColor(fill);
                    g2.fillRoundRect(x, y, cell, cell, 6, 6);
                    g2.setColor(JBColor.border());
                    g2.drawRoundRect(x, y, cell, cell, 6, 6);

                    g2.setColor(words != 0 ? JBColor.WHITE : JBColor.GRAY);
                    String label = String.valueOf(d);
                    FontMetrics fm = g2.getFontMetrics();
                    g2.drawString(label, x + (cell - fm.stringWidth(label)) / 2, y + cell / 2 + 4);
                }
            } finally {
                g2.dispose();
            }
        }

        private Color heatColor(int words) {
            if (words == 0) return new JBColor(0xF5F5F5, 0x2B2B2B);
            if (words < 0) {
                // 删字：红色系，删得越多越深
                int n = -words;
                if (n < 500) return new JBColor(0xFFCDD2, 0x8E2A2A);
                if (n < 1500) return new JBColor(0xEF9A9A, 0xA33030);
                if (n < 3000) return new JBColor(0xE57373, 0xB71C1C);
                return new JBColor(0xC62828, 0x8E0000);
            }
            // 写字：绿色系，写得越多越深
            if (words < 500) return new JBColor(0xC8E6C9, 0x2E7D32);
            if (words < 1500) return new JBColor(0x81C784, 0x388E3C);
            if (words < 3000) return new JBColor(0x4CAF50, 0x1B5E20);
            if (words < 6000) return new JBColor(0x2E7D32, 0x0D3B12);
            return new JBColor(0x1B5E20, 0x00220A);
        }
    }

    // ============================================================
    // 每日柱状图
    // ============================================================
    private static final class BarChartPanel extends JPanel {
        private YearMonth month;
        private StatsService service;

        BarChartPanel() {
            setBackground(JBColor.background());
        }

        void setMonth(YearMonth m, StatsService s) {
            this.month = m;
            this.service = s;
            revalidate();
            repaint();
        }

        @Override
        public Dimension getPreferredSize() {
            return new Dimension(360, 150);
        }

        @Override
        protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            if (month == null || service == null) return;
            Graphics2D g2 = (Graphics2D) g.create();
            try {
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                int w = getWidth();
                int h = getHeight();
                int top = 16, bottom = 26, left = 8, right = 8;
                int plotH = h - top - bottom;
                int days = month.lengthOfMonth();
                int slot = (w - left - right) / days;
                int barW = Math.max(2, slot - 2);

                int[] values = new int[days];
                int max = 1, min = 0;
                for (int i = 0; i < days; i++) {
                    values[i] = service.wordsOn(month.atDay(i + 1));
                    if (values[i] > max) max = values[i];
                    if (values[i] < min) min = values[i];
                }
                max = (int) (Math.ceil(max / 500.0) * 500);
                int negMax = (int) (Math.ceil((-min) / 500.0) * 500); // 负数区间的最大绝对值
                int span = max + negMax;
                // 零轴位置：正数区占 plotH*max/span，负数区占 plotH*negMax/span
                int zeroY = top + (int) ((double) max / span * plotH);

                g2.setFont(getFont().deriveFont(9f));
                // 零轴
                g2.setColor(JBColor.border());
                g2.drawLine(left, zeroY, w - right, zeroY);
                // 刻度标注
                g2.setColor(JBColor.GRAY);
                g2.drawString(String.valueOf(max), left, top - 3);
                if (negMax > 0) g2.drawString("-" + negMax, left, h - 10);

                Color up = new JBColor(0x43A047, 0x66BB6A);   // 写字：绿
                Color down = new JBColor(0xE53935, 0xEF5350); // 删字：红
                for (int i = 0; i < days; i++) {
                    int v = values[i];
                    int x = left + i * slot + 1;
                    if (v > 0) {
                        int bh = Math.max(2, (int) ((double) v / max * (zeroY - top)));
                        g2.setColor(up);
                        g2.fillRoundRect(x, zeroY - bh, barW, bh, 3, 3);
                    } else if (v < 0) {
                        int bh = Math.max(2, (int) ((double) (-v) / negMax * (top + plotH - zeroY)));
                        g2.setColor(down);
                        g2.fillRoundRect(x, zeroY, barW, bh, 3, 3);
                    }
                    if (i % 5 == 0 || i == 0) {
                        g2.setColor(JBColor.GRAY);
                        g2.drawString(String.valueOf(i + 1), x, h - 8);
                    }
                }
            } finally {
                g2.dispose();
            }
        }
    }

    @Override
    public void dispose() {
        refreshTimer.stop();
        StatsService.getInstance().removeChangeListener(changeListener);
    }
}
