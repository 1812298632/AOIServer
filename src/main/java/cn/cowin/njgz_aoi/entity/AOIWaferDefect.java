package cn.cowin.njgz_aoi.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;
import java.util.Date;

/**
 * @author yimen
 * @version 1.0
 * @since 2025/2/5 15:30
 */
@TableName("AOIWAFERDEFECT")
@Data
public class AOIWaferDefect implements Serializable {
    @TableField(exist = false)
    private String startTime;

    @TableField(exist = false)
    private String endTime;

    @TableId(value = "UUID", type = IdType.ASSIGN_UUID)
    private String uuid;

    @TableField("FILEVERSION")
    private String fileVersion;

    @TableField("FILETIMESTAMP")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm", timezone = "GMT+8")
    private Date fileTimestamp;

    @TableField("INSPECTIONSTATIONID")
    private String inspectionStationID;

    @TableField("SAMPLETYPE")
    private String sampleType;

    @TableField("RESULTTIMESTAMP")
    private Date resultTimestamp;

    @TableField("LOTID")
    private String lotID;

    @TableField("SAMPLESIZE")
    private String sampleSize;

    @TableField("DEVICEID")
    private String deviceID;

    @TableField("SETUPID")
    private String setupID;

    @TableField("STEPID")
    private String stepID;

    @TableField(exist = false)
    private String sizeTmp;

    @TableField("SAMPLEORIENTATIONMARKTYPE")
    private String sampleOrientationMarkType;

    @TableField("ORIENTATIONMARKLOCATION")
    private String orientationMarkLocation;

    @TableField("DIEPITCHX")
    private BigDecimal  diePitchX;
    @TableField("DIEPITCHY")
    private BigDecimal  diePitchY;

    @TableField("DIEORIGINX")
    private BigDecimal  dieOriginX;
    @TableField("DIEORIGINY")
    private BigDecimal  dieOriginY;

    @TableField("STREETWIDTHX")
    private BigDecimal  streetWidthX;
    @TableField("STREETWIDTHY")
    private BigDecimal  streetWidthY;

    @TableField("WAFERID")
    private String waferID;

    @TableField("SLOT")
    private String slot;

    @TableField("SAMPLECENTERLOCATIONX")
    private BigDecimal  sampleCenterLocationX;

    @TableField("SAMPLECENTERLOCATIONY")
    private BigDecimal sampleCenterLocationY;

    @TableField("TIFFFILENAME")
    private String tiffFileName;

    @TableField("INSPECTIONTEST")
    private String inspectionTest;

    @TableField("SAMPLETESTPLAN")
    private String sampleTestPlan;

    @TableField("AREAPERTEST")
    private String areaPerTest;

    /*@TableField("DEFECTLIST")
    private String defectLAOIWaferDefectist;*/

    @TableField("SUMMARYLIST")
    private String summaryList;


}
