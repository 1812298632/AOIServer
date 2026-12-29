package cn.cowin.njgz_aoi.service.Impl.diehis;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;

public class DieHistoryUpdate {
    // 数据库连接信息
    private static final String DB_B_URL = "jdbc:oracle:thin:@172.18.11.200:1521/orclpdb";
    private static final String DB_B_USER = "mes";  // B数据库用户名
    private static final String DB_B_PASSWORD = "7sK$pR9!qL2&O";  // B数据库密码

    // 目标数据条数
    private static final int EXPECTED_COUNT = 580;

    public static void main(String[] args) {
        Connection conn = null;
        try {
            // 1. 加载Oracle驱动（Oracle 11g及以上可省略，JDBC4.0自动加载）
            Class.forName("oracle.jdbc.driver.OracleDriver");

            // 2. 获取数据库连接
            conn = DriverManager.getConnection(DB_B_URL, DB_B_USER, DB_B_PASSWORD);
            // 关闭自动提交，确保事务一致性
            conn.setAutoCommit(false);

            // 3. 查询DIEHISTORY表数据
            String queryDieSql = "\n" +
                    "SELECT\n" +
                    "   DIENAME,LOTNAME,CARRIERNAME,LASTEVENTNAME,LASTEVENTTIME,LASTEVENTTIMEKEY\n" +
                    "FROM\n" +
                    "    DIEHISTORY d\n" +
                    "WHERE\n" +
                    "        ROWID IN (\n" +
                    "        SELECT\n" +
                    "            rid\n" +
                    "        FROM\n" +
                    "            (\n" +
                    "                SELECT\n" +
                    "                    ROWID AS rid,\n" +
                    "                    ROW_NUMBER() OVER (\n" +
                    "                        PARTITION BY TIMEKEY, DIENAME\n" +
                    "                        ORDER BY LOTNAME DESC\n" +
                    "                        ) AS rn,\n" +
                    "                    COUNT(*) OVER (PARTITION BY TIMEKEY, DIENAME) AS cnt\n" +
                    "                FROM\n" +
                    "                    DIEHISTORY\n" +
                    "            )\n" +
                    "        WHERE\n" +
                    "                rn = 1 AND cnt > 1  -- 取每组中LOTNAME最大的一条，且该组有重复记录\n" +
                    "    )\n" +
                    "ORDER BY\n" +
                    "    TIMEKEY DESC";
            PreparedStatement diePs = conn.prepareStatement(queryDieSql);
            ResultSet dieRs = diePs.executeQuery();

            // 4. 收集数据并验证条数
            List<DieHistory> dieList = new ArrayList<>();
            while (dieRs.next()) {
                DieHistory die = new DieHistory();
                die.setDiename(dieRs.getString("DIENAME"));
                die.setLotname(dieRs.getString("LOTNAME"));
                die.setCarriername(dieRs.getString("CARRIERNAME"));
                die.setLasteventname(dieRs.getString("LASTEVENTNAME"));
                die.setLasteventtime(dieRs.getTimestamp("LASTEVENTTIME"));
                die.setLasteventtimekey(dieRs.getString("LASTEVENTTIMEKEY"));
                dieList.add(die);
            }

            // 验证数据条数，不符合则终止程序
            if (dieList.size() != EXPECTED_COUNT) {
                System.err.println("错误：DIEHISTORY表返回" + dieList.size() + "条数据，预期580条，程序终止！");
                System.exit(1); // 终止程序
            }

            // 5. 循环处理每条DIEHISTORY数据
            int updatedCount = 0; // 记录成功更新的条数
            for (DieHistory die : dieList) {
                // 5.1 查询LOTHISTORY表符合条件的记录（按LASTEVENTTIME降序，取第一条）
                String queryLotSql = "SELECT LASTEVENTNAME, LASTEVENTTIME, LASTEVENTTIMEKEY " +
                        "FROM LOTHISTORY " +
                        "WHERE LOTNAME = ? AND LASTEVENTNAME = 'ExchangeLot' " +
                        "ORDER BY LASTEVENTTIME DESC";
                PreparedStatement lotPs = conn.prepareStatement(queryLotSql);
                lotPs.setString(1, die.getLotname());
                ResultSet lotRs = lotPs.executeQuery();

                // 5.2 获取LOTHISTORY表的目标数据
                if (lotRs.next()) {
                    String newLastEventName = lotRs.getString("LASTEVENTNAME");
                    Timestamp newLastEventTime = lotRs.getTimestamp("LASTEVENTTIME");
                    String newLastEventTimeKey = lotRs.getString("LASTEVENTTIMEKEY");

                    // 5.3 更新DIEHISTORY表对应记录（新增严格更新条件）
                    String updateDieSql = "UPDATE DIEHISTORY " +
                            "SET LASTEVENTNAME = ?, LASTEVENTTIME = ?, LASTEVENTTIMEKEY = ? " +
                            "WHERE DIENAME = ? AND LOTNAME = ? AND CARRIERNAME = ? " +
                            "AND (LASTEVENTNAME = 'ArriveLot' OR LASTEVENTNAME = 'PostRule') " +
                            "AND LASTEVENTTIMEKEY = ?"; // 匹配原TIMEKEY
                    PreparedStatement updatePs = conn.prepareStatement(updateDieSql);
                    updatePs.setString(1, newLastEventName);
                    updatePs.setTimestamp(2, newLastEventTime);
                    updatePs.setString(3, newLastEventTimeKey);
                    updatePs.setString(4, die.getDiename());
                    updatePs.setString(5, die.getLotname());
                    updatePs.setString(6, die.getCarriername());
                    updatePs.setString(7, die.getLasteventtimekey()); // 传入原TIMEKEY值

                    // 执行更新并获取影响行数
                    int affectedRows = updatePs.executeUpdate();

                    // 仅当更新影响行数为1时，才确认更新有效
                    if (affectedRows == 1) {
                        updatedCount++;
                        System.out.println("成功更新DIENAME=" + die.getDiename() +
                                ", LOTNAME=" + die.getLotname() + "的记录");
                    } else {
                        System.out.println("跳过更新DIENAME=" + die.getDiename() +
                                ", LOTNAME=" + die.getLotname() + "的记录（影响行数：" + affectedRows + "）");
                    }

                    // 关闭当前更新语句
                    updatePs.close();
                } else {
                    System.out.println("跳过更新DIENAME=" + die.getDiename() +
                            ", LOTNAME=" + die.getLotname() + "的记录（未找到匹配的LOTHISTORY数据）");
                }

                // 关闭LOTHISTORY查询资源
                lotRs.close();
                lotPs.close();
            }

            // 6. 提交事务
            conn.commit();
            System.out.println("\n数据更新完成，共处理" + dieList.size() + "条记录，成功更新" + updatedCount + "条记录！");

            // 7. 关闭资源
            dieRs.close();
            diePs.close();

        } catch (ClassNotFoundException e) {
            System.err.println("Oracle驱动加载失败：" + e.getMessage());
            if (conn != null) {
                try {
                    conn.rollback(); // 异常时回滚事务
                } catch (SQLException ex) {
                    ex.printStackTrace();
                }
            }
            e.printStackTrace();
        } catch (SQLException e) {
            System.err.println("数据库操作异常：" + e.getMessage());
            if (conn != null) {
                try {
                    conn.rollback(); // 异常时回滚事务
                } catch (SQLException ex) {
                    ex.printStackTrace();
                }
            }
            e.printStackTrace();
        } finally {
            // 关闭数据库连接
            if (conn != null) {
                try {
                    conn.close();
                } catch (SQLException e) {
                    e.printStackTrace();
                }
            }
        }
    }

    // 定义DIEHISTORY数据实体类
    static class DieHistory {
        private String diename;
        private String lotname;
        private String carriername;
        private String lasteventname;
        private Timestamp lasteventtime;
        private String lasteventtimekey;

        // Getter和Setter方法
        public String getDiename() {
            return diename;
        }

        public void setDiename(String diename) {
            this.diename = diename;
        }

        public String getLotname() {
            return lotname;
        }

        public void setLotname(String lotname) {
            this.lotname = lotname;
        }

        public String getCarriername() {
            return carriername;
        }

        public void setCarriername(String carriername) {
            this.carriername = carriername;
        }

        public String getLasteventname() {
            return lasteventname;
        }

        public void setLasteventname(String lasteventname) {
            this.lasteventname = lasteventname;
        }

        public Timestamp getLasteventtime() {
            return lasteventtime;
        }

        public void setLasteventtime(Timestamp lasteventtime) {
            this.lasteventtime = lasteventtime;
        }

        public String getLasteventtimekey() {
            return lasteventtimekey;
        }

        public void setLasteventtimekey(String lasteventtimekey) {
            this.lasteventtimekey = lasteventtimekey;
        }
    }
}