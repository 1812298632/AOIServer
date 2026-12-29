package cn.cowin.njgz_aoi.service.Impl.ddl;

import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.apache.poi.hssf.usermodel.HSSFWorkbook;

import java.io.File;
import java.io.FileInputStream;
import java.sql.*;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 表结构对比工具
 * 基准A：本地Excel（A库执行元SQL导出）
 * 目标B：直连Oracle指定Schema
 * 字段长度/精度/小数位统一String存储，纯文本对比
 */
public class TableStructCompareGenerator {

    /** 字段元数据实体：长度、精度、小数位全部String类型 */
    static class ColMeta {
        String tableName;
        String colName;
        String dataType;
        String dataLength;
        String dataPrecision;
        String dataScale;
        String nullable; // Y 可空 / N 非空

        public ColMeta(String tableName, String colName, String dataType,
                       String dataLength, String dataPrecision, String dataScale, String nullable) {
            this.tableName = tableName.toUpperCase();
            this.colName = colName.toUpperCase();
            this.dataType = dataType;
            this.dataLength = dataLength.trim();
            this.dataPrecision = dataPrecision.trim();
            this.dataScale = dataScale.trim();
            this.nullable = nullable.trim();
        }

        /** 拼接完整字段类型：VARCHAR2(100) / NUMBER(12,2) / DATE */
        public String getFullDataType() {
            StringBuilder sb = new StringBuilder(dataType);
            if ("NUMBER".equalsIgnoreCase(dataType)) {
                if (!dataPrecision.isEmpty()) {
                    sb.append("(").append(dataPrecision);
                    if (!dataScale.isEmpty()) {
                        sb.append(",").append(dataScale);
                    }
                    sb.append(")");
                }
            } else if ("VARCHAR2".equalsIgnoreCase(dataType) && !dataLength.isEmpty()) {
                sb.append("(").append(dataLength).append(")");
            }
            return sb.toString();
        }
    }

    // ====================== 配置区，自行修改 ======================
    // A库导出的Excel文件路径
    private static final String EXCEL_A_PATH = "E:\\mes\\bscustomqueryback\\20260713\\USER_TAB_COLS.xlsx";
    // B库连接信息
    private static final String B_DB_URL = "jdbc:oracle:thin:@10.168.1.216:1521:orcl";
    private static final String B_DB_USER = "njgz_mes";
    private static final String B_DB_PWD = "mes#1234";
    // B库需要同步的Schema名称
    private static final String B_SCHEMA = "NJGZ_MES";
    // ==========================================================

    public static void main(String[] args) {
        try {
            // 1. 读取Excel基准A库
            Map<String, Map<String, ColMeta>> sourceMap = readExcelSource(EXCEL_A_PATH);
            System.out.println("【A库Excel读取完成】共 " + sourceMap.size() + " 张表\n");

            // 2. 单连接读取B库指定Schema结构
            Map<String, Map<String, ColMeta>> targetMap = readTargetOracle(B_DB_URL, B_DB_USER, B_DB_PWD, B_SCHEMA);
            System.out.println("【B库读取完成】Schema=" + B_SCHEMA + "，共 " + targetMap.size() + " 张表\n");

            // 3. 对比并输出DDL
            generateSyncDDL(sourceMap, targetMap);

        } catch (Exception e) {
            System.err.println("程序执行异常：");
            e.printStackTrace();
        }
    }

    /**
     * 读取Excel基准A库
     * Excel列顺序：TABLE_NAME,COLUMN_NAME,DATA_TYPE,DATA_LENGTH,DATA_PRECISION,DATA_SCALE,NULL
     * 长度、精度、小数位全部读取为字符串，不转数字
     */
    private static Map<String, Map<String, ColMeta>> readExcelSource(String filePath) throws Exception {
        Map<String, Map<String, ColMeta>> tableData = new HashMap<>();
        File file = new File(filePath);
        if (!file.exists()) {
            throw new RuntimeException("Excel文件不存在：" + filePath);
        }
        FileInputStream fis = new FileInputStream(file);
        Workbook wb;
        if (file.getName().endsWith(".xlsx")) {
            wb = new XSSFWorkbook(fis);
        } else {
            wb = new HSSFWorkbook(fis);
        }
        Sheet sheet = wb.getSheetAt(0);
        // 跳过第0行表头
        for (int rowIdx = 1; rowIdx <= sheet.getLastRowNum(); rowIdx++) {
            Row row = sheet.getRow(rowIdx);
            if (row == null) continue;
            String table = getCellValue(row.getCell(0));
            String col = getCellValue(row.getCell(1));
            String type = getCellValue(row.getCell(2));
            // 全部直接取字符串，不再转数字
            String lenStr = getCellValue(row.getCell(3));
            String precStr = getCellValue(row.getCell(4));
            String scaleStr = getCellValue(row.getCell(5));
            String nullable = getCellValue(row.getCell(6));

            // 修复：类名 ColMeta 不是 Col
            ColMeta meta = new ColMeta(table, col, type, lenStr, precStr, scaleStr, nullable);
            tableData.computeIfAbsent(meta.tableName, k -> new HashMap<>()).put(meta.colName, meta);
        }
        wb.close();
        fis.close();
        return tableData;
    }

    /** 单元格统一转字符串，数字单元格也返回文本 */
    private static String getCellValue(Cell cell) {
        if (cell == null) return "";
        switch (cell.getCellType()) {
            case NUMERIC:
                return String.valueOf(cell.getNumericCellValue()).replaceAll("\\.0$", "");
            default:
                return cell.getStringCellValue().trim();
        }
    }

    /*
    * SELECT
   t1.TABLE_NAME,
   t1. COLUMN_NAME,
   t1. DATA_TYPE,
   t1. DATA_LENGTH,
   t1. DATA_PRECISION,
   t1. DATA_SCALE,
   t1. NULLABLE
FROM USER_TAB_COLS t1
         LEFT JOIN USER_COL_COMMENTS t2
                   ON t1.TABLE_NAME = t2.TABLE_NAME
                       AND t1.COLUMN_NAME = t2.COLUMN_NAME
ORDER BY TABLE_NAME, COLUMN_ID*/

    /**
     * 连接B库，读取指定Schema所有表结构
     * SQL：你提供的元查询，使用ALL_TAB_COLS支持跨Schema
     */
    private static Map<String, Map<String, ColMeta>> readTargetOracle(String url, String user, String pwd, String schema) throws Exception {
        Map<String, Map<String, ColMeta>> tableData = new HashMap<>();
        Class.forName("oracle.jdbc.OracleDriver");
        String sql = "SELECT\n" +
                "   t1.TABLE_NAME,\n" +
                "   t1. COLUMN_NAME,\n" +
                "   t1. DATA_TYPE,\n" +
                "   t1. DATA_LENGTH,\n" +
                "   t1. DATA_PRECISION,\n" +
                "   t1. DATA_SCALE,\n" +
                "   t1. NULLABLE\n" +
                "FROM USER_TAB_COLS t1\n" +
                "         LEFT JOIN USER_COL_COMMENTS t2\n" +
                "                   ON t1.TABLE_NAME = t2.TABLE_NAME\n" +
                "                       AND t1.COLUMN_NAME = t2.COLUMN_NAME\n" +
                "ORDER BY TABLE_NAME, COLUMN_ID";

        int i =1;
        try (Connection conn = DriverManager.getConnection(url, user, pwd);
             PreparedStatement ps = conn.prepareStatement(sql)) {
            //ps.setString(1, schema);
            try (ResultSet rs = ps.executeQuery()) {

                while (rs.next()) {
                    System.out.println(++i);
                    String table = rs.getString("TABLE_NAME");
                    String col = rs.getString("COLUMN_NAME");
                    String type = rs.getString("DATA_TYPE");
                    String lenStr = rs.getString("DATA_LENGTH") == null ? "" : rs.getString("DATA_LENGTH");
                    String precStr = rs.getString("DATA_PRECISION") == null ? "" : rs.getString("DATA_PRECISION");
                    String scaleStr = rs.getString("DATA_SCALE") == null ? "" : rs.getString("DATA_SCALE");
                    String nullable = rs.getString("NULLABLE");

                    ColMeta meta = new ColMeta(table, col, type, lenStr, precStr, scaleStr, nullable);
                    tableData.computeIfAbsent(meta.tableName, k -> new HashMap<>()).put(meta.colName, meta);
                }
            }
        }
        return tableData;
    }

    /** 对比两份结构，输出可执行DDL */
    private static void generateSyncDDL(Map<String, Map<String, ColMeta>> source, Map<String, Map<String, ColMeta>> target) {
        String schema = B_SCHEMA;
        System.out.println("==================== 1. 目标库缺失表 CREATE TABLE ====================\n");
        // 输出整张表不存在的建表语句
        for (String tableName : source.keySet()) {
            if (!target.containsKey(tableName)) {
                Map<String, ColMeta> colMap = source.get(tableName);
                List<ColMeta> cols = new ArrayList<>(colMap.values());
                StringBuilder createSql = new StringBuilder("CREATE TABLE " + schema + "." + tableName + " (\n");
                for (int i = 0; i < cols.size(); i++) {
                    ColMeta m = cols.get(i);
                    createSql.append("    ").append(m.colName).append(" ").append(m.getFullDataType());
                    if ("N".equals(m.nullable)) {
                        createSql.append(" NOT NULL");
                    }
                    if (i != cols.size() - 1) {
                        createSql.append(",");
                    }
                    createSql.append("\n");
                }
                createSql.append(");\n");
                System.out.println(createSql);
            }
        }

        System.out.println("==================== 2. 已有表：新增字段/修改字段 ====================\n");
        // 两张库都存在的表，对比字段
        for (String tableName : source.keySet()) {
            if (!target.containsKey(tableName)) continue;
            Map<String, ColMeta> srcCols = source.get(tableName);
            Map<String, ColMeta> tgtCols = target.get(tableName);
            boolean needAlter = false;
            StringBuilder alterSql = new StringBuilder("ALTER TABLE " + schema + "." + tableName + "\n");

            // 新增字段
            for (ColMeta src : srcCols.values()) {
                if (!tgtCols.containsKey(src.colName)) {
                    needAlter = true;
                    alterSql.append("    ADD ").append(src.colName).append(" ").append(src.getFullDataType());
                    if ("N".equals(src.nullable)) alterSql.append(" NOT NULL");
                    alterSql.append(",\n");
                }
            }

            // 字段类型/非空不一致 MODIFY
            for (ColMeta src : srcCols.values()) {
                if (tgtCols.containsKey(src.colName)) {
                    ColMeta tgt = tgtCols.get(src.colName);
                    boolean diff = !src.dataType.equals(tgt.dataType)
                            || !src.dataLength.equals(tgt.dataLength)
                            || !src.dataPrecision.equals(tgt.dataPrecision)
                            || !src.dataScale.equals(tgt.dataScale)
                            || !src.nullable.equals(tgt.nullable);
                    if (diff) {
                        needAlter = true;
                        alterSql.append("    MODIFY ").append(src.colName).append(" ").append(src.getFullDataType());
                        if ("N".equals(src.nullable)) alterSql.append(" NOT NULL");
                        alterSql.append(",\n");
                    }
                }
            }

            if (needAlter) {
                String sql = alterSql.toString().trim();
                if (sql.endsWith(",")) {
                    sql = sql.substring(0, sql.length() - 1);
                }
                sql += ";\n";
                System.out.println(sql);
            }
        }
    }
}