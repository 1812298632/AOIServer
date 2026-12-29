package cn.cowin.njgz_aoi.service.Impl.materialSpec;
import org.apache.poi.ss.usermodel.*;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.sql.*;
import java.time.LocalDateTime;

/**
 * Java8 单文件，Oracle版本，所有配置写在代码顶部常量，main直接运行
 * Excel导入MATERIALSPEC_TMP，MATERIALID存在则跳过
 */
public class MaterialImportMain {

    // ====================== 在这里修改所有配置(Oracle) ======================
    private static final String DB_DRIVER = "oracle.jdbc.OracleDriver";
    // 示例 jdbc:oracle:thin:@127.0.0.1:1521:ORCL
    private static final String DB_URL = "jdbc:oracle:thin:@10.168.1.216:1521:orcl";
    private static final String DB_USER = "njgz_mes";
    private static final String DB_PASSWORD = "mes#1234";

    private static final String EXCEL_FILE_PATH = "E:\\mes\\国兆\\文档\\PLM\\PLM物料11.2提交mes.xlsx";

    private static final String FIX_FACTORYNAME = "GZNJFD01";
    private static final String FIX_CREATEUSER = "admin";
    // =================================================================

    public static void main(String[] args) {
        Connection conn = null;
        PreparedStatement existPs = null;
        PreparedStatement insertPs = null;
        Workbook workbook = null;

        try {
            File excelFile = new File(EXCEL_FILE_PATH);
            if (!excelFile.exists()) {
                System.err.println("Excel文件不存在：" + EXCEL_FILE_PATH);
                return;
            }

            Class.forName(DB_DRIVER);
            conn = DriverManager.getConnection(DB_URL, DB_USER, DB_PASSWORD);
            conn.setAutoCommit(false);

            String existSql = "SELECT COUNT(1) FROM MATERIALSPEC_TMP WHERE MATERIALID = ? ";
            existPs = conn.prepareStatement(existSql);

            String insertSql = "INSERT INTO MATERIALSPEC_TMP " +
                    "(MATERIALID, MATERIALDESC, MATERIALCODE, UNIT, FACTORYNAME, CREATEUSER, CREATETIME, TYPE, ATTRIBUTE) " +
                    "VALUES (?,?,?,?,?,?,?,?,?)";
            insertPs = conn.prepareStatement(insertSql);

            try (FileInputStream fis = new FileInputStream(excelFile)) {
                workbook = WorkbookFactory.create(fis);
            }
            Sheet sheet = workbook.getSheetAt(0);

            int skipCount = 0;
            int insertCount = 0;

            // i=1 跳过表头第0行
            for (int i = 1; i <= sheet.getLastRowNum(); i++) {
                Row row = sheet.getRow(i);
                if (row == null) {
                    continue;
                }
                //列索引：0物料编码，1物料名称，3物料规格，4单位，5属性，6存货类别
                String materialId = getCellStr(row.getCell(0));
                String materialDesc = getCellStr(row.getCell(1));
                String materialCode = getCellStr(row.getCell(2));
                String unit = getCellStr(row.getCell(3));
                String attribute = getCellStr(row.getCell(5));
                String type = getCellStr(row.getCell(6));

                if (materialId == null || materialId.trim().isEmpty()) {
                    continue;
                }

                existPs.setString(1, materialId.trim());
                ResultSet rs = existPs.executeQuery();
                int cnt = 0;
                if (rs.next()) {
                    cnt = rs.getInt(1);
                }
                rs.close();

                if (cnt > 0) {
                    skipCount++;
                    continue;
                }

                insertPs.setString(1, materialId.trim());
                insertPs.setString(2, materialDesc);
                insertPs.setString(3, materialCode);
                insertPs.setString(4, unit);
                insertPs.setString(5, FIX_FACTORYNAME);
                insertPs.setString(6, FIX_CREATEUSER);
                insertPs.setTimestamp(7, Timestamp.valueOf(LocalDateTime.now()));
                insertPs.setString(8, type);
                insertPs.setString(9, attribute);
                insertPs.addBatch();
                insertCount++;
            }

            if (insertCount > 0) {
                insertPs.executeBatch();
                conn.commit();
            }

            System.out.println("========导入完成========");
            System.out.println("已存在跳过行数：" + skipCount);
            System.out.println("新增插入行数：" + insertCount);

        } catch (Exception e) {
            e.printStackTrace();
            try {
                if (conn != null) {
                    conn.rollback();
                }
            } catch (SQLException ex) {
                ex.printStackTrace();
            }
        } finally {
            try {
                if (workbook != null) {
                    try {
                        workbook.close();
                    } catch (IOException e) {
                        e.printStackTrace();
                    }
                }
                if (existPs != null) existPs.close();
                if (insertPs != null) insertPs.close();
                if (conn != null) conn.close();
            } catch (SQLException e) {
                e.printStackTrace();
            }
        }
    }

    /**
     * 获取单元格字符串值，空白转为null
     */
    private static String getCellStr(Cell cell) {
        if (cell == null) {
            return null;
        }
        cell.setCellType(CellType.STRING);
        String val = cell.getStringCellValue();
        if (val != null) {
            val = val.trim();
            if (val.length() == 0) {
                return null;
            }
        }
        return val;
    }
}