package cn.cowin.njgz_aoi.service.Impl.topic;

import java.sql.*;
import java.util.Timer;
import java.util.TimerTask;
import java.awt.Toolkit;
import javax.swing.JOptionPane;

/**
 * Oracle数据库定时查询提醒程序
 * 功能：每10秒查询LOT表，有数据则弹出大窗口提示 + 播放系统提示音
 */
public class OracleQueryReminder {

    // -------------------------- 配置项（请修改为你的信息）--------------------------
    private static final String DB_URL = "jdbc:oracle:thin:@172.18.11.200:1521/orclpdb"; // 数据库连接地址
    private static final String DB_USER = "mes"; // 数据库用户名
    private static final String DB_PASSWORD = "7sK$pR9!qL2&O"; // 数据库密码
    private static final String QUERY_SQL = "SELECT lotname, " +
            "CARRIERNAME, " +
            "PRODUCTQUANTITY, " +
            "LOTPROCESSSTATE, " +
            "CURRENTRULE, " +
            "STEPSTATE, " +
            "PRODUCTSPECNAME, " +
            "MAINFLOWNAME, " +
            "SUBFLOWNAME, " +
            "STEPNAME, " +
            "LASTEVENTTIME, " +
            "LASTEVENTNAME, " +
            "LOTSTATEDISPLAY " +
            "FROM LOT L " +
            "WHERE LOTSTATEDISPLAY = 'Active' " +
            "  AND LASTEVENTNAME != 'UndoFinish' " +
            "  AND LOTPROCESSSTATE != 'End' " +
            "  AND ( " +
            "        (L.LOTPROCESSSTATE != 'Wait' and l.CURRENTRULE = 'JobPrep') " +
            "        OR (L.LOTPROCESSSTATE not in('SELE','Load','RESV') and l.CURRENTRULE = 'TrackIn') " +
            "        OR (L.LOTPROCESSSTATE != 'Run' and l.CURRENTRULE = 'TrackOut')" +
            "      ) " +
            "ORDER BY LASTEVENTTIME DESC";
    private static final long INTERVAL = 6 * 30 * 1000; // 10秒执行一次// --------------------------------------------------------------------------------

    public static void main(String[] args) {
        // 初始化定时任务（非守护线程，保证程序持续运行）
        Timer timer = new Timer("OracleQueryTimer", false);
        timer.scheduleAtFixedRate(new QueryTask(), 0, INTERVAL);

        System.out.println("程序已启动，每10秒查询LOT表数据...");
        System.out.println("查询到数据会弹出大窗口提示 + 播放提示音");
        System.out.println("停止程序：关闭窗口 / 按 Ctrl+C");

        // 让主线程持续运行，避免进程退出
        synchronized (OracleQueryReminder.class) {
            try {
                OracleQueryReminder.class.wait();
            } catch (InterruptedException e) {
                System.err.println("程序被中断：" + e.getMessage());
                timer.cancel(); // 终止定时任务
            }
        }
    }

    /**
     * 定时查询任务
     */
    static class QueryTask extends TimerTask {
        // 复用数据库连接，减少资源消耗
        private static Connection conn = null;

        @Override
        public void run() {
            Statement stmt = null;
            ResultSet rs = null;

            try {
                // 1. 加载Oracle驱动
                Class.forName("oracle.jdbc.driver.OracleDriver");

                // 2. 复用数据库连接
                if (conn == null || conn.isClosed()) {
                    conn = DriverManager.getConnection(DB_URL, DB_USER, DB_PASSWORD);
                }

                // 3. 执行查询（设置5秒超时，避免卡住）
                stmt = conn.createStatement();
                stmt.setQueryTimeout(5);
                rs = stmt.executeQuery(QUERY_SQL);

                // 4. 处理查询结果
                boolean hasData = false;
                StringBuilder dataInfo = new StringBuilder();
                int count = 0;

                // 遍历结果（最多显示20条，避免弹窗内容过长）
                while (rs.next() && count < 20) {
                    hasData = true;
                    count++;
                    dataInfo.append("【批次】").append(rs.getString("lotname"))
                            .append("\n【状态】").append(rs.getString("LOTPROCESSSTATE"))
                            .append("\n【当前规则】").append(rs.getString("CURRENTRULE"))
                            .append("\n【步骤】").append(rs.getString("STEPNAME"))
                            .append("\n【最后操作时间】").append(rs.getString("LASTEVENTTIME"))
                            .append("\n-------------------------\n");
                }

                // 有数据时触发提示
                if (hasData) {
                    String title = "LOT表检测到数据";
                    String message = "共找到 " + count + " 条异常数据：\n\n" + dataInfo;

                    // 大窗口弹窗提示（手动点击确定才关闭）
                    showBigDialog(title, message);
                    // 播放系统提示音
                    playAlertSound();

                    System.out.println("[" + new java.util.Date() + "] 检测到 " + count + " 条数据，已弹出提示并播放声音");
                } else {
                    System.out.println("[" + new java.util.Date() + "] 未查询到符合条件的数据");
                }

            } catch (ClassNotFoundException e) {
                System.err.println("Oracle驱动加载失败：" + e.getMessage());
            } catch (SQLException e) {
                System.err.println("数据库操作异常：" + e.getMessage());
            } catch (Exception e) {
                System.err.println("程序执行异常：" + e.getMessage());
            } finally {
                // 关闭ResultSet和Statement（连接复用）
                try { if (rs != null) rs.close(); } catch (SQLException e) {}
                try { if (stmt != null) stmt.close(); } catch (SQLException e) {}
            }
        }

        /**
         * 大窗口弹窗提示（醒目、可手动关闭）
         */
        private void showBigDialog(String title, String message) {
            JOptionPane.showMessageDialog(
                    null,        // 父窗口为null，弹窗居中显示
                    message,     // 弹窗内容
                    title,       // 弹窗标题
                    JOptionPane.WARNING_MESSAGE // 警告样式（黄色感叹号，更醒目）
            );
        }

        /**
         * 播放系统提示音（跨平台兼容）
         */
        private void playAlertSound() {
            try {
                Toolkit.getDefaultToolkit().beep();
            } catch (Exception e) {
                System.err.println("播放提示音失败：" + e.getMessage());
            }
        }
    }

    // 程序退出时自动关闭数据库连接，避免资源泄漏
    static {
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            try {
                if (QueryTask.conn != null && !QueryTask.conn.isClosed()) {
                    QueryTask.conn.close();
                    System.out.println("数据库连接已关闭");
                }
            } catch (SQLException e) {
                System.err.println("关闭数据库连接失败：" + e.getMessage());
            }
        }));
    }
}