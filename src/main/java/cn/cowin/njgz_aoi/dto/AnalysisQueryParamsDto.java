package cn.cowin.njgz_aoi.dto;

import com.baomidou.mybatisplus.annotation.TableField;
import lombok.Data;

/**
 * @author yimen
 * @version 1.0
 * @since 2025/2/21 14:15
 */
@Data
public class AnalysisQueryParamsDto {
    private String startTime;
    private String endTime;
    private String lotID;
    private String waferId;

    private String deviceId;
}
