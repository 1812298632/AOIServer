package cn.cowin.njgz_aoi.service.Impl.bscustomquery;
import java.sql.*;
import java.util.HashMap;
import java.util.Map;

public class DatabaseComparator {
    // 数据库连接信息 - 请根据实际情况修改主机、端口、服务名和密码
    private static final String DB_A_URL = "jdbc:oracle:thin:@10.168.1.212:1521:orclpdb";
    private static final String DB_A_USER = "njgz_mes";  // A数据库用户名
    private static final String DB_A_PASSWORD = "mes#1234";  // A数据库密码
    // A数据库中表所在的架构为NJGZ_MES

    //private static final String DB_B_URL = "jdbc:oracle:thin:@172.18.11.55:1521/orcl";
    //private static final String DB_B_USER = "gzmes_uat";  // B数据库用户名
    //private static final String DB_B_PASSWORD = "mes#1234";  // B数据库密码
    // B数据库中表所在的架构为GZMES_UAT


    private static final String DB_B_URL = "jdbc:oracle:thin:@172.18.11.204:1521/orclpdb";
    private static final String DB_B_USER = "mes";  // B数据库用户名
    private static final String DB_B_PASSWORD = "7sK$pR9!qL2&O";  // B数据库密码
    // C数据库中表所在的架构为GZMES_UAT

    // 查询SQL，指定架构名访问表
    private static final String QUERY_SQL_A = "SELECT QUERYID, VERSION, QUERYSTRING FROM NJGZ_MES.BSCUSTOMQUERY";
    private static final String QUERY_SQL_B = "SELECT QUERYID, VERSION, QUERYSTRING FROM MES.BSCUSTOMQUERY";

    public static void main(String[] args) {
        Connection connA = null;
        Connection connB = null;

        try {
            // 加载Oracle JDBC驱动
            Class.forName("oracle.jdbc.driver.OracleDriver");

            // 连接两个数据库
            connA = DriverManager.getConnection(DB_A_URL, DB_A_USER, DB_A_PASSWORD);
            connB = DriverManager.getConnection(DB_B_URL, DB_B_USER, DB_B_PASSWORD);
            System.out.println("成功连接到两个数据库");

            // 从两个数据库查询数据
            Map<String, String> dbAData = loadData(connA, QUERY_SQL_A, "A");
            Map<String, String> dbBData = loadData(connB, QUERY_SQL_B, "B");

            // 对比数据
            compareData(dbAData, dbBData);

        } catch (ClassNotFoundException e) {
            System.err.println("找不到Oracle JDBC驱动: " + e.getMessage());
        } catch (SQLException e) {
            System.err.println("数据库操作错误: " + e.getMessage());
        } finally {
            // 关闭连接
            try {
                if (connA != null && !connA.isClosed()) {
                    connA.close();
                }
                if (connB != null && !connB.isClosed()) {
                    connB.close();
                }
            } catch (SQLException e) {
                System.err.println("关闭连接错误: " + e.getMessage());
            }
        }
    }

    /**
     * 从数据库加载数据
     * @param connection 数据库连接
     * @param sql 查询SQL
     * @param dbName 数据库标识（A或B）
     */
    private static Map<String, String> loadData(Connection connection, String sql, String dbName) throws SQLException {
        Map<String, String> dataMap = new HashMap<>();

        try (Statement stmt = connection.createStatement();
             ResultSet rs = stmt.executeQuery(sql)) {

            int count = 0;
            while (rs.next()) {
                String queryId = rs.getString("QUERYID");
                String version = rs.getString("VERSION");
                String queryString = rs.getString("QUERYSTRING");

                // 使用QUERYID和VERSION组合作为键
                String key = queryId + "|" + version;
                dataMap.put(key, queryString);
                count++;
            }

            System.out.println("从" + dbName + "库成功加载 " + count + " 条记录");
        }

        return dataMap;
    }

    /**
     * 对比两个数据库的数据
     */
    private static void compareData(Map<String, String> dbAData, Map<String, String> dbBData) {
        System.out.println("\n开始对比数据...");
        int diffCount = 0;

        // 检查A库有而B库没有的记录
        for (String key : dbAData.keySet()) {
            if (!dbBData.containsKey(key)) {
                diffCount++;
                String[] parts = key.split("\\|");
                System.out.println(String.format(
                        "差异 %d: A库存在，B库不存在 - QUERYID: %s, VERSION: %s",
                        diffCount, parts[0], parts[1]
                ));
            }
        }

        // 检查B库有而A库没有的记录
        for (String key : dbBData.keySet()) {
            if (!dbAData.containsKey(key)) {
                diffCount++;
                String[] parts = key.split("\\|");
                System.out.println(String.format(
                        "差异 %d: B库存在，A库不存在 - QUERYID: %s, VERSION: %s",
                        diffCount, parts[0], parts[1]
                ));
            }
        }

        // 检查QUERYSTRING不一致的记录
        for (String key : dbAData.keySet()) {
            if (dbBData.containsKey(key)) {
                String aValue = dbAData.get(key);
                String bValue = dbBData.get(key);

                // 处理null值情况
                if (aValue == null && bValue == null) {
                    continue; // 都为null视为一致
                }
                if (aValue == null || bValue == null) {
                    diffCount++;
                    String[] parts = key.split("\\|");
                    System.out.println(String.format(
                            "差异 %d: QUERYSTRING不一致 - QUERYID: %s, VERSION: %s (一个为null，另一个不为null)",
                            diffCount, parts[0], parts[1]
                    ));
                    continue;
                }

                // 比较字符串内容
                if (!aValue.equals(bValue)) {
                    diffCount++;
                    String[] parts = key.split("\\|");
                    System.out.println(String.format(
                            "差异 %d: QUERYSTRING不一致 - QUERYID: %s, VERSION: %s",
                            diffCount, parts[0], parts[1]
                    ));
                    // 可选：打印具体的差异内容
                    // System.out.println("  A库: " + aValue);
                    // System.out.println("  B库: " + bValue);
                }
            }
        }

        System.out.println("\n对比完成，共发现 " + diffCount + " 处差异");
    }
}
