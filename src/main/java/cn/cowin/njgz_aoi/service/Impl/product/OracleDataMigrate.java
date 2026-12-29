package cn.cowin.njgz_aoi.service.Impl.product;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;

/**
 * Oracle跨库数据迁移（兼容JDK8、字段一致、忽略主键冲突、12万条数据、零依赖）
 */
public class OracleDataMigrate {
    // ====================== 仅需修改这部分配置 ======================
    // 源数据库（A库）连接信息
    private static final String SOURCE_URL = "jdbc:oracle:thin:@172.18.11.205:1521/orclpdb"; // 替换A库地址
    private static final String SOURCE_USER = "MDWDB"; // 替换A库用户名
    private static final String SOURCE_PWD = "mdwdb@njgz";   // 替换A库密码
    private static final String SOURCE_TABLE = "ODS_PRODUCTHISTORY";    // 替换A库表名

    // 目标数据库（B库）连接信息
    private static final String TARGET_URL = "jdbc:oracle:thin:@172.18.11.201:1521/orclpdb"; // 替换B库地址
    private static final String TARGET_USER = "mes"; // 替换B库用户名
    private static final String TARGET_PWD = "7sK$pR9!qL2&O";   // 替换B库密码
    private static final String TARGET_TABLE = "ODS_PRODUCTHISTORY";    // 替换B库表名
    private static final String TARGET_PK_INDEX = "ODS_PRODUCTHISTORY_PK"; // 目标表主键索引名（必填）

    // 批量参数（12万条建议5000/批，效率最高）
    private static final int BATCH_SIZE = 2000;
    // ==============================================================

    public static void main(String[] args) {
        Connection sourceConn = null;
        Connection targetConn = null;
        try {
            Class.forName("oracle.jdbc.OracleDriver");
            sourceConn = DriverManager.getConnection(SOURCE_URL, SOURCE_USER, SOURCE_PWD);
            targetConn = DriverManager.getConnection(TARGET_URL, TARGET_USER, TARGET_PWD);
            targetConn.setAutoCommit(false);

            // 1. 获取源表和目标表的字段（仅业务字段，排除系统列）
            String[] sourceFields = getTableColumns(sourceConn, SOURCE_TABLE);
            String[] targetFields = getTableColumns(targetConn, TARGET_TABLE);

            // 强制校验字段数量一致（避免值过多）
            if (sourceFields.length != targetFields.length) {
                throw new RuntimeException("源表字段数(" + sourceFields.length + ") ≠ 目标表字段数(" + targetFields.length + ")，请检查表结构！");
            }
            String fieldsStr = String.join(",", sourceFields);
            System.out.println("确认字段一致，字段列表：" + fieldsStr);

            // 2. 查询总条数
            int totalCount = getTotalCount(sourceConn, SOURCE_TABLE);
            int totalBatch = (totalCount + BATCH_SIZE - 1) / BATCH_SIZE;
            System.out.println("待迁移总条数：" + totalCount + "，总批数：" + totalBatch);

            // 3. 分批迁移
            for (int batchNum = 0; batchNum < totalBatch; batchNum++) {
                int startRow = batchNum * BATCH_SIZE + 1;
                int endRow = (batchNum + 1) * BATCH_SIZE;
                System.out.println("===== 处理批次 " + (batchNum + 1) + "/" + totalBatch + "（" + startRow + "-" + endRow + "）=====");

                List<Object[]> dataList = queryBatchData(sourceConn, startRow, endRow, fieldsStr);
                if (dataList.isEmpty()) {
                    System.out.println("批次" + (batchNum + 1) + "无数据，跳过");
                    continue;
                }

                batchInsert(targetConn, dataList, fieldsStr);
                targetConn.commit();
                System.out.println("批次" + (batchNum + 1) + "完成，处理条数：" + dataList.size());
            }

            System.out.println("==================== 迁移完成 ====================");

        } catch (Exception e) {
            e.printStackTrace();
            try { if (targetConn != null) targetConn.rollback(); } catch (SQLException ex) { ex.printStackTrace(); }
        } finally {
            try {
                if (targetConn != null) { targetConn.setAutoCommit(true); targetConn.close(); }
                if (sourceConn != null) sourceConn.close();
            } catch (SQLException e) { e.printStackTrace(); }
        }
    }

    /**
     * 精准获取表的业务字段（排除ROWNUM、伪列，仅用户定义字段）
     */
    private static String[] getTableColumns(Connection conn, String tableName) throws SQLException {
        String sql = "SELECT COLUMN_NAME FROM USER_TAB_COLUMNS WHERE TABLE_NAME = ? ORDER BY COLUMN_ID";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, tableName.toUpperCase());
            ResultSet rs = ps.executeQuery();
            List<String> columns = new ArrayList<>();
            while (rs.next()) {
                columns.add(rs.getString("COLUMN_NAME").toUpperCase());
            }
            return columns.toArray(new String[0]);
        }
    }

    /**
     * 查询总条数（避免COUNT(*)的性能问题）
     */
    private static int getTotalCount(Connection conn, String tableName) throws SQLException {
        String sql = "SELECT COUNT(1) FROM " + tableName.toUpperCase();
        try (PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            return rs.next() ? rs.getInt(1) : 0;
        }
    }

    /**
     * 分页查询（核心修复：仅查业务字段，排除rn列）
     */
    private static List<Object[]> queryBatchData(Connection conn, int startRow, int endRow, String fieldsStr) throws SQLException {
        // 关键：内层查询仅查业务字段，外层只取业务字段（排除rn）
        String pageSql = String.format(
                "SELECT %s FROM ( " +
                        "  SELECT t.*, ROWNUM rn FROM ( " +
                        "    SELECT %s FROM %s " +
                        "  ) t WHERE ROWNUM <= %d " +
                        ") WHERE rn >= %d",
                fieldsStr,  // 外层只取业务字段，排除rn
                fieldsStr,  // 内层仅查业务字段
                SOURCE_TABLE.toUpperCase(),
                endRow,
                startRow
        );

        List<Object[]> dataList = new ArrayList<>(BATCH_SIZE);
        try (PreparedStatement ps = conn.prepareStatement(pageSql);
             ResultSet rs = ps.executeQuery()) {
            ResultSetMetaData meta = rs.getMetaData();
            int columnCount = meta.getColumnCount();

            // 校验查询字段数和业务字段数一致
            String[] fields = fieldsStr.split(",");
            if (columnCount != fields.length) {
                throw new RuntimeException("分页查询字段数(" + columnCount + ") ≠ 业务字段数(" + fields.length + ")");
            }

            while (rs.next()) {
                Object[] row = new Object[columnCount];
                for (int i = 0; i < columnCount; i++) {
                    row[i] = rs.getObject(i + 1);
                }
                dataList.add(row);
            }
        }
        return dataList;
    }

    /**
     * 批量插入（确保占位符数量 = 字段数量）
     */
    private static void batchInsert(Connection targetConn, List<Object[]> dataList, String fieldsStr) throws SQLException {
        // 生成占位符（严格匹配字段数量）
        String[] fields = fieldsStr.split(",");
        StringBuilder placeholdersSb = new StringBuilder();
        for (int i = 0; i < fields.length; i++) {
            placeholdersSb.append("?");
            if (i < fields.length - 1) {
                placeholdersSb.append(",");
            }
        }
        String placeholders = placeholdersSb.toString();

        // 最终插入SQL（字段数 = 占位符数）
        String insertSql = String.format(
                "INSERT /*+ IGNORE_ROW_ON_DUPKEY_INDEX(%s, %s) */ INTO %s (%s) VALUES (%s)",
                TARGET_TABLE.toUpperCase(),
                TARGET_PK_INDEX.toUpperCase(),
                TARGET_TABLE.toUpperCase(),
                fieldsStr,
                placeholders
        );

        try (PreparedStatement ps = targetConn.prepareStatement(insertSql)) {
            // 校验参数数量
            if (dataList.isEmpty()) return;
            if (dataList.get(0).length != fields.length) {
                throw new RuntimeException("单条数据参数数(" + dataList.get(0).length + ") ≠ 字段数(" + fields.length + ")");
            }

            // 批量添加参数
            for (Object[] row : dataList) {
                for (int i = 0; i < row.length; i++) {
                    ps.setObject(i + 1, row[i]);
                }
                ps.addBatch();
            }

            // 执行插入
            int[] result = ps.executeBatch();
            int success = 0;
            for (int r : result) {
                if (r > 0 || r == -2) success++;
            }
            System.out.println("本批次：成功插入" + success + "条，冲突跳过" + (dataList.size() - success) + "条");
        }
    }
}