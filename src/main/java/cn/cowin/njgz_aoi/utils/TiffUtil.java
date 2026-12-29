package cn.cowin.njgz_aoi.utils;

import cn.cowin.njgz_aoi.dto.TiffPageDto;
import net.coobird.thumbnailator.Thumbnails;
import org.apache.commons.imaging.Imaging;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.imageio.ImageIO;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;

/**
 * TIFF 文件处理工具类
 *
 * @author yimen
 * @version 1.0
 * @since 2025/2/14 13:28
 */
public class TiffUtil {

    private static final Logger logger = LoggerFactory.getLogger(TiffUtil.class);

    /**
     * 自定义字段的 TagInfo
     * 假设自定义字段的标签 ID 为 65000，字段名为 "DefectID"，类型为 ASCII
     */
//    private static final TagInfo CUSTOM_FIELD_DEFECT_ID = new TagInfo(
//            "DefectID", // 字段名
//            65000,      // 自定义字段的标签 ID
//            TiffTagConstants.FieldTypeLong // 字段类型
//    );

    /**
     * 解析 TIFF 文件，返回所有页面的信息
     *
     * @param file TIFF 文件路径
     * @return 包含所有页面信息的列表
     * @throws IOException 如果文件读取失败
     */
    public static List<TiffPageDto> parseTiff(Path file,String waferId,String stepId) throws IOException {
        List<TiffPageDto> pages = new ArrayList<>();

        try {
            // 1. 读取文件字节数据
            byte[] bytes = Files.readAllBytes(file);

            // 2. 使用 Apache Imaging 解析 TIFF 图像
            List<BufferedImage> imageList = Imaging.getAllBufferedImages(bytes);
            BufferedImage[] images = imageList.toArray(new BufferedImage[0]);


            // 4. 遍历所有页面并生成 DTO
            for (int i = 0; i < images.length; i++) {
                BufferedImage image = images[i];
                TiffPageDto dto = new TiffPageDto();

                // 设置页面信息
                dto.setPageNumber(i + 1);
                dto.setWidth(image.getWidth());
                dto.setHeight(image.getHeight());
                dto.setWaferId(waferId);
                dto.setStepId(stepId);


                // 生成缩略图并转换为 Base64
                dto.setThumbnail(generateThumbnailBase641(image));

                pages.add(dto);
            }
        } catch (IOException  e) {
            logger.error("解析 TIFF 文件失败: {}", file, e);
            throw new IOException("解析 TIFF 文件失败", e);
        }

        return pages;
    }

    /**
     * 生成缩略图并返回 Base64 字符串
     *
     * @param image 原始图片
     * @return Base64 编码的缩略图
     * @throws IOException 如果缩略图生成失败
     */
    private static String generateThumbnailBase64(BufferedImage image) throws IOException {
        try (ByteArrayOutputStream os = new ByteArrayOutputStream()) {
            // 使用 Thumbnailator 生成缩略图（调整为 200x200）
            Thumbnails.of(image)
                    .size(200, 200)
                    .outputFormat("png")
                    .toOutputStream(os);

            // 转换为 Base64
            return "data:image/png;base64," +
                    Base64.getEncoder().encodeToString(os.toByteArray());
        }
    }


    public static String generateThumbnailBase641(BufferedImage originalImage) {
        try {
            // 定义缩略图的尺寸
            int thumbnailWidth = 256;
            int thumbnailHeight = 388;

            // 创建缩略图
            BufferedImage thumbnail = new BufferedImage(thumbnailWidth, thumbnailHeight, originalImage.getType());
            Graphics2D g2d = thumbnail.createGraphics();

            // 设置渲染提示以提高图像质量
            g2d.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
            g2d.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
            g2d.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

            // 绘制缩略图
            g2d.drawImage(originalImage, 0, 0, thumbnailWidth, thumbnailHeight, null);
            g2d.dispose();

            // 将缩略图转换为字节数组
            ByteArrayOutputStream baos = new ByteArrayOutputStream();
            ImageIO.write(thumbnail, "png", baos);
            byte[] thumbnailBytes = baos.toByteArray();

            // 将字节数组转换为 Base64 字符串
            return "data:image/png;base64," + Base64.getEncoder().encodeToString(thumbnailBytes);
        } catch (IOException e) {
            logger.error("生成缩略图并转换为 Base64 时出错", e);
            return null;
        }
    }
}
