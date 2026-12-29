package cn.cowin.njgz_aoi.service.Impl.bscustomquery;

import org.apache.poi.hssf.usermodel.HSSFWorkbook;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;

import java.io.*;
import java.sql.*;
import java.util.HashMap;
import java.util.Map;

public class ExcelToOracleSync {
    // ====================== 全部配置写在这里，无需外部配置文件 ======================
    // 1. 执行开关：true真实入库；false仅打印差异不修改数据库
    private static final boolean EXECUTE_DB_FLAG = false;
    // 2. 核心开关：QUERYSTRING标准化处理（换行统一为数据库格式\r\n + 首尾去空格）
    private static final boolean FORMAT_QUERYSTRING = true;
    // 3. Excel文件路径（动态修改此处即可切换Excel）
    private static final String EXCEL_FILE_PATH = "E:\\mes\\bscustomqueryback\\20260713\\NJGZ_MES_BSCUSTOMQUERY.xlsx";

    // 4. 目标Oracle数据库连接信息
    private static final String TARGET_DB_URL = "jdbc:oracle:thin:@10.168.1.216:1521:orcl";
    private static final String TARGET_DB_USER = "njgz_mes";
    private static final String TARGET_DB_PASSWORD = "mes#1234";
    // 5. 备份目录
    private static final String BACKUP_DIR = "E:\\mes\\bscustomqueryback\\260701test";
    // 6. 必填字段（Excel表头顺序任意，只要包含这4个）
    private static final String[] NEED_FIELDS = {"QUERYID", "VERSION", "QUERYSTRING", "DATABASETYPE"};
    private static final String TABLE_NAME = "BSCUSTOMQUERY";
    // =============================================================================

    private static Connection targetConn;

    // 数据存储实体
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
            System.out.println("===== 执行模式：" + (EXECUTE_DB_FLAG ? "真实写入数据库" : "仅预览差异，不修改库") + " =====");
            System.out.println("===== QUERYSTRING标准化处理(换行统一为数据库格式\\r\\n + 首尾去空格)：" + (FORMAT_QUERYSTRING ? "开启" : "关闭") + " =====");
            checkBackupDirectory();
            initTargetConnection();
        } catch (Exception e) {
            System.err.println("初始化失败：" + e.getMessage());
            e.printStackTrace();
            System.exit(1);
        }
    }

    // 创建备份目录
    private static void checkBackupDirectory() {
        File dir = new File(BACKUP_DIR);
        if (!dir.exists() && !dir.mkdirs()) {
            throw new RuntimeException("备份目录创建失败：" + BACKUP_DIR);
        }
    }

    // 初始化目标库连接，关闭自动提交
    private static void initTargetConnection() throws SQLException, ClassNotFoundException {
        Class.forName("oracle.jdbc.OracleDriver");
        targetConn = DriverManager.getConnection(TARGET_DB_URL, TARGET_DB_USER, TARGET_DB_PASSWORD);
        targetConn.setAutoCommit(false);
        System.out.println("目标Oracle数据库连接成功");
    }

    /**
     * 读取Excel，自动匹配字段列，表头顺序不固定
     */
    private static Map<String, Record> readExcelData() throws IOException {
        Map<String, Record> excelMap = new HashMap<String, Record>();
        File excelFile = new File(EXCEL_FILE_PATH);
        if (!excelFile.exists()) {
            throw new FileNotFoundException("Excel文件不存在：" + EXCEL_FILE_PATH);
        }

        Workbook wb = getWorkbook(excelFile);
        try {
            Sheet sheet = wb.getSheetAt(0);
            Row headerRow = sheet.getRow(0);
            if (headerRow == null) {
                throw new RuntimeException("Excel无表头行");
            }

            // 1. 构建表头名→列索引映射（忽略大小写，适配任意表头顺序）
            Map<String, Integer> fieldColMap = new HashMap<String, Integer>();
            for (int col = 0; col < headerRow.getLastCellNum(); col++) {
                Cell cell = headerRow.getCell(col);
                String headerName = getCellVal(cell).toUpperCase();
                fieldColMap.put(headerName, col);
            }

            // 2. 校验4个必填字段是否全部存在
            for (String field : NEED_FIELDS) {
                if (!fieldColMap.containsKey(field)) {
                    throw new RuntimeException("Excel表头缺失必填字段：" + field);
                }
            }

            // 取出4个字段对应的列下标
            int colQueryId = fieldColMap.get("QUERYID");
            int colVersion = fieldColMap.get("VERSION");
            int colQueryString = fieldColMap.get("QUERYSTRING");
            int colDatabaseType = fieldColMap.get("DATABASETYPE");

            System.out.println("字段列映射：QUERYID=" + colQueryId
                    + " VERSION=" + colVersion
                    + " QUERYSTRING=" + colQueryString
                    + " DATABASETYPE=" + colDatabaseType);

            // 3. 遍历数据行读取数据
            for (int r = 1; r <= sheet.getLastRowNum(); r++) {
                Row row = sheet.getRow(r);
                if (row == null) continue;

                String qid = getCellVal(row.getCell(colQueryId));
                String ver = getCellVal(row.getCell(colVersion));
                String qs = getCellVal(row.getCell(colQueryString));
                String dbType = getCellVal(row.getCell(colDatabaseType));

                // 核心：标准化处理，和数据库格式完全对齐
                if (FORMAT_QUERYSTRING) {
                    qs = formatQueryString(qs);
                }

                // 主键为空的行直接跳过
                if (qid == null || qid.trim().length() == 0 || ver == null || ver.trim().length() == 0) {
                    System.out.println("警告：第" + (r + 1) + "行主键QUERYID/VERSION为空，跳过");
                    continue;
                }
                String key = qid + "|" + ver;
                excelMap.put(key, new Record(qs, dbType));
            }
        } finally {
            wb.close();
        }
        System.out.println("Excel读取完成，有效数据行数：" + excelMap.size());
        return excelMap;
    }

    // 兼容xls/xlsx格式
    private static Workbook getWorkbook(File file) throws IOException {
        FileInputStream fis = new FileInputStream(file);
        if (file.getName().endsWith(".xlsx")) {
            return new XSSFWorkbook(fis);
        } else {
            return new HSSFWorkbook(fis);
        }
    }

    // 所有单元格强制转为String，JDK8兼容，无数字精度丢失
    private static String getCellVal(Cell cell) {
        if (cell == null) return "";
        CellType cellType = cell.getCellType();
        // 处理公式，取计算结果类型
        if (cellType == CellType.FORMULA) {
            cellType = cell.getCachedFormulaResultType();
        }
        String result = "";
        if (cellType == CellType.NUMERIC) {
            double numVal = cell.getNumericCellValue();
            if (numVal == Math.floor(numVal)) {
                result = String.valueOf((long) numVal);
            } else {
                result = String.valueOf(numVal);
            }
        } else if (cellType == CellType.BOOLEAN) {
            result = String.valueOf(cell.getBooleanCellValue());
        } else if (cellType == CellType.STRING) {
            result = cell.getStringCellValue();
        } else if (cellType == CellType.BLANK) {
            result = "";
        } else {
            result = cell.toString();
        }
        return result;
    }

    /**
     * 【核心标准化方法】完全对齐数据库格式
     * 1. 所有换行符统一为数据库标准的Windows换行 \r\n（CRLF）
     * 2. 去除首尾的半角/全角空格，中间空格完全保留
     * 3. 避免重复替换，不会出现 \r\r\n 这类错误
     */
    private static String formatQueryString(String str) {
        if (str == null) return "";
        // 第一步：先处理已有的\r\n，避免重复替换
        String tmp = str.replaceAll("\\r\\n", "\n");
        // 第二步：处理单独的\r（旧Mac换行）
        tmp = tmp.replaceAll("\\r", "\n");
        // 第三步：把所有\n统一替换为数据库标准的\r\n
        tmp = tmp.replaceAll("\\n", "\r\n");
        // 第四步：去除首尾半角、全角空格，中间空格保留
        return tmp.replaceAll("^[\\s\\u3000]+|[\\s\\u3000]+$", "").trim();
    }

    // 查询目标库全量数据并备份原始数据，返回标准化后用于对比的数据
    private static Map<String, Record> backupTargetAndLoadData() throws SQLException, IOException {
        Map<String, Record> targetMap = new HashMap<String, Record>();
        String bakFile = BACKUP_DIR + File.separator + "TARGET_BACKUP_" + System.currentTimeMillis() + ".sql";
        FileWriter fw = new FileWriter(bakFile);
        BufferedWriter bw = new BufferedWriter(fw);
        Statement st = targetConn.createStatement();
        ResultSet rs = st.executeQuery("SELECT QUERYID,VERSION,QUERYSTRING,DATABASETYPE FROM " + TABLE_NAME);
        try {
            bw.write("-- 目标库BSCUSTOMQUERY原始数据备份 " + new java.util.Date() + "\n\n");
            while (rs.next()) {
                String qid = rs.getString("QUERYID");
                String ver = rs.getString("VERSION");
                String originalQs = rs.getString("QUERYSTRING"); // 数据库原始值，用于备份
                String dbType = rs.getString("DATABASETYPE");

                // 对比用的值，和Excel用完全相同的标准化逻辑，确保两边基准一致
                String compareQs = originalQs;
                if (FORMAT_QUERYSTRING) {
                    compareQs = formatQueryString(compareQs);
                }

                String key = qid + "|" + ver;
                targetMap.put(key, new Record(compareQs, dbType));

                // 备份文件写入原始未处理值，保证数据可回滚
                String sql = String.format("INSERT INTO %s(QUERYID,VERSION,QUERYSTRING,DATABASETYPE) VALUES ('%s','%s',%s,%s);",
                        TABLE_NAME,
                        escape(qid), escape(ver),
                        originalQs == null ? "NULL" : "'" + escape(originalQs) + "'",
                        dbType == null ? "NULL" : "'" + escape(dbType) + "'");
                bw.write(sql + "\n");
            }
        } finally {
            rs.close();
            st.close();
            bw.flush();
            bw.close();
            fw.close();
        }
        System.out.println("目标库备份完成，文件：" + bakFile + "，共" + targetMap.size() + "条");
        return targetMap;
    }

    // SQL单引号转义，避免语法错误
    private static String escape(String s) {
        return s == null ? "" : s.replace("'", "''");
    }

    // 空值安全的字符串相等判断
    private static boolean equalStr(String s1, String s2) {
        if (s1 == null && s2 == null) return true;
        if (s1 == null || s2 == null) return false;
        return s1.equals(s2);
    }

    // 核心对比逻辑：仅当标准化后的内容不一致时，才触发更新/新增
    private static void syncCompare(Map<String, Record> excelMap, Map<String, Record> targetMap) throws SQLException {
        int insertTotal = 0;
        int updateTotal = 0;
        int noChange = 0;

        String insertSql = "INSERT INTO " + TABLE_NAME + "(QUERYID,VERSION,QUERYSTRING,DATABASETYPE) VALUES (?,?,?,?)";
        String updateSql = "UPDATE " + TABLE_NAME + " SET QUERYSTRING=?,DATABASETYPE=? WHERE QUERYID=? AND VERSION=?";

        PreparedStatement insertPstmt = null;
        PreparedStatement updatePstmt = null;
        if (EXECUTE_DB_FLAG) {
            insertPstmt = targetConn.prepareStatement(insertSql);
            updatePstmt = targetConn.prepareStatement(updateSql);
        }
        try {
            for (Map.Entry<String, Record> entry : excelMap.entrySet()) {
                String key = entry.getKey();
                Record excelRec = entry.getValue();
                String[] kv = key.split("\\|", 2);
                String qid = kv[0];
                String ver = kv[1];
                Record targetRec = targetMap.get(key);

                if (targetRec == null) {
                    // 场景1：目标库无此主键，执行新增（写入的是和数据库格式完全对齐的标准化值）
                    insertTotal++;
                    System.out.println("[待新增] QUERYID=" + qid + ", VERSION=" + ver);
                    if (EXECUTE_DB_FLAG) {
                        insertPstmt.setString(1, qid);
                        insertPstmt.setString(2, ver);
                        insertPstmt.setString(3, excelRec.getQueryString());
                        insertPstmt.setString(4, excelRec.getDatabaseType());
                        insertPstmt.executeUpdate();
                    }else{
                        System.out.println(excelRec.getQueryString());
                    }
                } else {
                    // 场景2：主键存在，对比标准化后的内容，不一致才更新
                    boolean diff = !equalStr(excelRec.getQueryString(), targetRec.getQueryString())
                            || !equalStr(excelRec.getDatabaseType(), targetRec.getDatabaseType());
                    if (diff) {
                        updateTotal++;
                        System.out.println("[待更新] QUERYID=" + qid + ", VERSION=" + ver);
                        if (EXECUTE_DB_FLAG) {
                            updatePstmt.setString(1, excelRec.getQueryString());
                            updatePstmt.setString(2, excelRec.getDatabaseType());
                            updatePstmt.setString(3, qid);
                            updatePstmt.setString(4, ver);
                            updatePstmt.executeUpdate();
                        }else{
                            System.out.println(excelRec.getQueryString());
                        }
                    } else {
                        noChange++;
                    }
                }
            }
        } finally {
            if (insertPstmt != null) insertPstmt.close();
            if (updatePstmt != null) updatePstmt.close();
        }

        // 打印最终汇总
        System.out.println("\n==================== 差异汇总 ====================");
        System.out.println("待新增条数：" + insertTotal);
        System.out.println("待更新条数：" + updateTotal);
        System.out.println("无变更条数：" + noChange);
        System.out.println("==================================================");

        if (EXECUTE_DB_FLAG) {
            targetConn.commit();
            System.out.println("已提交事务，数据写入数据库完成");
        } else {
            System.out.println("当前为预览模式，未执行任何数据库修改操作");
        }
    }

    // 关闭数据库连接
    private static void closeConn() {
        try {
            if (targetConn != null && !targetConn.isClosed()) {
                targetConn.close();
                System.out.println("数据库连接已关闭");
            }
        } catch (SQLException e) {
            System.err.println("关闭连接异常：" + e.getMessage());
        }
    }

    public static void main(String[] args) {
        try {
            Map<String, Record> excelData = readExcelData();
            if (excelData.isEmpty()) {
                System.out.println("Excel无有效数据，程序结束");
                return;
            }
            Map<String, Record> targetData = backupTargetAndLoadData();
            syncCompare(excelData, targetData);
        } catch (Exception e) {
            System.err.println("同步异常：" + e.getMessage());
            e.printStackTrace();
            // 异常自动回滚事务
            if (EXECUTE_DB_FLAG && targetConn != null) {
                try {
                    targetConn.rollback();
                    System.out.println("异常触发事务回滚");
                } catch (SQLException ex) {
                    ex.printStackTrace();
                }
            }
        } finally {
            closeConn();
        }
    }
}