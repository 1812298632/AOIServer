package cn.cowin.njgz_aoi.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;
import java.util.Date;

/**
 * @author yimen
 * @version 1.0
 * @since 2025/2/5 15:30
 */
@TableName("WAFERMAPDETAILOLD")
@Data
public class WaferMapDetail implements Serializable {


    @TableField(exist = false)
    private Double  diePitchX;
    @TableField(exist = false)
    private Double  diePitchY;

    @TableField(exist = false)
    private BigDecimal  dieOriginX;
    @TableField(exist = false)
    private BigDecimal  dieOriginY;

    @TableField(exist = false)
    private BigDecimal  streetWidthX;
    @TableField(exist = false)
    private BigDecimal  streetWidthY;


    @TableField(exist = false)
    private BigDecimal  sampleCenterLocationX;

    @TableField(exist = false)
    private BigDecimal sampleCenterLocationY;


    @TableField("UUID")
    @JsonProperty("UUID")
    private String uuid;


    @TableField(exist = false)
    @JsonProperty("X")
    private Integer x;

    @TableField(exist = false)
    @JsonProperty("Y")
    private Integer y;

    @TableField("XINDEX")
    @JsonProperty("XINDEX")
    private Integer xindex;

    @TableField("YINDEX")
    @JsonProperty("YINDEX")
    private Integer yindex;

    @TableField("VALUE")
    @JsonProperty("VALUE")
    private String value;

}
