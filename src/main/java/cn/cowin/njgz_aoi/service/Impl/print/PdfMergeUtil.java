package cn.cowin.njgz_aoi.service.Impl.print;

import com.itextpdf.text.Document;
import com.itextpdf.text.DocumentException;
import com.itextpdf.text.pdf.PdfCopy;
import com.itextpdf.text.pdf.PdfImportedPage;
import com.itextpdf.text.pdf.PdfReader;

import java.io.FileOutputStream;
import java.io.IOException;
import java.util.Arrays;
import java.util.List;

/**
 * PDF合并工具（每个PDF从新页面开始）
 * JDK1.8 + iText 5.5.13.3
 */
public class PdfMergeUtil {

    /**
     * 合并多个PDF，每个PDF独立从新页面开始
     * @param sourcePdfPaths 源PDF文件路径列表
     * @param targetPdfPath 合并后的目标PDF路径
     * @throws IOException IO异常
     * @throws DocumentException PDF处理异常
     */
    public static void mergePdfs(List<String> sourcePdfPaths, String targetPdfPath) throws IOException, DocumentException {
        // 1. 创建文档对象（默认A4页面，自动分页）
        Document document = new Document();
        // 2. 创建PDF复制器（用于合并PDF）
        PdfCopy pdfCopy = new PdfCopy(document, new FileOutputStream(targetPdfPath));

        try {
            // 3. 打开文档
            document.open();

            // 4. 遍历每个源PDF
            for (String pdfPath : sourcePdfPaths) {
                PdfReader pdfReader = new PdfReader(pdfPath);
                try {
                    // 获取当前PDF的总页数
                    int pageCount = pdfReader.getNumberOfPages();

                    // 遍历当前PDF的每一页
                    for (int pageNum = 1; pageNum <= pageCount; pageNum++) {
                        // 导入当前页
                        PdfImportedPage importedPage = pdfCopy.getImportedPage(pdfReader, pageNum);
                        // 将页面添加到目标文档（自动新建页面）
                        pdfCopy.addPage(importedPage);
                    }

                    // 可选：如果需要在每个PDF合并后强制新增一页空白页（即使最后一页是满页）
                    // document.newPage();

                } finally {
                    // 关闭PDF阅读器，释放资源
                    pdfReader.close();
                }
            }
        } finally {
            // 5. 关闭文档和复制器
            if (document.isOpen()) {
                document.close();
            }
            pdfCopy.close();
        }

        System.out.println("PDF合并完成！目标路径：" + targetPdfPath);
    }

    // 测试方法
    public static void main(String[] args) {
        // 源PDF路径（替换为你的实际路径）
        List<String> sourcePdfs = Arrays.asList(
                "C:\\Users\\Cowin\\Downloads\\test1.pdf",
                "C:\\Users\\Cowin\\Downloads\\test2.pdf",
                "C:\\Users\\Cowin\\Downloads\\test3.pdf"
        );
        // 目标PDF路径
        String targetPdf = "C:\\Users\\Cowin\\Downloads\\merged.pdf";

        try {
            mergePdfs(sourcePdfs, targetPdf);
        } catch (Exception e) {
            e.printStackTrace();
            System.err.println("PDF合并失败：" + e.getMessage());
        }
    }
}