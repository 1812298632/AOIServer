package cn.cowin.njgz_aoi.service.Impl.bscustomquery;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.sql.*;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;

public class DatabaseSyncCompareOnly{
    // 数据库连接信息
    private static final String DB_A_URL = "jdbc:oracle:thin:@10.168.51.151:1521:orcl";
    private static final String DB_A_USER = "mes";
    private static final String DB_A_PASSWORD = "mes#1234";

    private static final String DB_B_URL = "jdbc:oracle:thin:@10.168.1.212:1521/orclpdb";
    private static final String DB_B_USER = "demo_mes";
    private static final String DB_B_PASSWORD = "mes#1234";

    private static final String SCHEMA_A = "MES";
    private static final String SCHEMA_B = "DEMO_MES";
    private static final String TABLE_NAME = "BSCUSTOMQUERY";

    private static final String QUERY_SQL_A = "SELECT QUERYID, VERSION, QUERYSTRING, DATABASETYPE FROM " + SCHEMA_A + "." + TABLE_NAME;
    private static final String QUERY_SQL_B = "SELECT QUERYID, VERSION, QUERYSTRING, DATABASETYPE FROM " + SCHEMA_B + "." + TABLE_NAME;

    // 备份路径
    private static final String BACKUP_DIR = "E:\\mes\\bscustomqueryback\\260827\\";
    private static final String BACKUP_FILE_A = BACKUP_DIR + "BSCUSTOMQUERY_BACKUP_A_" + System.currentTimeMillis() + ".sql";
    private static final String BACKUP_FILE_B = BACKUP_DIR + "BSCUSTOMQUERY_BACKUP_B_" + System.currentTimeMillis() + ".sql";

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
            checkBackupDirectory();
            Class.forName("oracle.jdbc.driver.OracleDriver");
            connA = DriverManager.getConnection(DB_A_URL, DB_A_USER, DB_A_PASSWORD);
            connB = DriverManager.getConnection(DB_B_URL, DB_B_USER, DB_B_PASSWORD);
            System.out.println("成功连接A、B数据库，本次仅做对比，不会修改任何数据\n");

            System.out.println("读取A库数据...");
            Map<String, Record> dbAData = backupTableData(connA, QUERY_SQL_A, BACKUP_FILE_A, SCHEMA_A);
            System.out.println("读取B库数据...");
            Map<String, Record> dbBData = backupTableData(connB, QUERY_SQL_B, BACKUP_FILE_B, SCHEMA_B);

            System.out.println("A库总记录数：" + dbAData.size());
            System.out.println("B库总记录数：" + dbBData.size());

            compareOnly(dbAData, dbBData);

        } catch (ClassNotFoundException e) {
            System.err.println("找不到Oracle JDBC驱动: " + e.getMessage());
        } catch (SQLException e) {
            System.err.println("数据库操作错误: " + e.getMessage());
        } catch (IOException e) {
            System.err.println("文件操作错误: " + e.getMessage());
        } finally {
            try {
                if (connA != null && !connA.isClosed()) connA.close();
                if (connB != null && !connB.isClosed()) connB.close();
            } catch (SQLException e) {
                System.err.println("关闭连接错误: " + e.getMessage());
            }
        }
    }

    private static void checkBackupDirectory() {
        File dir = new File(BACKUP_DIR);
        if (!dir.exists()) {
            if (dir.mkdirs()) {
                System.out.println("创建备份目录成功: " + BACKUP_DIR);
            } else {
                throw new RuntimeException("无法创建备份目录");
            }
        }
    }

    private static Map<String, Record> backupTableData(Connection connection, String sql, String backupFile, String schema)
            throws SQLException, IOException {
        Map<String, Record> dataMap = new HashMap<>();
        try (Statement stmt = connection.createStatement();
             ResultSet rs = stmt.executeQuery(sql);
             BufferedWriter writer = new BufferedWriter(new OutputStreamWriter(
                     new FileOutputStream(backupFile), StandardCharsets.UTF_8))) {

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
                String key = queryId + "|" + version;
                dataMap.put(key, new Record(queryString, databaseType));

                String insertSql = generateInsertStatement(schema, queryId, version, queryString, databaseType);
                writer.write(insertSql);
                writer.newLine();
                count++;
                if (count % 100 == 0) writer.flush();
            }
            writer.flush();
            System.out.println("读取并备份 " + count + " 条记录：" + backupFile);
        }
        return dataMap;
    }

    private static String generateInsertStatement(String schema, String queryId, String version,
                                                  String queryString, String databaseType) {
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

    private static String escapeSqlString(String value) {
        if (value == null) return null;
        return value.replace("'", "''");
    }


    private static void compareOnly(Map<String, Record> dbAData, Map<String, Record> dbBData) {
        Set<String> keySetA = dbAData.keySet();
        Set<String> keySetB = dbBData.keySet();

        System.out.println("\n====================【A库有，B库没有的数据（A比B多）】====================");
        int aMoreCount = 0;
        for (String key : keySetA) {
            if (!keySetB.contains(key)) {
                String[] parts = key.split("\\|");
                String queryId = parts[0];
                String version = parts[1];
                System.out.printf("QUERYID=%-40s VERSION=%s%n", queryId, version);
                aMoreCount++;
            }
        }
        System.out.println("A库比B库一共多：" + aMoreCount + " 条\n");


        System.out.println("====================【B库有，A库没有的数据（B比A多）】====================");
        int bMoreCount = 0;
        for (String key : keySetB) {
            if (!keySetA.contains(key)) {
                String[] parts = key.split("\\|");
                String queryId = parts[0];
                String version = parts[1];
                System.out.printf("QUERYID=%-40s VERSION=%s%n", queryId, version);
                bMoreCount++;
            }
        }
        System.out.println("B库比A库一共多：" + bMoreCount + " 条\n");


        System.out.println("====================【A、B两边都存在，但是内容不一致的数据】====================");
        int diffContentCount = 0;
        for (String key : keySetA) {
            if (keySetB.contains(key)) {
                Record aRec = dbAData.get(key);
                Record bRec = dbBData.get(key);
                boolean needDiff = false;
                if ((aRec.queryString == null && bRec.queryString != null)
                        || (aRec.queryString != null && !aRec.queryString.equals(bRec.queryString))) {
                    needDiff = true;
                }
                if (!needDiff && ((aRec.databaseType == null && bRec.databaseType != null)
                        || (aRec.databaseType != null && !aRec.databaseType.equals(bRec.databaseType)))) {
                    needDiff = true;
                }
                if (needDiff) {
                    String[] parts = key.split("\\|");
                    String queryId = parts[0];
                    String version = parts[1];
                    System.out.printf("QUERYID=%-40s VERSION=%s%n", queryId, version);
                    diffContentCount++;
                }
            }
        }
        System.out.println("两边主键相同但是内容不一致一共：" + diffContentCount + " 条\n");

        System.out.println("====================对比结束，未执行任何数据库修改====================");
    }
}