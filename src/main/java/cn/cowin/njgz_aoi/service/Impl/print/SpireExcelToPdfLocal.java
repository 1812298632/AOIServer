package cn.cowin.njgz_aoi.service.Impl.print;

import com.spire.xls.Workbook; // 仅需导入 Workbook

import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;

public class SpireExcelToPdfLocal {

    public static void excelToPdf(String excelInputPath, String pdfOutputPath) throws Exception {
        InputStream excelInputStream = new FileInputStream(excelInputPath);
        OutputStream pdfOutputStream = new FileOutputStream(pdfOutputPath);

        try {
            Workbook workbook = new Workbook();
            workbook.loadFromStream(excelInputStream);
            System.out.println("Excel 加载成功！共 " + workbook.getWorksheets().getCount() + " 个工作表");

            // 直接转 PDF（无需 PdfSaveOptions，默认保留格式）
            workbook.saveToStream(pdfOutputStream, com.spire.xls.FileFormat.PDF);
            System.out.println("PDF 生成成功！保存路径：" + pdfOutputPath);

        } finally {
            excelInputStream.close();
            pdfOutputStream.close();
        }
    }

    public static void main(String[] args) {
        try {
            // 修改为你的实际路径
            String excelInputPath = "D:\\test\\25B0028P-039G3C_W_E2_V4.xlsx";
            String pdfOutputPath = "D:\\test\\039G3C_W_E2_V4.pdf";

            excelToPdf(excelInputPath, pdfOutputPath);
        } catch (Exception e) {
            System.err.println("转换失败：" + e.getMessage());
            e.printStackTrace();
        }
    }
}