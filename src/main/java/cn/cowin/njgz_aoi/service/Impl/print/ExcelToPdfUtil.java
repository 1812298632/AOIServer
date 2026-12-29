package cn.cowin.njgz_aoi.service.Impl.print;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import com.spire.xls.*;

import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;

public class ExcelToPdfUtil {
    private static final Logger log = LoggerFactory.getLogger(ExcelToPdfUtil.class);
    // 行高微调系数（0.95=缩小5%，可调整0.9~0.98）
    private static final double ROW_HEIGHT_SCALE = 0.95;

    public static void excelToPdf(String excelInputPath, String pdfOutputPath) throws Exception {
        try (InputStream excelInputStream = new FileInputStream(excelInputPath);
             OutputStream pdfOutputStream = new FileOutputStream(pdfOutputPath)) {

            Workbook workbook = new Workbook();
            workbook.loadFromStream(excelInputStream);

            // 遍历所有工作表
            for (int i = 0; i < workbook.getWorksheets().getCount(); i++) {
                Worksheet sheet = workbook.getWorksheets().get(i);
                adjustRowHeight(sheet); // 修正行高调整逻辑（无Row对象）
                //clearBlankArea(sheet); // 清理空白区域
            }

            workbook.saveToStream(pdfOutputStream, FileFormat.PDF);
            log.info("PDF 生成成功！保存路径：{}", pdfOutputPath);

        } catch (Exception e) {
            log.error("Excel转PDF失败", e);
            throw e;
        }
    }

    /**
     * 修正版：微调行高（兼容所有Spire.XLS版本，无Row对象依赖）
     */
    private static void adjustRowHeight(Worksheet sheet) {
        int lastRow = sheet.getLastRow(); // 有内容的最后一行（行号从1开始）
        // 遍历所有有内容的行，直接通过行号操作行高，无需Row对象
        for (int row = 1; row <= lastRow; row++) {
            // 核心修正：通过行号直接获取/设置行高，无需Row对象
            double originalHeight = sheet.getRowHeight(row); // 获取指定行的高度

            // 仅调整有效行高（排除隐藏行/高度为0的行）
            if (originalHeight > 0) {
                // 行高缩小指定比例（5%）
                sheet.setRowHeight(row, originalHeight * ROW_HEIGHT_SCALE);
            }
        }
        // 自动适配行高（确保内容不溢出）
        //sheet.getAllocatedRange().autoFitRows();
    }

    /**
     * 清理内容外的空白行/列（避免多余页数）
     */
    /*private static void clearBlankArea(Worksheet sheet) {
        int lastRow = sheet.getLastRow();
        int lastCol = sheet.getLastColumn();
        // 删除最后一行后的空白行
        if (lastRow < sheet.getRows().getCount()) {
            sheet.deleteRow(lastRow + 1, sheet.getRows().getCount() - lastRow);
        }
        // 删除最后一列后的空白列
        if (lastCol < sheet.getColumns().getCount()) {
            sheet.deleteColumn(lastCol + 1, sheet.getColumns().getCount() - lastCol);
        }
    }*/

    // 测试入口
    public static void main(String[] args) {
        try {
            excelToPdf("C:\\Users\\Cowin\\Downloads\\GZ039PBC05-01.xlsx", "C:\\Users\\Cowin\\Downloads\\GZ039PBC05-01.pdf");
        } catch (Exception e) {
            log.error("测试失败", e);
        }
    }
}