package cn.cowin.njgz_aoi.service.Impl.ontable;

import java.sql.*;
import java.sql.Date;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Oracle数据库专属-纯JDBC实现
 * 对比A/B库指定表，找出B比A缺失的数据，生成INSERT语句打印到控制台
 * 无第三方连接池依赖，原生JDBC，适配Oracle单/复合主键、特有数据类型
 */
public class OracleJdbcDataSync {

    // ===================== 配置区（必改！替换为你的实际信息）=====================
    private static class DBConfig {
        // A库（源库，基准数据）- Oracle连接信息
        public static final String A_DB_URL ="jdbc:oracle:thin:@10.168.1.216:1521:orcl"; // 格式：jdbc:oracle:thin:@IP:端口:实例名
        public static final String A_DB_USER = "njgz_mes"; // Oracle用户名
        public static final String A_DB_PWD = "mes#1234"; // Oracle密码
        // B库（目标库，需要补充数据）- Oracle连接信息
        public static final String B_DB_URL =  "jdbc:oracle:thin:@172.18.11.55:1521/orcl";
        public static final String B_DB_USER = "gzmes_uat";
        public static final String B_DB_PWD = "mes#1234";
        // 待同步表名（A/B库表结构必须完全一致！Oracle表名建议大写，如T_SEMICONDUCTOR_DIE）
        public static final String SYNC_TABLE = "SYS_PERMISSION";
        // 对比主键/唯一键（单主键：ID；复合主键：ID,DIE_CODE，逗号分隔，建议大写）
        public static final String COMPARE_KEY = "ID";
        // Oracle JDBC驱动类（固定，ojdbc8/ojdbc10通用）
        public static final String ORACLE_DRIVER = "oracle.jdbc.OracleDriver";
    }

    /**
     * 原生JDBC获取数据库连接（Oracle专属）
     */
    private static Connection getConnection(String url, String user, String pwd) throws ClassNotFoundException, SQLException {
        // 加载Oracle驱动
        Class.forName(DBConfig.ORACLE_DRIVER);
        // 原生JDBC获取连接
        return DriverManager.getConnection(url, user, pwd);
    }

    /**
     * 获取Oracle表的所有字段名（按表中实际顺序，兼容Oracle大小写，返回大写字段名）
     * 适配Oracle的DatabaseMetaData查询规则
     */
    private static List<String> getOracleTableColumns(Connection conn, String tableName) throws SQLException {
        List<String> columns = new ArrayList<>();
        DatabaseMetaData metaData = conn.getMetaData();
        // Oracle查询字段：catalog=null, schema=用户名(大写), tableName=表名(大写)
        // 获取当前连接的用户名（自动适配，无需硬编码）
        String schema = conn.getMetaData().getUserName().toUpperCase();
        // 查字段：Oracle的COLUMN_NAME会返回实际定义的大小写，统一转大写避免匹配问题
        ResultSet rs = metaData.getColumns(null, schema, tableName.toUpperCase(), null);
        while (rs.next()) {
            String colName = rs.getString("COLUMN_NAME").toUpperCase();
            columns.add(colName);
        }
        closeResultSet(rs);
        if (columns.isEmpty()) {
            System.err.println("警告：未查询到表【" + tableName + "】的字段，请检查表名/用户名权限是否正确！");
        }
        return columns;
    }

    /**
     * 获取指定库-表的「主键值集合」和「主键->全量数据映射」
     * @return Map：keySet=主键值集合，dataMap=主键->字段值数组（顺序和字段一致）
     */
    private static Map<String, Object> getKeyAndDataMap(Connection conn, String tableName, List<String> columns, String compareKey) throws SQLException {
        Map<String, Object> result = new HashMap<>(2);
        Set<String> keySet = new HashSet<>();
        Map<String, Object[]> dataMap = new HashMap<>();

        // 拆分复合主键，统一转大写
        String[] keyColumns = Arrays.stream(compareKey.split(","))
                .map(String::trim)
                .map(String::toUpperCase)
                .toArray(String[]::new);
        // 拼接查询SQL：Oracle建议字段/表名大写，避免大小写问题
        String sql = "SELECT " + String.join(",", columns) + " FROM " + tableName.toUpperCase();
        PreparedStatement pstmt = null;
        ResultSet rs = null;

        try {
            pstmt = conn.prepareStatement(sql);
            rs = pstmt.executeQuery();
            while (rs.next()) {
                // 1. 构建主键值（复合主键用逗号分隔，处理NULL值）
                StringBuilder keySb = new StringBuilder();
                for (int i = 0; i < keyColumns.length; i++) {
                    if (i > 0) keySb.append(",");
                    Object keyVal = rs.getObject(keyColumns[i]);
                    keySb.append(keyVal == null ? "" : keyVal.toString().trim());
                }
                String uniqueKey = keySb.toString();

                // 2. 构建全量字段值数组（顺序和columns严格一致）
                Object[] values = new Object[columns.size()];
                for (int i = 0; i < columns.size(); i++) {
                    values[i] = rs.getObject(columns.get(i));
                }

                // 3. 存入集合和映射
                keySet.add(uniqueKey);
                dataMap.put(uniqueKey, values);
            }
        } finally {
            // 关闭ResultSet和PreparedStatement
            closeResultSet(rs);
            closePreparedStatement(pstmt);
        }

        result.put("keySet", keySet);
        result.put("dataMap", dataMap);
        return result;
    }

    /**
     * 生成Oracle专属INSERT语句：处理NULL、字符串单引号转义、日期/数值类型
     */
    private static String generateOracleInsertSql(String tableName, List<String> columns, Object[] values) {
        // Oracle表名/字段名统一大写，避免语法错误
        String table = tableName.toUpperCase();
        String colStr = "(" + String.join(",", columns) + ")";
        StringBuilder valSb = new StringBuilder("(");

        for (int i = 0; i < values.length; i++) {
            if (i > 0) valSb.append(",");
            Object val = values[i];
            valSb.append(getOracleSqlValue(val));
        }
        valSb.append(")");

        // Oracle INSERT标准语法
        return "INSERT INTO " + table + " " + colStr + " VALUES " + valSb + ";";
    }

    /**
     * 转换为Oracle合法的SQL值：处理字符串/日期/数值/NULL，适配Oracle语法
     * 关键：字符串单引号转义（'→''）、日期直接转字符串、NULL返回NULL
     */
    private static String getOracleSqlValue(Object obj) {
        if (obj == null) {
            return "NULL";
        }
        // 字符串类型（VARCHAR2/CHAR）：转义单引号，加单引号
        if (obj instanceof String) {
            String str = obj.toString().trim().replace("'", "''");
            return "'" + str + "'";
        }
        // 日期类型（DATE/TIMESTAMP）：Oracle直接识别字符串日期，加单引号
        if (obj instanceof Date) {
            // 转换为Oracle标准日期格式：yyyy-MM-dd HH24:mi:ss
            java.text.SimpleDateFormat sdf = new java.text.SimpleDateFormat("yyyy-MM-dd HH24:mi:ss");
            return "'" + sdf.format((Date) obj) + "'";
        }
        // 数值类型（NUMBER/INT/FLOAT/DOUBLE）：直接输出，Oracle无需引号
        if (obj instanceof Number || obj instanceof Boolean) {
            return obj.toString().trim();
        }
        // 其他类型（如CLOB）：简单转字符串处理，可根据业务扩展
        return "'" + obj.toString().trim().replace("'", "''") + "'";
    }

    // ===================== 原生JDBC资源关闭工具方法（避免资源泄漏）=====================
    private static void closeResultSet(ResultSet rs) {
        if (rs != null) {
            try {
                rs.close();
            } catch (SQLException e) {
                System.err.println("关闭ResultSet失败：" + e.getMessage());
            }
        }
    }

    private static void closePreparedStatement(PreparedStatement pstmt) {
        if (pstmt != null) {
            try {
                pstmt.close();
            } catch (SQLException e) {
                System.err.println("关闭PreparedStatement失败：" + e.getMessage());
            }
        }
    }

    private static void closeConnection(Connection conn) {
        if (conn != null) {
            try {
                if (!conn.isClosed()) {
                    conn.close();
                }
            } catch (SQLException e) {
                System.err.println("关闭Connection失败：" + e.getMessage());
            }
        }
    }

    /**
     * 主逻辑：对比A/B库，生成缺失数据的INSERT语句
     */
    public static void compareAndGenerateInsert() {
        Connection aConn = null; // A库连接
        Connection bConn = null; // B库连接

        try {
            // 1. 获取A、B库原生JDBC连接
            aConn = getConnection(DBConfig.A_DB_URL, DBConfig.A_DB_USER, DBConfig.A_DB_PWD);
            bConn = getConnection(DBConfig.B_DB_URL, DBConfig.B_DB_USER, DBConfig.B_DB_PWD);
            System.out.println("===== A、B库Oracle连接成功 =====");

            // 2. 获取表字段（A/B库结构一致，仅查一次）
            List<String> columns = getOracleTableColumns(aConn, DBConfig.SYNC_TABLE);
            if (columns.isEmpty()) {
                return;
            }
            System.out.println("===== 待同步表字段（按顺序）：" + columns + " =====");

            // 3. 获取A库的主键集合和全量数据映射
            Map<String, Object> aMap = getKeyAndDataMap(aConn, DBConfig.SYNC_TABLE, columns, DBConfig.COMPARE_KEY);
            Set<String> aKeySet = (Set<String>) aMap.get("keySet");
            Map<String, Object[]> aDataMap = (Map<String, Object[]>) aMap.get("dataMap");
            System.out.println("===== A库【" + DBConfig.SYNC_TABLE + "】总数据量：" + aKeySet.size() + " =====");

            // 4. 获取B库的主键集合（仅查主键，提升性能）
            Map<String, Object> bMap = getKeyAndDataMap(bConn, DBConfig.SYNC_TABLE, columns, DBConfig.COMPARE_KEY);
            Set<String> bKeySet = (Set<String>) bMap.get("keySet");
            System.out.println("===== B库【" + DBConfig.SYNC_TABLE + "】总数据量：" + bKeySet.size() + " =====");

            // 5. 找出A有但B没有的主键（B缺失的数据）
            Set<String> missingKeys = aKeySet.stream()
                    .filter(key -> !bKeySet.contains(key))
                    .collect(Collectors.toSet());

            if (missingKeys.isEmpty()) {
                System.out.println("===== 【成功】B库无缺失数据，无需同步 =====");
                return;
            }
            System.out.println("===== B库缺失数据量：" + missingKeys.size() + "，生成Oracle INSERT语句如下 =====");
            System.out.println("--------------------------------------------------------------------------------");

            // 6. 遍历缺失主键，生成并打印INSERT语句
            for (String key : missingKeys) {
                Object[] values = aDataMap.get(key);
                String insertSql = generateOracleInsertSql(DBConfig.SYNC_TABLE, columns, values);
                System.out.println(insertSql);
            }
            System.out.println("--------------------------------------------------------------------------------");
            System.out.println("===== 语句生成完成，可直接在B库Oracle客户端执行以上语句 =====");

        } catch (ClassNotFoundException e) {
            System.err.println("错误：加载Oracle驱动失败，请检查ojdbc驱动是否引入！" + e.getMessage());
        } catch (SQLException e) {
            System.err.println("Oracle数据库操作异常：" + e.getMessage());
            e.printStackTrace();
        } finally {
            // 最终关闭所有连接，确保资源释放
            closeConnection(bConn);
            closeConnection(aConn);
            System.out.println("===== A、B库连接已全部关闭 =====");
        }
    }

    // 程序入口
    public static void main(String[] args) {
        OracleJdbcDataSync.compareAndGenerateInsert();
    }
}