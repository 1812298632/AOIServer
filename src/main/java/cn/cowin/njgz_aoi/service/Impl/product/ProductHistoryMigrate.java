package cn.cowin.njgz_aoi.service.Impl.product;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;

/**
 * 精准版：仅跳过冲突单条数据，批次内其他数据正常插入，不回滚整批
 * 核心：单条捕获主键冲突 + 批次部分提交 + 不影响目标表其他数据
 */
public class ProductHistoryMigrate {
    // ====================== 仅需修改这3个配置 ======================
    private static final String DB_URL = "jdbc:oracle:thin:@172.18.11.201:1521/orclpdb"; // 你的Oracle地址
    private static final String DB_USER = "mes"; // 你的数据库用户名
    private static final String DB_PWD = "7sK$pR9!qL2&O";   // 你的数据库密码
    // ==================================================================

    // 固定配置
    private static final String SOURCE_TABLE = "ODS_PRODUCTHISTORY";
    private static final String TARGET_TABLE = "PRODUCTHISTORY";
    private static final int BATCH_SIZE = 50; // 小批次，便于单条处理
    // 复合主键字段
    private static final String PK_COL1 = "TIMEKEY";
    private static final String PK_COL2 = "PRODUCTNAME";

    // 🔥 以ODS_PRODUCTHISTORY为基准的字段列表 🔥
    private static final String[] SOURCE_COLUMNS = new String[]{
            "TIMEKEY",
            "PRODUCTNAME",
            "PRODUCTIONTYPE",
            "PRODUCTSPECNAME",
            "LOTNAME",
            "CARRIERNAME",
            "POSITION",
            "PRODUCTGRADE",
            "FACTORYNAME",
            "DESTINATIONFACTORYNAME",
            "AREANAME",
            "SERIALNO",
            "PRODUCTSTATE",
            "PRODUCTPROCESSSTATE",
            "PRODUCTHOLDSTATE",
            "LASTEVENTNAME",
            "LASTEVENTTIMEKEY",
            "LASTEVENTTIME",
            "LASTEVENTUSER",
            "CREATETIME",
            "CREATEUSER",
            "INPRODUCTIONTIME",
            "INPRODUCTIONUSER",
            "LASTPROCESSINGTIME",
            "LASTPROCESSINGUSER",
            "LASTIDLETIME",
            "LASTIDLEUSER",
            "REASONCODETYPE",
            "REASONCODE",
            "MAINFLOWNAME",
            "STEPNAME",
            "SEQNBR",
            "RETURNSEQNBR",
            "MACHINENAME",
            "MACHINERECIPENAME",
            "REWORKSTATE",
            "REWORKCOUNT",
            "INITIALCREATETYPE",
            "INITIALCREATELOTNAME",
            "PREVIOUSRECIPENAME",
            "NPWUSEDCOUNT",
            "MASKNAME",
            "PRODUCTREWORKCOUNT",
            "PRODUCTNOTE",
            "INITIALCREATEPRODUCTNAME",
            "DEPARTMENTCODE",
            "OQALOTRESULT",
            "FROMCOMPANY",
            "VERSION",
            "SCRAPAPPLY",
            "T7CODE",
            "CLEANSTATE",
            "EAPT7CODE",
            "RECYCLECOUNT",
            "DOWNGRADECOUNT",
            "WAFERUSEDCOUNT",
            "CHUCKNAME",
            "TRACKMACHINENAME",
            "STEPPERMACHINENAME",
            "CHAMBERNAME",
            "LASTPOSITION",
            "MACHINEDUMMYTHK",
            "DUMMYGROUPTHK",
            "RETURNFLOWNAME",
            "RETURNFLOWVERSION",
            "ORIGINALDUMMYGROUPTHK",
            "BOATPOSITION",
            "EAPVERFICATIONTIME",
            "EAPVERFICATIONSTEP",
            "LASTEAPT7CODE",
            "LASTEAPVERFICATIONTIME",
            "LASTEAPVERFICATIONSTEP",
            "RECIPENAME",
            "STEPPERRECIPENAME",
            "LAYOUTRECIPENAME",
            "RETURNSTEPNAME",
            "MAINFLOWVERSION",
            "BOATZONEID",
            "PRODUCTSPECVERSION",
            "STEPVERSION",
            "SUBFLOWNAME",
            "SUBFLOWVERSION",
            "STAGEREWORKCOUNT",
            "INLINERUNSTATE",
            "LASTEVENTCOMMENT",
            "TRXID",
            "COUPONID",
            "RECLAIMCOUNT",
            "RECLAIMCOUNTLIMIT",
            "EAPPOSITION",
            "SUBSTRATETYPE",
            "PROCESSJOB",
            "EAPCARRIERNAME",
            "MANUALRECLAIMCONFIG",
            "FRAMEID"
    };

    public static void main(String[] args) {
        Connection conn = null;
        try {
            // 1. 加载驱动+建立连接（关闭自动提交，手动控制）
            Class.forName("oracle.jdbc.OracleDriver");
            conn = DriverManager.getConnection(DB_URL, DB_USER, DB_PWD);
            conn.setAutoCommit(false);
            System.out.println("✅ 数据库连接成功，自动提交已关闭");

            // 2. 基础配置校验
            String sourceColumnsStr = String.join(",", SOURCE_COLUMNS);
            int columnCount = SOURCE_COLUMNS.length;
            System.out.println("✅ 源表列数：" + columnCount + "，复合主键：" + PK_COL1 + "+" + PK_COL2);
            if (!checkPkInColumns()) {
                throw new RuntimeException("复合主键字段不在源表列列表中！");
            }

            // 3. 查询源表总条数
            int totalCount = getSourceTotalCount(conn);
            int totalBatch = (totalCount + BATCH_SIZE - 1) / BATCH_SIZE;
            System.out.println("✅ 源表总条数：" + totalCount + "，总批数：" + totalBatch);

            // 4. 分批迁移（核心：单条跳过冲突，批次正常提交）
            int totalInserted = 0;   // 成功插入总数
            int totalConflict = 0;   // 主键冲突总数
            int totalSkipped = 0;    // 参数异常跳过总数

            for (int batchNum = 0; batchNum < totalBatch; batchNum++) {
                int start = batchNum * BATCH_SIZE + 1;
                int end = (batchNum + 1) * BATCH_SIZE;
                System.out.println("\n===== 处理批次 " + (batchNum + 1) + "/" + totalBatch + "（" + start + "-" + end + "）=====");

                // 4.1 分页读取源表数据
                List<Object[]> dataList = querySourceData(conn, start, end, sourceColumnsStr);
                if (dataList.isEmpty()) {
                    System.out.println("⚠️ 本批次无数据，跳过");
                    continue;
                }

                // 4.2 逐行插入（捕获单条冲突，跳过冲突单条）
                BatchResult result = insertRowByRow(conn, dataList, sourceColumnsStr, columnCount);
                conn.commit(); // 提交当前批次所有成功插入的单条数据

                // 统计
                totalInserted += result.inserted;
                totalConflict += result.conflict;
                totalSkipped += result.skipped;

                System.out.println("✅ 本批次统计：成功插入 " + result.inserted + " 条 | 主键冲突跳过 " + result.conflict + " 条 | 参数异常跳过 " + result.skipped + " 条");
            }

            // 5. 最终统计
            System.out.println("\n==================== 迁移完成！ ====================");
            System.out.println("📊 总计：成功插入 " + totalInserted + " 条");
            System.out.println("📊 总计：主键冲突跳过 " + totalConflict + " 条");
            System.out.println("📊 总计：参数异常跳过 " + totalSkipped + " 条");
            System.out.println("✅ 目标表原有数据未受任何影响");

        } catch (Exception e) {
            e.printStackTrace();
            try { if (conn != null) conn.rollback(); } // 仅回滚未提交的批次
            catch (SQLException ex) { ex.printStackTrace(); }
        } finally {
            try {
                if (conn != null) {
                    conn.setAutoCommit(true);
                    conn.close();
                }
            } catch (SQLException e) {
                e.printStackTrace();
            }
        }
    }

    /**
     * 校验主键字段是否在源表列中
     */
    private static boolean checkPkInColumns() {
        List<String> colList = new ArrayList<>();
        for (String col : SOURCE_COLUMNS) colList.add(col.toUpperCase());
        return colList.contains(PK_COL1.toUpperCase()) && colList.contains(PK_COL2.toUpperCase());
    }

    /**
     * 查询源表总条数
     */
    private static int getSourceTotalCount(Connection conn) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement("SELECT COUNT(1) FROM " + SOURCE_TABLE);
             ResultSet rs = ps.executeQuery()) {
            return rs.next() ? rs.getInt(1) : 0;
        }
    }

    /**
     * 分页读取源表数据（仅读取，不过滤冲突）
     */
    private static List<Object[]> querySourceData(Connection conn, int start, int end, String sourceColumnsStr) throws SQLException {
        String sql = String.format(
                "SELECT %s FROM (SELECT t.*, ROWNUM rn FROM (SELECT %s FROM %s) t) WHERE rn BETWEEN %d AND %d",
                sourceColumnsStr, sourceColumnsStr, SOURCE_TABLE, start, end
        );

        List<Object[]> dataList = new ArrayList<>(BATCH_SIZE);
        try (PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            int colCount = rs.getMetaData().getColumnCount();
            if (colCount != SOURCE_COLUMNS.length) {
                throw new RuntimeException("查询列数(" + colCount + ")≠源表列数(" + SOURCE_COLUMNS.length + ")");
            }
            while (rs.next()) {
                Object[] row = new Object[colCount];
                for (int i = 0; i < colCount; i++) row[i] = rs.getObject(i + 1);
                dataList.add(row);
            }
        }
        return dataList;
    }

    /**
     * 核心：逐行插入，捕获单条主键冲突，仅跳过冲突单条
     */
    private static BatchResult insertRowByRow(Connection conn, List<Object[]> dataList, String sourceColumnsStr, int columnCount) throws SQLException {
        BatchResult result = new BatchResult();
        String insertSql = buildInsertSql(sourceColumnsStr, columnCount);

        try (PreparedStatement ps = conn.prepareStatement(insertSql)) {
            for (Object[] row : dataList) {
                try {
                    // 1. 列数校验，不匹配则跳过
                    if (row.length != columnCount) {
                        result.skipped++;
                        System.out.println("⚠️ 跳过列数不匹配行：当前" + row.length + "列，需要" + columnCount + "列");
                        continue;
                    }

                    // 2. 设置参数（字段类型一致，直接setObject）
                    for (int i = 0; i < columnCount; i++) {
                        ps.setObject(i + 1, row[i]);
                    }

                    // 3. 执行单条插入，捕获主键冲突
                    int res = ps.executeUpdate();
                    if (res == 1) {
                        result.inserted++; // 插入成功
                    }
                } catch (SQLException se) {
                    // 仅捕获主键冲突异常（ORA-00001），其他异常打印日志但不中断
                    if (se.getErrorCode() == 1) {
                        result.conflict++;
                        // 打印冲突主键，便于核对
                        String pk1 = getPkValue(row, PK_COL1);
                        String pk2 = getPkValue(row, PK_COL2);
                        System.out.println("⚠️ 跳过主键冲突行：" + PK_COL1 + "=" + pk1 + ", " + PK_COL2 + "=" + pk2);
                    } else {
                        result.skipped++;
                        System.out.println("❌ 单条插入异常，跳过：" + se.getMessage());
                    }
                }
            }
        }
        return result;
    }

    /**
     * 获取行数据中的主键值（用于日志）
     */
    private static String getPkValue(Object[] row, String pkCol) {
        for (int i = 0; i < SOURCE_COLUMNS.length; i++) {
            if (SOURCE_COLUMNS[i].equalsIgnoreCase(pkCol)) {
                return row[i] == null ? "NULL" : row[i].toString();
            }
        }
        return "未知";
    }

    /**
     * 构建插入SQL（普通INSERT，无Hint）
     */
    private static String buildInsertSql(String sourceColumnsStr, int columnCount) {
        StringBuilder placeholders = new StringBuilder();
        for (int i = 0; i < columnCount; i++) {
            placeholders.append("?");
            if (i < columnCount - 1) placeholders.append(",");
        }
        return String.format(
                "INSERT INTO %s (%s) VALUES (%s)",
                TARGET_TABLE, sourceColumnsStr, placeholders.toString()
        );
    }

    /**
     * 批次结果封装（单条级统计）
     */
    static class BatchResult {
        int inserted = 0;  // 成功插入数
        int conflict = 0;  // 主键冲突数
        int skipped = 0;   // 参数异常跳过数
    }
}