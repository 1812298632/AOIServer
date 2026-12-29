package cn.cowin.njgz_aoi.entity;

import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;

import java.io.Serializable;

/**
 * @author yimen
 * @version 1.0
 * @since 2025/2/5 15:30
 */
@TableName("AOIWAFERDEFECTLIST")
@Data
public class AOIWaferDefectList implements Serializable {

    @TableField(exist = false)
    @JsonProperty("STEPID")
    private String stepId;

    @TableField(exist = false)
    @JsonProperty("WAFERID")
    private String waferId;

    @TableField("UUID")
    @JsonProperty("UUID")
    private String uuid;

    @TableField("DEFECTID")
    @JsonProperty("DEFECTID")
    private Integer defectId;

    @TableField("X")
    @JsonProperty("X")
    private Double x;

    @TableField("Y")
    @JsonProperty("Y")
    private Double y;

    @TableField("XREL")
    @JsonProperty("XREL")
    private Double xrel;

    @TableField("YREL")
    @JsonProperty("YREL")
    private Double yrel;

    @TableField("XINDEX")
    @JsonProperty("XINDEX")
    private Integer xindex;

    @TableField("YINDEX")
    @JsonProperty("YINDEX")
    private Integer yindex;

    @TableField("XSIZE")
    @JsonProperty("XSIZE")
    private Double xsize;

    @TableField("YSIZE")
    @JsonProperty("YSIZE")
    private Double ysize;

    @TableField("DEFECTAREA")
    @JsonProperty("DEFECTAREA")
    private Double defectArea;

    @TableField("DSIZE")
    @JsonProperty("DSIZE")
    private Double dsize;

    @TableField("CLASSNUMBER")
    @JsonProperty("CLASSNUMBER")
    private Integer classNumber;

    @TableField("ROUGHBINNUMBER")
    @JsonProperty("ROUGHBINNUMBER")
    private Integer roughBinNumber;

    @TableField(exist = false)
    @JsonProperty("ROUGHBINNUMBERTMP")
    private String roughBinNumberTmp;

    @TableField("CLUSTERNUMBER")
    @JsonProperty("CLUSTERNUMBER")
    private Integer clusterNumber;

    @TableField("MLCLSTYPE")
    @JsonProperty("MLCLSTYPE")
    private String mlclstype;

    @TableField("TEST")
    @JsonProperty("TEST")
    private Integer test;

    @TableField("IMAGECOUNT")
    @JsonProperty("IMAGECOUNT")
    private Integer imageCount;

    @TableField("IMAGELIST")
    @JsonProperty("IMAGELIST")
    private String imageList;

}
