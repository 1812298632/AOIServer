package cn.cowin.njgz_aoi.service.Impl.lot;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;

public class LotHistoryProcessor {
    // 数据库连接信息（需替换为实际配置）
    private static final String DB_URL = "jdbc:oracle:thin:@172.18.11.200:1521/orclpdb";
    private static final String DB_USER = "mes";
    private static final String DB_PASSWORD = "7sK$pR9!qL2&O";
    // 初始查询TRXID的SQL（需替换为实际查询SQL）
    private static final String INITIAL_QUERY_SQL  = "\n" +
            "select LOTNAME,TRXID\n" +
            "from (\n" +
            "         select LOTNAME,\n" +
            "                LASTEVENTTIME,\n" +
            "                TRXID,\n" +
            "                count(*) cc,\n" +
            "                listagg(PRODUCTQUANTITY, ',') within group ( order by PRODUCTQUANTITY )\n" +
            "         from LOTHISTORY\n" +
            "         where LASTEVENTNAME = 'TrackOut'\n" +
            "           and PRODUCTTYPE = 'Die'\n" +
            "         group by lotname, LASTEVENTTIME, TRXID) a\n" +
            "where a.cc > 1";

    // 用于暂存所有查询语句和更新语句
    private static List<String> allSelectSqls = new ArrayList<>();
    private static List<String> allUpdateSqls = new ArrayList<>();

    public static void main(String[] args) {
        Connection conn = null;
        try {
            // 1. 获取数据库连接
            conn = DriverManager.getConnection(DB_URL, DB_USER, DB_PASSWORD);
            conn.setAutoCommit(false);

            // 2. 从初始查询中获取LOTNAME和TRXID的对应列表
            List<LotTrxPair> lotTrxList = getLotTrxList(conn);
            System.out.println("共获取到 " + lotTrxList.size() + " 条LOTNAME-TRXID记录\n");

            // 3. 遍历处理所有记录，收集SQL语句
            for (LotTrxPair pair : lotTrxList) {
                collectSqls(conn, pair.lotName, pair.trxId);
            }

            // 4. 先批量打印所有查询语句
            System.out.println("===== 所有查询语句 =====");
            for (String selectSql : allSelectSqls) {
                System.out.println(selectSql + ";");
            }

            // 5. 再批量打印所有更新语句
            System.out.println("\n===== 所有更新语句 =====");
            for (String updateSql : allUpdateSqls) {
                System.out.println(updateSql + ";");
            }

        } catch (SQLException e) {
            e.printStackTrace();
        } finally {
            // 关闭连接
            if (conn != null) {
                try {
                    conn.close();
                } catch (SQLException e) {
                    e.printStackTrace();
                }
            }
        }
    }

    /**
     * 从初始查询中获取LOTNAME和TRXID的对应关系列表
     */
    private static List<LotTrxPair> getLotTrxList(Connection conn) throws SQLException {
        List<LotTrxPair> list = new ArrayList<>();
        try (PreparedStatement pstmt = conn.prepareStatement(INITIAL_QUERY_SQL);
             ResultSet rs = pstmt.executeQuery()) {

            while (rs.next()) {
                String lotName = rs.getString("LOTNAME");
                String trxId = rs.getString("TRXID");
                list.add(new LotTrxPair(lotName, trxId));
            }
        }
        return list;
    }

    /**
     * 收集符合条件的查询语句和更新语句（使用String类型接收TIMEKEY）
     */
    private static void collectSqls(Connection conn, String lotName, String trxId) throws SQLException {
        // 查询条件中使用TIMEKEY字段，按TIMEKEY降序排序（字符串类型按字典序排序）
        String querySql = "SELECT LOTNAME, TIMEKEY " +
                "FROM LOTHISTORY " +
                "WHERE LOTNAME = ? " +
                "  AND TRXID = ? " +
                "  AND PRODUCTTYPE = 'Die' " +
                "  AND LASTEVENTNAME = 'TrackOut' " +
                "ORDER BY TIMEKEY DESC"; // 字符串类型降序（字典序）

        try (PreparedStatement pstmt = conn.prepareStatement(querySql)) {
            pstmt.setString(1, lotName);
            pstmt.setString(2, trxId);
            try (ResultSet rs = pstmt.executeQuery()) {

                List<LotHistoryKey> keyList = new ArrayList<>();
                while (rs.next()) {
                    String dbLotName = rs.getString("LOTNAME");
                    // 用String类型接收TIMEKEY（核心修改点）
                    String timeKey = rs.getString("TIMEKEY");
                    keyList.add(new LotHistoryKey(dbLotName, timeKey));
                }

                if (keyList.size() == 2) {
                    LotHistoryKey targetKey = keyList.get(0); // 取排序后第一条（最大的TIMEKEY）
                    // 生成查询语句（TIMEKEY作为字符串需用单引号包裹）
                    String selectSql = String.format(
                            "select * from lothistory where trxid = '%s' and lotname = '%s' and TIMEKEY = '%s'",
                            trxId, targetKey.lotName, targetKey.timeKey
                    );
                    allSelectSqls.add(selectSql);

                    // 生成更新语句（TIMEKEY作为字符串需用单引号包裹）
                    String updateSql = String.format(
                            "update lothistory set lasteventname = 'DeassignLot' where trxid = '%s' and lotname = '%s' and TIMEKEY = '%s'",
                            trxId, targetKey.lotName, targetKey.timeKey
                    );
                    allUpdateSqls.add(updateSql);

                } else {
                    System.out.println("警告：LOTNAME=" + lotName + ", TRXID=" + trxId +
                            " 对应的TrackOut记录数为 " + keyList.size() + "（预期为2条）");
                }
            }
        }
    }

    /**
     * 封装LOTNAME和TRXID的对应关系
     */
    private static class LotTrxPair {
        String lotName;
        String trxId;

        LotTrxPair(String lotName, String trxId) {
            this.lotName = lotName;
            this.trxId = trxId;
        }
    }

    /**
     * 封装表的主键信息（LOTNAME + TIMEKEY，TIMEKEY为String类型）
     */
    private static class LotHistoryKey {
        String lotName;
        String timeKey; // 改为String类型存储TIMEKEY

        LotHistoryKey(String lotName, String timeKey) {
            this.lotName = lotName;
            this.timeKey = timeKey;
        }
    }
}
