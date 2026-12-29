package cn.cowin.njgz_aoi.service.Impl.machine;import org.apache.poi.ss.usermodel.*;
import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;

import java.io.FileInputStream;
import java.sql.Connection;
import java.sql.PreparedStatement;

public class ExcelToDbUpdate {

    // ===================== 你只需要修改这里 =====================
    private static final String DB_URL = "jdbc:oracle:thin:@172.18.11.200:1521/orclpdb";
    private static final String DB_USER = "mes";
    private static final String DB_PASSWORD = "7sK$pR9!qL2&O";
    private static final String EXCEL_FILE_PATH = "C:\\Users\\Cowin\\Desktop\\wangzhe\\machinegroup.xlsx";
    // ============================================================

    // 更新SQL：根据 MACHINEGROUPNAME 更新 PORT、INTERBAY
    private static final String UPDATE_SQL =
            "UPDATE MACHINEGROUP " +
                    "SET PORT = ?, INTERBAY = ? " +
                    "WHERE MACHINEGROUPNAME = ?";

    public static void main(String[] args) {
        HikariDataSource dataSource = initDataSource();

        try (
                FileInputStream fis = new FileInputStream(EXCEL_FILE_PATH);
                Workbook workbook = WorkbookFactory.create(fis);
                Connection conn = dataSource.getConnection();
                PreparedStatement pstmt = conn.prepareStatement(UPDATE_SQL)
        ) {
            // 关闭自动提交，启用事务
            conn.setAutoCommit(false);

            // 取第一个sheet
            Sheet sheet = workbook.getSheetAt(0);
            int lastRowNum = sheet.getLastRowNum();

            // 从第2行开始读取（索引1）
            for (int i = 1; i <= lastRowNum; i++) {
                Row row = sheet.getRow(i);
                if (row == null) continue;

                // 读取Excel列：索引从0开始
                String machineGroupName = getCellValue(row.getCell(1)); // 第2列
                String port = getCellValue(row.getCell(2));             // 第3列
                String interBay = getCellValue(row.getCell(3));         // 第4列

                // 主键不能为空
                if (machineGroupName.trim().isEmpty()) {
                    System.out.println("第 " + (i+1) + " 行：MACHINEGROUPNAME 为空，跳过");
                    continue;
                }

                // 设置参数
                pstmt.setString(1, port);
                pstmt.setString(2, interBay);
                pstmt.setString(3, machineGroupName);

                // 执行更新
                int updateRows = pstmt.executeUpdate();
                System.out.println("第 " + (i+1) + " 行 → 更新成功行数：" + updateRows);
            }

            // 提交事务
            conn.commit();
            System.out.println("===== 所有数据更新完成 =====");

        } catch (Exception e) {
            e.printStackTrace();
            System.out.println("===== 执行失败，数据已回滚 =====");
        } finally {
            if (dataSource != null) {
                dataSource.close();
            }
        }
    }

    // 数据库连接池初始化
    private static HikariDataSource initDataSource() {
        HikariConfig config = new HikariConfig();
        config.setJdbcUrl(DB_URL);
        config.setUsername(DB_USER);
        config.setPassword(DB_PASSWORD);
        config.setDriverClassName("oracle.jdbc.OracleDriver");
        return new HikariDataSource(config);
    }

    // Java 8 通用读取单元格方法（兼容所有格式）
    private static String getCellValue(Cell cell) {
        if (cell == null) {
            return "";
        }

        // 判断单元格类型
        if (cell.getCellType() == CellType.STRING) {
            return cell.getStringCellValue().trim();
        } else if (cell.getCellType() == CellType.NUMERIC) {
            return String.valueOf((long) cell.getNumericCellValue());
        } else if (cell.getCellType() == CellType.BOOLEAN) {
            return String.valueOf(cell.getBooleanCellValue());
        } else {
            return "";
        }
    }
}