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
@TableName("WAFERMAPOLD")
@Data
public class WaferMap implements Serializable {

    @TableField(exist = false)
    private String startTime;

    @TableField(exist = false)
    private String endTime;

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



    @TableId(value = "UUID", type = IdType.ASSIGN_UUID)
    private String uuid;

    @TableField("eqptype")
    private String eqptype;

    @TableField("device")
    private String device;

    @TableField("lot")
    private String lot;

    @TableField("stepid")
    private String stepid;

    @TableField("waferid")
    private String waferid;

    @TableField("slotid")
    private Double slotid;

    @TableField("rowct")
    private Double rowct;

    @TableField("colct")
    private Double colct;

    @TableField("bcequ")
    private Double bcequ;

    @TableField("refpx")
    private Double refpx;

    @TableField("refpy")
    private Double refpy;

    @TableField("dutms")
    private String dutms;

    @TableField("xdies")
    private Double xdies;

    @TableField("ydies")
    private Double ydies;

    @TableField("fnloc")
    private String fnloc;

    @TableField("goodedie")
    private Double goodedie;

    @TableField("ngdie")
    private Double ngdie;

    @TableField("sumdie")
    private Double sumdie;

    @TableField("wafersize")
    private String wafersize;

    @TableField("fromfile")
    private String fromfile;



    @TableField("filetimestamp")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm", timezone = "GMT+8")
    private Date fileTimestamp;
}
