package cn.cowin.njgz_aoi.service.Impl.bscustomquery;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.IOException;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.HashMap;
import java.util.Map;

/**
 * CSV同步Oracle 纯JDK8原生IO，无第三方CSV组件
 * CSV格式：逗号分隔、英文双引号包裹内容、无表头
 * 固定列顺序：QUERYID,VERSION,DATABASETYPE,QUERYSTRING
 */
public class CsvToOracleSync {
    // ====================== 配置区 ======================
    // true真实入库 false仅预览
    private static final boolean EXECUTE_DB_FLAG = false;
    // 清除NUL、统一\r\n、去首尾空格
    private static final boolean FORMAT_QUERYSTRING = true;
    // CSV文件路径
    private static final String CSV_FILE_PATH = "E:\\mes\\bscustomqueryback\\20260713\\BSCUSTOMQUERY_TMP.csv";
    // Oracle连接
    private static final String TARGET_DB_URL = "jdbc:oracle:thin:@10.168.1.216:1521/orcl";
    private static final String TARGET_DB_USER = "njgz_mes";
    private static final String TARGET_DB_PASSWORD = "mes#1234";
    // 备份目录
    private static final String BACKUP_DIR = "E:\\mes\\bscustomqueryback\\260701test";
    private static final String TABLE_NAME = "BSCUSTOMQUERY";
    // ===================================================

    private static Connection targetConn;

    // 一条数据实体
    public static class Record {
        String queryString;
        String databaseType;
        public Record(String queryString, String databaseType) {
            this.queryString = queryString;
            this.databaseType = databaseType;
        }
        public String getQueryString() {
            return queryString;
        }
        public String getDatabaseType() {
            return databaseType;
        }
    }

    static {
        try {
            System.out.println("===== 执行模式：" + (EXECUTE_DB_FLAG ? "真实入库" : "仅预览") + " =====");
            System.out.println("===== QUERYSTRING格式化：" + (FORMAT_QUERYSTRING ? "开启" : "关闭") + " =====");
            checkBackupDirectory();
            initTargetConnection();
        } catch (Exception e) {
            e.printStackTrace();
            System.exit(1);
        }
    }

    // 创建备份目录
    private static void checkBackupDirectory() {
        File dir = new File(BACKUP_DIR);
        if (!dir.exists() && !dir.mkdirs()) {
            throw new RuntimeException("备份目录创建失败");
        }
    }

    // 初始化Oracle连接
    private static void initTargetConnection() throws SQLException, ClassNotFoundException {
        Class.forName("oracle.jdbc.OracleDriver");
        targetConn = DriverManager.getConnection(TARGET_DB_URL, TARGET_DB_USER, TARGET_DB_PASSWORD);
        targetConn.setAutoCommit(false);
        System.out.println("数据库连接成功");
    }

    /**
     * 原生方法解析CSV，处理双引号、内部逗号、内部换行
     */
    private static Map<String, Record> readCsvData() throws IOException {
        Map<String, Record> csvMap = new HashMap<>();
        File csvFile = new File(CSV_FILE_PATH);
        if (!csvFile.exists()) {
            throw new RuntimeException("文件不存在：" + CSV_FILE_PATH);
        }

        BufferedReader br = new BufferedReader(new FileReader(csvFile));
        String line;
        // 多行缓存（双引号未闭合时拼接多行）
        StringBuilder lineBuffer = new StringBuilder();
        // 引号计数：偶数=无引号/闭合，奇数=正在引号内
        int quoteCount = 0;
        int lineNum = 0;

        while ((line = br.readLine()) != null) {
            lineNum++;
            // 遍历当前行每个字符，处理引号
            for (char ch : line.toCharArray()) {
                if (ch == '"') {
                    quoteCount++;
                }
                lineBuffer.append(ch);
            }
            // 本行读完，追加换行（还原CSV内换行）
            lineBuffer.append("\n");

            // 引号偶数：本条记录完整，分割字段
            if (quoteCount % 2 == 0) {
                String fullLine = lineBuffer.toString();
                // 分割字段（逗号，忽略引号内部逗号）
                String[] fields = splitCsvLine(fullLine);
                // 重置缓存、引号计数
                lineBuffer.setLength(0);
                quoteCount = 0;

                // 至少4列才合法
                if (fields.length < 4) {
                    System.out.println("警告：第" + lineNum + "列数不足，跳过");
                    continue;
                }
                if(lineNum > 2000){
                    break;
                }
                String qid = fields[0].trim();
                String ver = fields[1].trim();
                String dbType = fields[2].trim();
                String qs = fields[3];

                // 格式化清洗SQL
                if (FORMAT_QUERYSTRING) {
                    qs = formatQueryString(qs);
                }

                // 主键为空跳过
                if (qid.isEmpty() || ver.isEmpty()) {
                    System.out.println("警告：第" + lineNum + "主键为空，跳过");
                    continue;
                }
                String key = qid + "|" + ver;
                csvMap.put(key, new Record(qs, dbType));
            }
        }
        br.close();

        // 循环结束还有未闭合引号
        if (quoteCount % 2 != 0) {
            throw new RuntimeException("CSV存在未闭合双引号，解析失败");
        }

        System.out.println("CSV读取完成，有效行数：" + csvMap.size());
        return csvMap;
    }

    /**
     * 分割CSV一行，自动忽略双引号内部的逗号
     */
    private static String[] splitCsvLine(String line) {
        Map<Integer, String> fieldMap = new HashMap<>();
        StringBuilder fieldBuf = new StringBuilder();
        int quote = 0;
        int fieldIndex = 0;

        for (char c : line.toCharArray()) {
            if (c == '"') {
                quote++;
                fieldBuf.append(c);
            } else if (c == ',' && quote % 2 == 0) {
                // 逗号且不在引号内，切分字段
                fieldMap.put(fieldIndex, fieldBuf.toString());
                fieldBuf.setLength(0);
                fieldIndex++;
            } else {
                fieldBuf.append(c);
            }
        }
        // 最后一个字段
        fieldMap.put(fieldIndex, fieldBuf.toString());

        // 去掉每个字段首尾双引号
        String[] res = new String[fieldMap.size()];
        for (int i = 0; i < res.length; i++) {
            String val = fieldMap.get(i);
            if (val.startsWith("\"") && val.endsWith("\"")) {
                val = val.substring(1, val.length() - 1);
                // 双引号转义："" → "
                val = val.replace("\"\"", "\"");
            }
            res[i] = val;
        }
        return res;
    }

    /**
     * 清洗SQL：清除\0 NUL、统一\r\n、去除首尾半/全角空格
     */
    private static String formatQueryString(String str) {
       /* if (str == null) return "";
        // 清除NUL控制字符
        str = str.replaceAll("\\x00", "");
        // 统一换行
        String tmp = str.replaceAll("\\r\\n", "\n");
        tmp = tmp.replaceAll("\\r", "\n");
        tmp = tmp.replaceAll("\\n", "\r\n");
        // 去除首尾空格
        return tmp.replaceAll("^[\\s\\u3000]+|[\\s\\u3000]+$", "").trim();*/
        return str;
    }

    // 查询数据库并备份原始数据，返回格式化后用于对比的数据
    private static Map<String, Record> backupTargetAndLoadData() throws SQLException, IOException {
        Map<String, Record> targetMap = new HashMap<>();
        String bakFile = BACKUP_DIR + File.separator + "TARGET_BACKUP_" + System.currentTimeMillis() + ".sql";
        FileWriter fw = new FileWriter(bakFile);
        Statement st = targetConn.createStatement();
        ResultSet rs = st.executeQuery("SELECT QUERYID,VERSION,QUERYSTRING,DATABASETYPE FROM " + TABLE_NAME);
        try {
            fw.write("-- 原始库备份\n");
            while (rs.next()) {
                String qid = rs.getString("QUERYID");
                String ver = rs.getString("VERSION");
                String originalQs = rs.getString("QUERYSTRING");
                String dbType = rs.getString("DATABASETYPE");

                String compareQs = originalQs;
                if (FORMAT_QUERYSTRING) {
                    compareQs = formatQueryString(compareQs);
                }
                String key = qid + "|" + ver;
                targetMap.put(key, new Record(compareQs, dbType));

                // 备份原始SQL
                String sql = String.format("INSERT INTO %s(QUERYID,VERSION,QUERYSTRING,DATABASETYPE) VALUES ('%s','%s',%s,%s);",
                        TABLE_NAME,
                        escape(qid), escape(ver),
                        originalQs == null ? "NULL" : "'" + escape(originalQs) + "'",
                        dbType == null ? "NULL" : "'" + escape(dbType) + "'");
                fw.write(sql + "\n");
            }
        } finally {
            rs.close();
            st.close();
            fw.flush();
            fw.close();
        }
        System.out.println("数据库备份完成");
        return targetMap;
    }

    // 单引号转义
    private static String escape(String s) {
        return s == null ? "" : s.replace("'", "''");
    }

    // 空值安全对比
    private static boolean equalStr(String s1, String s2) {
        if (s1 == null && s2 == null) return true;
        if (s1 == null || s2 == null) return false;
        return s1.equals(s2);
    }

    // 对比新增/更新
    private static void syncCompare(Map<String, Record> csvMap, Map<String, Record> targetMap) throws SQLException {
        int insertTotal = 0;
        int updateTotal = 0;
        int noChange = 0;

        String insertSql = "INSERT INTO " + TABLE_NAME + "(QUERYID,VERSION,QUERYSTRING,DATABASETYPE) VALUES (?,?,?,?)";
        String updateSql = "UPDATE " + TABLE_NAME + " SET QUERYSTRING=?,DATABASETYPE=? WHERE QUERYID=? AND VERSION=?";

        PreparedStatement insPs = null;
        PreparedStatement updPs = null;
        if (EXECUTE_DB_FLAG) {
            insPs = targetConn.prepareStatement(insertSql);
            updPs = targetConn.prepareStatement(updateSql);
        }

        try {
            for (Map.Entry<String, Record> entry : csvMap.entrySet()) {
                String key = entry.getKey();
                Record csvRec = entry.getValue();
                String[] kv = key.split("\\|", 2);
                String qid = kv[0];
                String ver = kv[1];
                Record dbRec = targetMap.get(key);

                if (dbRec == null) {
                    insertTotal++;
                    System.out.println("[待新增] " + qid + "|" + ver);
                    if (EXECUTE_DB_FLAG) {
                        insPs.setString(1, qid);
                        insPs.setString(2, ver);
                        insPs.setString(3, csvRec.getQueryString());
                        insPs.setString(4, csvRec.getDatabaseType());
                        insPs.executeUpdate();
                    }
                } else {
                    boolean diff = !equalStr(csvRec.getQueryString(), dbRec.getQueryString())
                            || !equalStr(csvRec.getDatabaseType(), dbRec.getDatabaseType());
                    if (diff) {
                        updateTotal++;
                        System.out.println("[待更新] " + qid + "|" + ver);
                        if (EXECUTE_DB_FLAG) {
                            updPs.setString(1, csvRec.getQueryString());
                            updPs.setString(2, csvRec.getDatabaseType());
                            updPs.setString(3, qid);
                            updPs.setString(4, ver);
                            updPs.executeUpdate();
                        }
                    } else {
                        noChange++;
                    }
                }
            }
        } finally {
            if (insPs != null) insPs.close();
            if (updPs != null) updPs.close();
        }

        System.out.println("\n====汇总====");
        System.out.println("新增：" + insertTotal + " 更新：" + updateTotal + " 无变化：" + noChange);
        if (EXECUTE_DB_FLAG) {
            targetConn.commit();
            System.out.println("已提交入库");
        } else {
            System.out.println("预览模式，无修改");
        }
    }

    // 关闭连接
    private static void closeConn() {
        try {
            if (targetConn != null && !targetConn.isClosed()) {
                targetConn.close();
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
    }

    public static void main(String[] args) {
        try {
            Map<String, Record> csvData = readCsvData();
            Map<String, Record> dbData = backupTargetAndLoadData();
            syncCompare(csvData, dbData);
        } catch (Exception e) {
            e.printStackTrace();
            if (EXECUTE_DB_FLAG && targetConn != null) {
                try {
                    targetConn.rollback();
                    System.out.println("异常回滚");
                } catch (SQLException ex) {
                    ex.printStackTrace();
                }
            }
        } finally {
            closeConn();
        }
    }
}