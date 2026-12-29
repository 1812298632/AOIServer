package cn.cowin.njgz_aoi.service.Impl.print;

import org.apache.poi.hssf.usermodel.*;
import org.apache.poi.ss.usermodel.*;

import javax.print.PrintService;
import javax.print.PrintServiceLookup;
import java.awt.*;
import java.awt.Font;
import java.awt.print.*;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;

public class ExcelPrinterDemo {
    // 临时 Excel 文件路径（打印后可删除）
    private static final String EXCEL_PATH = "D:\\print\\25B0028P-039G3C_W_E2_V4.xlsx";

    public static void main(String[] args) throws Exception {
        // 1. 用 POI 生成测试 Excel（.xls 格式）
        //generateTestExcel();

        // 2. 读取 Excel 并执行打印
        printExcel(EXCEL_PATH);

        // 3. （可选）删除临时文件
        new File(EXCEL_PATH).deleteOnExit();
    }

    /**
     * 步骤1：用 POI 生成测试 Excel（.xls）
     */
    private static void generateTestExcel() throws IOException {
        // 创建 HSSFWorkbook（对应 .xls 格式）
        Workbook workbook = new HSSFWorkbook();
        Sheet sheet = workbook.createSheet("打印测试表");

        // 设置列宽（第0列宽度为20个字符）
        sheet.setColumnWidth(0, 20 * 256);
        sheet.setColumnWidth(1, 20 * 256);
        sheet.setColumnWidth(2, 20 * 256);

        // 创建标题行样式（加粗、居中）
        HSSFCellStyle titleStyle = (HSSFCellStyle) workbook.createCellStyle();
        HSSFFont titleFont = (HSSFFont) workbook.createFont();
        titleFont.setBold(true);
        titleFont.setFontHeightInPoints((short) 14);
        titleStyle.setFont(titleFont);
        titleStyle.setAlignment(HorizontalAlignment.CENTER);

        // 标题行（第0行）
        Row titleRow = sheet.createRow(0);
        Cell titleCell = titleRow.createCell(0);
        titleCell.setCellValue("Excel 打印测试");
        titleCell.setCellStyle(titleStyle);
        // 合并单元格（0行0列 到 0行2列）
        sheet.addMergedRegion(new org.apache.poi.ss.util.CellRangeAddress(0, 0, 0, 2));

        // 数据行（第1-3行）
        String[][] data = {
                {"姓名", "年龄", "职业"},
                {"张三", "25", "工程师"},
                {"李四", "30", "产品经理"}
        };
        for (int i = 0; i < data.length; i++) {
            Row row = sheet.createRow(i + 1); // 从第1行开始（跳过标题行）
            for (int j = 0; j < data[i].length; j++) {
                Cell cell = row.createCell(j);
                cell.setCellValue(data[i][j]);
                // 数据行样式（居中）
                HSSFCellStyle dataStyle = (HSSFCellStyle) workbook.createCellStyle();
                dataStyle.setAlignment(HorizontalAlignment.CENTER);
                cell.setCellStyle(dataStyle);
            }
        }

        // 写入文件
        try (FileOutputStream outputStream = new FileOutputStream(EXCEL_PATH)) {
            workbook.write(outputStream);
        }
        workbook.close();
        System.out.println("Excel 生成成功：" + EXCEL_PATH);
    }

    /**
     * 步骤2：读取 Excel 并打印
     * @param excelPath Excel 文件路径（.xls 格式）
     */
    private static void printExcel(String excelPath) throws Exception {
        // 1. 读取 Excel 内容（通过 POI 读取 .xls）

        Workbook workbook = WorkbookFactory.create(new FileInputStream(excelPath));
       // Workbook workbook = new HSSFWorkbook(new java.io.FileInputStream(excelPath));
        Sheet sheet = workbook.getSheetAt(0); // 打印第一个工作表

        // 2. 创建打印任务（实现 Printable 接口，渲染 Excel 内容）
        Printable printable = (graphics, pageFormat, pageIndex) -> {
            // 只打印1页（如果 Excel 内容多，需计算分页，这里简化为单页）
            if (pageIndex > 0) {
                return Printable.NO_SUCH_PAGE;
            }

            // 转换 Graphics 为 2D 画布（方便设置字体、颜色）
            Graphics2D g2d = (Graphics2D) graphics;
            g2d.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

            // 设置打印边距（单位：点，1点=1/72英寸）
            int marginLeft = 50;
            int marginTop = 50;
            g2d.translate(pageFormat.getImageableX() + marginLeft, pageFormat.getImageableY() + marginTop);

            // 渲染 Excel 内容（遍历行和单元格）
            int rowHeight = 30; // 行高（可根据实际调整）
            int colWidth = 200; // 列宽（可根据实际调整）
            int currentY = 0;

            // 遍历所有行
            for (int rowNum = sheet.getFirstRowNum(); rowNum <= sheet.getLastRowNum(); rowNum++) {
                Row row = sheet.getRow(rowNum);
                if (row == null) continue;

                int currentX = 0;
                // 遍历当前行的所有单元格
                for (int colNum = row.getFirstCellNum(); colNum < row.getLastCellNum(); colNum++) {
                    Cell cell = row.getCell(colNum);
                    String cellValue = getCellValue(cell); // 获取单元格内容

                    // 设置字体（根据单元格样式调整，这里简化）
                    Font font = new Font("宋体", Font.PLAIN, 12);
                    if (rowNum == 0) { // 标题行加粗
                        font = new Font("宋体", Font.BOLD, 14);
                    }
                    g2d.setFont(font);

                    // 绘制单元格边框（矩形）
                    g2d.drawRect(currentX, currentY, colWidth, rowHeight);

                    // 绘制单元格内容（居中）
                    FontMetrics metrics = g2d.getFontMetrics();
                    int textX = currentX + (colWidth - metrics.stringWidth(cellValue)) / 2;
                    int textY = currentY + (rowHeight + metrics.getAscent()) / 2;
                    g2d.drawString(cellValue, textX, textY);

                    currentX += colWidth; // 移动到下一列
                }
                currentY += rowHeight; // 移动到下一行
            }

            return Printable.PAGE_EXISTS;
        };

        // 3. 获取打印机服务（默认打印机）
        PrintService defaultPrintService = PrintServiceLookup.lookupDefaultPrintService();
        if (defaultPrintService == null) {
            throw new RuntimeException("未找到默认打印机，请检查打印机驱动是否安装");
        }
        System.out.println("当前使用打印机：" + defaultPrintService.getName());

        // 4. 配置打印作业
        PrinterJob printerJob = PrinterJob.getPrinterJob();
        printerJob.setPrintService(defaultPrintService);
        printerJob.setPrintable(printable);

        // 5. 弹出打印对话框（可选，取消则不打印）
        if (printerJob.printDialog()) {
            printerJob.print(); // 提交打印任务
            System.out.println("打印任务已提交！");
        } else {
            System.out.println("打印已取消");
        }

        workbook.close();
    }

    /**
     * 辅助方法：获取 Excel 单元格的实际值（处理不同数据类型）
     */
    private static String getCellValue(Cell cell) {
        if (cell == null) return "";
        switch (cell.getCellType()) {
            case STRING:
                return cell.getStringCellValue();
            case NUMERIC:
                // 处理数字和日期类型
                if (org.apache.poi.ss.usermodel.DateUtil.isCellDateFormatted(cell)) {
                    return cell.getDateCellValue().toString();
                } else {
                    return String.valueOf((long) cell.getNumericCellValue()); // 数字转字符串（避免科学计数法）
                }
            case BOOLEAN:
                return String.valueOf(cell.getBooleanCellValue());
            case FORMULA:
                return cell.getCellFormula();
            default:
                return "";
        }
    }
}