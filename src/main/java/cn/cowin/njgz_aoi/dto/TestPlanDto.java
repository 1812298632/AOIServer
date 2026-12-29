package cn.cowin.njgz_aoi.dto;

import com.alibaba.fastjson.annotation.JSONField;

import lombok.Data;

/**
 * @author yimen
 * @version 1.0
 * @since 2025/2/6 14:21
 */
@Data
public class TestPlanDto {
    @JSONField(name = "XINDEX")
    private int xIndex;
    @JSONField(name = "YINDEX")
    private int yIndex;



    public TestPlanDto(Integer valueOf, Integer valueOf1) {
        this.xIndex=valueOf;
        this.yIndex=valueOf1;
    }
}
