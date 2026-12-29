package cn.cowin.njgz_aoi.service.Impl.print;
import org.apache.pdfbox.multipdf.PDFMergerUtility;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.common.PDRectangle;

import java.io.File;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/**
 * PDF合并工具（JDK1.8兼容）
 * 核心：每个PDF合并时自动补充空白页至整页，下一个PDF从新的一页开始
 */
public class PdfMergeWithPageControl {

    /**
     * 处理单个PDF：确保以整页结束（补充空白页）
     * @param pdfFile 待处理的PDF文件
     * @return 处理后的临时PDF文件路径
     * @throws IOException 异常
     */
    private static String processPdfToFullPage(File pdfFile) throws IOException {
        // 兼容PDFBox所有版本的load方法（直接传File对象）
        PDDocument pdfDoc = null;
      /*  try {
            // 优先尝试普通加载，失败则尝试无密码加载（兼容加密PDF）
            pdfDoc = PDDocument.load(pdfFile);
        } catch (Exception e) {
            // 若PDF有密码，需传入密码：PDDocument.load(pdfFile, "密码");
            System.err.println("PDF加载警告：" + e.getMessage() + "，尝试无密码加载");
            pdfDoc = PDDocument.load(pdfFile);
        }*/

        int actualPages = pdfDoc.getNumberOfPages();
        // 核心逻辑：无论当前是几页，都确保下一个PDF从新页开始（此处默认补充1页空白，若需精准判断“半页”可扩展）
        // 注：若要精准判断“半页”，需解析最后一页内容高度，此处简化为“每个PDF后补1页空白”，确保新页开始
        PDRectangle pageSize = pdfDoc.getPage(0).getMediaBox();
        PDPage blankPage = new PDPage(pageSize);
        pdfDoc.addPage(blankPage); // 补充1页空白，确保下一个PDF从新页开始

        // 生成临时文件（避免覆盖原文件）
        String tempFileName = "temp_" + System.currentTimeMillis() + "_" + pdfFile.getName();
        File tempFile = new File(tempFileName);
        pdfDoc.save(tempFile);
        pdfDoc.close();

        return tempFile.getAbsolutePath();
    }

    /**
     * 合并多个PDF，每个PDF都从新页开始
     * @param inputPdfPaths 待合并的PDF路径列表（JDK1.8兼容）
     * @param outputPdfPath 合并后的输出路径
     * @throws IOException 异常
     */
    public static void mergePdfWithNewPageStart(List<String> inputPdfPaths, String outputPdfPath) throws IOException {
        // 参数校验
        if (inputPdfPaths == null || inputPdfPaths.isEmpty()) {
            throw new IllegalArgumentException("待合并的PDF列表不能为空");
        }

        // 步骤1：处理所有PDF，补充空白页至整页
        List<String> processedPdfPaths = new ArrayList<>();
        List<File> tempFiles = new ArrayList<>(); // 保存临时文件，后续删除
        for (String pdfPath : inputPdfPaths) {
            File pdfFile = new File(pdfPath);
            if (!pdfFile.exists() || !pdfFile.isFile()) {
                throw new FileNotFoundException("PDF文件不存在：" + pdfPath);
            }
            String tempPath = processPdfToFullPage(pdfFile);
            processedPdfPaths.add(tempPath);
            tempFiles.add(new File(tempPath));
        }

        // 步骤2：合并所有处理后的PDF
        PDFMergerUtility merger = new PDFMergerUtility();
        merger.setDestinationFileName(outputPdfPath);
        for (String processedPath : processedPdfPaths) {
            merger.addSource(new File(processedPath));
        }
        merger.mergeDocuments(null); // 合并（无加密）

        // 步骤3：删除临时文件
        for (File tempFile : tempFiles) {
            if (tempFile.exists()) {
                boolean deleted = tempFile.delete();
                if (!deleted) {
                    System.err.println("临时文件删除失败：" + tempFile.getAbsolutePath());
                }
            }
        }

        System.out.println("PDF合并完成！输出路径：" + outputPdfPath);
    }

    // 测试示例（JDK1.8兼容）
    public static void main(String[] args) {
        try {
            // 步骤1：JDK1.8兼容的List初始化（替换List.of()）
            List<String> inputPdfPaths = new ArrayList<>();
            inputPdfPaths.add("D:\\pdf1.pdf"); // 1.5页的PDF
            inputPdfPaths.add("D:\\pdf2.pdf"); // 从新页（第3页）开始
            inputPdfPaths.add("D:\\pdf3.pdf"); // 从pdf2的下一页开始

            // 步骤2：合并后的输出路径
            String outputPdfPath = "D:\\merged_final.pdf";

            // 步骤3：执行合并
            mergePdfWithNewPageStart(inputPdfPaths, outputPdfPath);
        } catch (Exception e) {
            e.printStackTrace();
            System.err.println("PDF合并失败：" + e.getMessage());
        }
    }
}