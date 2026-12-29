package cn.cowin.njgz_aoi.dto;

import com.alibaba.fastjson.annotation.JSONField;
import lombok.Data;

/**
 * @author yimen
 * @version 1.0
 * @since 2025/2/6 14:21
 */
@Data
public class ImageDto {
    private String waferId ;

    private String uuid ;

    private String roughbinNumber;
    private String imageList;

}
