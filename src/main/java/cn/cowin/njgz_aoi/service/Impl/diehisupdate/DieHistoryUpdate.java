package cn.cowin.njgz_aoi.service.Impl.diehisupdate;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;

public class DieHistoryUpdate {
    // 数据库连接信息
    private static final String DB_B_URL = "jdbc:oracle:thin:@172.18.11.200:1521/orclpdb";
    private static final String DB_B_USER = "mes";
    private static final String DB_B_PASSWORD = "7sK$pR9!qL2&O";

    // 预期返回的数据量
    private static final int EXPECTED_ROW_COUNT = 463;

    public static void main(String[] args) {
        Connection conn = null;
        PreparedStatement diePs = null;
        ResultSet dieRs = null;

        try {
            // 1. 加载Oracle驱动
            Class.forName("oracle.jdbc.driver.OracleDriver");

            // 2. 获取数据库连接并设置事务手动提交
            conn = DriverManager.getConnection(DB_B_URL, DB_B_USER, DB_B_PASSWORD);
            conn.setAutoCommit(false);

            // 3. 查询DIEHISTORY表所有需要的字段
            String dieQuerySql = "  SELECT *\n" +
                    "                  FROM DIEHISTORY d\n" +
                    "                  WHERE ROWID IN (\n" +
                    "                      SELECT rid\n" +
                    "                      FROM (\n" +
                    "                               SELECT ROWID                                         AS rid,\n" +
                    "                                      ROW_NUMBER() OVER (\n" +
                    "                                          PARTITION BY TIMEKEY, DIENAME\n" +
                    "                                          ORDER BY LOTNAME DESC\n" +
                    "                                          )                                         AS rn,\n" +
                    "                                      COUNT(*) OVER (PARTITION BY TIMEKEY, DIENAME) AS cnt\n" +
                    "                               FROM DIEHISTORY\n" +
                    "                           )\n" +
                    "                      WHERE rn =1\n" +
                    "                        AND cnt > 1 -- 取每组中LOTNAME最大的一条，且该组有重复记录\n" +
                    "                  )\n" +
                    "                  ORDER BY TIMEKEY DESC";
            diePs = conn.prepareStatement(dieQuerySql);
            dieRs = diePs.executeQuery();

            // 4. 封装结果集并校验数据量
            List<DieHistory> dieHistoryList = new ArrayList<>();
            while (dieRs.next()) {
                DieHistory die = new DieHistory();
                die.setDieName(dieRs.getString("DIENAME"));
                die.setLotName(dieRs.getString("LOTNAME"));
                die.setCarrierName(dieRs.getString("CARRIERNAME"));
                die.setLastEventName(dieRs.getString("LASTEVENTNAME"));
                die.setLastEventTime(dieRs.getTimestamp("LASTEVENTTIME"));
                die.setLastEventTimeKey(dieRs.getString("LASTEVENTTIMEKEY"));
                die.setTimeKey(dieRs.getString("TIMEKEY")); // 新增读取TIMEKEY字段
                dieHistoryList.add(die);
            }

            // 数据量不符直接终止程序
            if (dieHistoryList.size() != EXPECTED_ROW_COUNT) {
                System.err.println("错误：DIEHISTORY表返回" + dieHistoryList.size() + "条数据，预期463条，程序终止！");
                System.exit(1);
            }

            // 5. 循环处理每条数据
            int successCount = 0;
            for (DieHistory die : dieHistoryList) {
                // 5.1 获取LOTHISTORY最新数据
                LotHistory lotHistory = getLatestLotHistory(conn, die.getLotName());
                if (lotHistory == null) {
                    System.out.println("跳过：LOTNAME=" + die.getLotName() + " 无匹配的ExchangeLot记录");
                    continue;
                }

                // 5.2 校验更新条件匹配行数（新增TIMEKEY条件）
                int affectedCount = getUpdateAffectedCount(conn, die);
                if (affectedCount != 1) {
                    System.out.println("跳过：DIENAME=" + die.getDieName() + " 匹配" + affectedCount + "条数据，不满足更新条件");
                    continue;
                }

                // 5.3 执行更新
                updateDieHistory(conn, die, lotHistory);
                successCount++;
            }

            // 6. 提交事务并输出结果
            conn.commit();
            System.out.println("执行完成！共处理" + dieHistoryList.size() + "条数据，成功更新" + successCount + "条");

        } catch (ClassNotFoundException e) {
            System.err.println("驱动加载失败：" + e.getMessage());
            e.printStackTrace();
        } catch (SQLException e) {
            System.err.println("数据库操作异常：" + e.getMessage());
            e.printStackTrace();
            // 异常回滚
            try {
                if (conn != null) conn.rollback();
            } catch (SQLException rollbackEx) {
                rollbackEx.printStackTrace();
            }
        } finally {
            // 7. 关闭资源
            try {
                if (dieRs != null) dieRs.close();
                if (diePs != null) diePs.close();
                if (conn != null) conn.close();
            } catch (SQLException e) {
                e.printStackTrace();
            }
        }
    }

    /**
     * 查询LOTHISTORY表中指定LOTNAME且LASTEVENTNAME='ExchangeLot'的最新数据
     */
    private static LotHistory getLatestLotHistory(Connection conn, String lotName) throws SQLException {
        String lotQuerySql = "SELECT LASTEVENTNAME, LASTEVENTTIME, LASTEVENTTIMEKEY, TIMEKEY " +
                "FROM LOTHISTORY " +
                "WHERE LOTNAME = ? AND LASTEVENTNAME = 'ExchangeLot' " +
                "ORDER BY LASTEVENTTIME DESC " +
                "FETCH FIRST 1 ROWS ONLY"; // Oracle 12c+ 取最新一条

        try (PreparedStatement ps = conn.prepareStatement(lotQuerySql)) {
            ps.setString(1, lotName);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    LotHistory lot = new LotHistory();
                    lot.setLastEventName(rs.getString("LASTEVENTNAME"));
                    lot.setLastEventTime(rs.getTimestamp("LASTEVENTTIME"));
                    lot.setLastEventTimeKey(rs.getString("LASTEVENTTIMEKEY"));
                    lot.setTimeKey(rs.getString("TIMEKEY"));
                    return lot;
                }
            }
        }
        return null;
    }

    /**
     * 查询更新条件匹配的行数（新增TIMEKEY条件）
     */
    private static int getUpdateAffectedCount(Connection conn, DieHistory die) throws SQLException {
        String countSql = "SELECT COUNT(*) " +
                "FROM DIEHISTORY " +
                "WHERE DIENAME = ? AND LOTNAME = ? AND CARRIERNAME = ? AND TIMEKEY = ?";

        try (PreparedStatement ps = conn.prepareStatement(countSql)) {
            ps.setString(1, die.getDieName());
            ps.setString(2, die.getLotName());
            ps.setString(3, die.getCarrierName());
            ps.setString(4, die.getTimeKey()); // 新增TIMEKEY参数

            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return rs.getInt(1);
                }
            }
        }
        return 0;
    }

    /**
     * 更新DIEHISTORY表指定字段
     */
    private static void updateDieHistory(Connection conn, DieHistory die, LotHistory lot) throws SQLException {
        String updateSql = "UPDATE DIEHISTORY " +
                "SET LASTEVENTNAME = ?, LASTEVENTTIME = ?, LASTEVENTTIMEKEY = ?, TIMEKEY = ? " +
                "WHERE DIENAME = ? AND LOTNAME = ? AND CARRIERNAME = ? AND TIMEKEY = ? " +
                "AND (LASTEVENTNAME = 'ArriveLot' OR LASTEVENTNAME = 'PostRule') ";

        try (PreparedStatement ps = conn.prepareStatement(updateSql)) {
            // 设置更新值（来自LOTHISTORY）
            ps.setString(1, lot.getLastEventName());
            ps.setTimestamp(2, lot.getLastEventTime());
            ps.setString(3, lot.getLastEventTimeKey());
            ps.setString(4, lot.getTimeKey());
            // 设置更新条件（包含TIMEKEY）
            ps.setString(5, die.getDieName());
            ps.setString(6, die.getLotName());
            ps.setString(7, die.getCarrierName());
            ps.setString(8, die.getTimeKey());

            ps.executeUpdate();
        }
    }

    // DIEHISTORY实体类（包含TIMEKEY）
    static class DieHistory {
        private String dieName;
        private String lotName;
        private String carrierName;
        private String lastEventName;
        private Timestamp lastEventTime;
        private String lastEventTimeKey;
        private String timeKey; // 新增TIMEKEY属性

        // Getter & Setter
        public String getDieName() { return dieName; }
        public void setDieName(String dieName) { this.dieName = dieName; }
        public String getLotName() { return lotName; }
        public void setLotName(String lotName) { this.lotName = lotName; }
        public String getCarrierName() { return carrierName; }
        public void setCarrierName(String carrierName) { this.carrierName = carrierName; }
        public String getLastEventName() { return lastEventName; }
        public void setLastEventName(String lastEventName) { this.lastEventName = lastEventName; }
        public Timestamp getLastEventTime() { return lastEventTime; }
        public void setLastEventTime(Timestamp lastEventTime) { this.lastEventTime = lastEventTime; }
        public String getLastEventTimeKey() { return lastEventTimeKey; }
        public void setLastEventTimeKey(String lastEventTimeKey) { this.lastEventTimeKey = lastEventTimeKey; }
        public String getTimeKey() { return timeKey; } // TIMEKEY Getter
        public void setTimeKey(String timeKey) { this.timeKey = timeKey; } // TIMEKEY Setter
    }

    // LOTHISTORY实体类
    static class LotHistory {
        private String lastEventName;
        private Timestamp lastEventTime;
        private String lastEventTimeKey;
        private String timeKey;

        // Getter & Setter
        public String getLastEventName() { return lastEventName; }
        public void setLastEventName(String lastEventName) { this.lastEventName = lastEventName; }
        public Timestamp getLastEventTime() { return lastEventTime; }
        public void setLastEventTime(Timestamp lastEventTime) { this.lastEventTime = lastEventTime; }
        public String getLastEventTimeKey() { return lastEventTimeKey; }
        public void setLastEventTimeKey(String lastEventTimeKey) { this.lastEventTimeKey = lastEventTimeKey; }
        public String getTimeKey() { return timeKey; }
        public void setTimeKey(String timeKey) { this.timeKey = timeKey; }
    }
}