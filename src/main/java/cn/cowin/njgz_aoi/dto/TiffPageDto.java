package cn.cowin.njgz_aoi.dto;

import lombok.Data;

/**
 * @author yimen
 * @version 1.0
 * @since 2025/2/14 13:27
 */
@Data
public class TiffPageDto {
    private String fileName;      // 文件名
    private String uuid;      // uuid
    private String waferId;      // waferId
    private String stepId;      // stepId
    private String roughbinNumber;
    private int pageNumber;     // 页码
    private int width;          // 宽度
    private int height;         // 高度
    private String thumbnail;   // 缩略图 Base64
}
