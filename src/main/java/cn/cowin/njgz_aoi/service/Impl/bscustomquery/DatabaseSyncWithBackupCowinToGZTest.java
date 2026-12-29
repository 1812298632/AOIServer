package cn.cowin.njgz_aoi.service.Impl.bscustomquery;

import java.sql.*;
import java.util.HashMap;
import java.util.Map;
import java.io.*;
import java.nio.charset.StandardCharsets;

public class DatabaseSyncWithBackupCowinToGZTest {
    // 数据库连接信息 - 请根据实际情况修改主机、端口、服务名和密码
    private static final String DB_A_URL = "jdbc:oracle:thin:@10.168.1.216:1521:orcl";
    private static final String DB_A_USER = "njgz_mes";  // A数据库用户名
    private static final String DB_A_PASSWORD = "mes#1234";  // A数据库密码
    // A数据库中表所在的架构为NJGZ_MES

    private static final String DB_B_URL = "jdbc:oracle:thin:@172.18.11.55:1521/orcl";
    private static final String DB_B_USER = "gzmes_uat";  // B数据库用户名
    private static final String DB_B_PASSWORD = "mes#1234";  // B数据库密码
    // B数据库中表所在的架构为GZMES_UAT


   //private static final String DB_B_URL = "jdbc:oracle:thin:@172.18.11.204:1521/orclpdb";
   //private static final String DB_B_USER = "mes";  // B数据库用户名
   //private static final String DB_B_PASSWORD = "7sK$pR9!qL2&O";  // B数据库密码
    // C数据库中表所在的架构为MES

    // 表和架构信息
    private static final String SCHEMA_A = "NJGZ_MES";
    private static final String SCHEMA_B = "GZMES_UAT";
    //private static final String SCHEMA_B = "MES";
    private static final String TABLE_NAME = "BSCUSTOMQUERY";

    // SQL语句 - 增加了DATABASETYPE字段
    private static final String QUERY_SQL_A = "SELECT QUERYID, VERSION, QUERYSTRING, DATABASETYPE FROM " + SCHEMA_A + "." + TABLE_NAME;
    private static final String QUERY_SQL_B = "SELECT QUERYID, VERSION, QUERYSTRING, DATABASETYPE FROM " + SCHEMA_B + "." + TABLE_NAME;
    private static final String INSERT_SQL_B = "INSERT INTO " + SCHEMA_B + "." + TABLE_NAME + " (QUERYID, VERSION, QUERYSTRING, DATABASETYPE) VALUES (?, ?, ?, ?)";
    private static final String UPDATE_SQL_B = "UPDATE " + SCHEMA_B + "." + TABLE_NAME + " SET QUERYSTRING = ?, DATABASETYPE = ? WHERE QUERYID = ? AND VERSION = ?";

    // 备份文件路径
    private static final String BACKUP_DIR = "E:\\mes\\bscustomqueryback\\261106test\\";
    private static final String BACKUP_FILE_A = BACKUP_DIR + "BSCUSTOMQUERY_BACKUP_A_" + System.currentTimeMillis() + ".sql";
    private static final String BACKUP_FILE_B = BACKUP_DIR + "BSCUSTOMQUERY_BACKUP_B_" + System.currentTimeMillis() + ".sql";

    // 内部类用于存储多条字段信息
    private static class Record {
        String queryString;
        String databaseType;

        Record(String queryString, String databaseType) {
            this.queryString = queryString;
            this.databaseType = databaseType;
        }
    }

    public static void main(String[] args) {
        Connection connA = null;
        Connection connB = null;

        try {
            // 检查备份目录是否存在
            checkBackupDirectory();

            // 加载Oracle JDBC驱动
            Class.forName("oracle.jdbc.driver.OracleDriver");

            // 连接两个数据库
            connA = DriverManager.getConnection(DB_A_URL, DB_A_USER, DB_A_PASSWORD);
            connB = DriverManager.getConnection(DB_B_URL, DB_B_USER, DB_B_PASSWORD);
            System.out.println("成功连接到两个数据库");

            // 备份数据为INSERT语句
            System.out.println("\n开始备份A数据库表数据...");
            Map<String, Record> dbAData = backupTableData(connA, QUERY_SQL_A, BACKUP_FILE_A, SCHEMA_A);

            System.out.println("\n开始备份B数据库表数据...");
            Map<String, Record> dbBData = backupTableData(connB, QUERY_SQL_B, BACKUP_FILE_B, SCHEMA_B);

            System.out.println("\n备份完成:");
            System.out.println("A库备份文件: " + BACKUP_FILE_A);
            System.out.println("B库备份文件: " + BACKUP_FILE_B);

            // 禁用自动提交，以便在出现错误时回滚
            connB.setAutoCommit(false);

            // 同步数据
            syncData(connB, dbAData, dbBData);

            // 提交事务
            connB.commit();
            System.out.println("\n所有更改已成功提交到B数据库");

        } catch (ClassNotFoundException e) {
            System.err.println("找不到Oracle JDBC驱动: " + e.getMessage());
        } catch (SQLException e) {
            System.err.println("数据库操作错误: " + e.getMessage());
            try {
                if (connB != null) {
                    connB.rollback();
                    System.out.println("事务已回滚，未对B数据库造成更改");
                }
            } catch (SQLException ex) {
                System.err.println("回滚事务错误: " + ex.getMessage());
            }
        } catch (IOException e) {
            System.err.println("文件操作错误: " + e.getMessage());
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
     * 检查备份目录是否存在，不存在则创建
     */
    private static void checkBackupDirectory() {
        File dir = new File(BACKUP_DIR);
        if (!dir.exists()) {
            if (dir.mkdirs()) {
                System.out.println("创建备份目录成功: " + BACKUP_DIR);
            } else {
                System.err.println("创建备份目录失败: " + BACKUP_DIR);
                throw new RuntimeException("无法创建备份目录，程序终止");
            }
        }
    }

    /**
     * 从数据库加载数据并备份为INSERT语句，包含DATABASETYPE字段
     */
    private static Map<String, Record> backupTableData(Connection connection, String sql, String backupFile, String schema)
            throws SQLException, IOException {
        Map<String, Record> dataMap = new HashMap<>();

        try (Statement stmt = connection.createStatement();
             ResultSet rs = stmt.executeQuery(sql);
             BufferedWriter writer = new BufferedWriter(new OutputStreamWriter(
                     new FileOutputStream(backupFile), StandardCharsets.UTF_8))) {

            // 写入文件头部注释
            writer.write("-- " + schema + "." + TABLE_NAME + " 表数据备份");
            writer.newLine();
            writer.write("-- 备份时间: " + new java.util.Date());
            writer.newLine();
            writer.newLine();

            int count = 0;
            while (rs.next()) {
                String queryId = rs.getString("QUERYID");
                String version = rs.getString("VERSION");
                String queryString = rs.getString("QUERYSTRING");
                String databaseType = rs.getString("DATABASETYPE");

                // 使用QUERYID和VERSION组合作为键
                String key = queryId + "|" + version;
                dataMap.put(key, new Record(queryString, databaseType));

                // 生成INSERT语句并写入文件
                String insertSql = generateInsertStatement(schema, queryId, version, queryString, databaseType);
                writer.write(insertSql);
                writer.newLine();

                count++;
                // 每100条记录刷新一次缓冲区
                if (count % 100 == 0) {
                    writer.flush();
                }
            }

            writer.flush();
            System.out.println("成功备份 " + count + " 条记录到文件: " + backupFile);
        }

        return dataMap;
    }

    /**
     * 生成包含DATABASETYPE字段的INSERT语句
     */
    private static String generateInsertStatement(String schema, String queryId, String version,
                                                  String queryString, String databaseType) {
        // 处理字符串中的单引号，替换为两个单引号
        String escapedQueryId = escapeSqlString(queryId);
        String escapedVersion = escapeSqlString(version);
        String escapedQueryString = escapeSqlString(queryString);
        String escapedDatabaseType = escapeSqlString(databaseType);

        return String.format(
                "INSERT INTO %s.%s (QUERYID, VERSION, QUERYSTRING, DATABASETYPE) VALUES ('%s', '%s', %s, %s);",
                schema, TABLE_NAME,
                escapedQueryId,
                escapedVersion,
                escapedQueryString != null ? "'" + escapedQueryString + "'" : "NULL",
                escapedDatabaseType != null ? "'" + escapedDatabaseType + "'" : "NULL"
        );
    }

    /**
     * 转义SQL字符串中的单引号
     */
    private static String escapeSqlString(String value) {
        if (value == null) {
            return null;
        }
        return value.replace("'", "''");
    }

    /**
     * 以A库为基准，同步数据到B库，包括DATABASETYPE字段
     */
    private static void syncData(Connection connB, Map<String, Record> dbAData, Map<String, Record> dbBData) throws SQLException {
        System.out.println("\n开始同步数据...");
        int insertCount = 0;
        int updateCount = 0;

        // 准备SQL语句
        try (PreparedStatement insertStmt = connB.prepareStatement(INSERT_SQL_B);
             PreparedStatement updateStmt = connB.prepareStatement(UPDATE_SQL_B)) {

            // 处理需要新增和更新的记录
            for (Map.Entry<String, Record> entry : dbAData.entrySet()) {
                String key = entry.getKey();
                Record aRecord = entry.getValue();
                String[] parts = key.split("\\|");
                String queryId = parts[0];
                String version = parts[1];

                if (!dbBData.containsKey(key)) {
                    // A库有，B库没有 - 执行插入
                    insertStmt.setString(1, queryId);
                    insertStmt.setString(2, version);
                    insertStmt.setString(3, aRecord.queryString);
                    insertStmt.setString(4, aRecord.databaseType);
                    insertStmt.executeUpdate();

                    insertCount++;
                    System.out.println(String.format(
                            "已插入 - QUERYID: %s, VERSION: %s",
                            queryId, version
                    ));
                } else {
                    // 两边都有，检查内容是否一致
                    Record bRecord = dbBData.get(key);

                    // 检查QUERYSTRING或DATABASETYPE是否有差异
                    boolean needUpdate = false;

                    // 检查QUERYSTRING差异
                    if ((aRecord.queryString == null && bRecord.queryString != null) ||
                            (aRecord.queryString != null && !aRecord.queryString.equals(bRecord.queryString))) {
                        needUpdate = true;
                    }

                    // 检查DATABASETYPE差异
                    if (!needUpdate && ((aRecord.databaseType == null && bRecord.databaseType != null) ||
                            (aRecord.databaseType != null && !aRecord.databaseType.equals(bRecord.databaseType)))) {
                        needUpdate = true;
                    }

                    if (needUpdate) {
                        // 内容不一致 - 执行更新
                        updateStmt.setString(1, aRecord.queryString);
                        updateStmt.setString(2, aRecord.databaseType);
                        updateStmt.setString(3, queryId);
                        updateStmt.setString(4, version);
                        updateStmt.executeUpdate();

                        updateCount++;
                        System.out.println(String.format(
                                "已更新 - QUERYID: %s, VERSION: %s (QUERYSTRING和/或DATABASETYPE有差异)",
                                queryId, version
                        ));
                    }
                }
            }
        }

        System.out.println("\n同步完成 - 新增: " + insertCount + " 条, 更新: " + updateCount + " 条");
    }
}
