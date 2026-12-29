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
@TableName("AOIWAFERDEFECTANALYSIS")
@Data
public class AOIWaferDefectAnalysis implements Serializable {

    @TableId(value = "UUID", type = IdType.ASSIGN_UUID)
    private String uuid;


    @TableField("FILETIMESTAMP")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm", timezone = "GMT+8")
    private Date fileTimestamp;


    @TableField("LOTID")
    private String lotID;

    @TableField("WAFERID")
    private String waferID;

    @TableField("DEVICEID")
    private String deviceID;


    @TableField("STEPID")
    private String stepID;


    @TableField("STEPSIZE")
    private String stepSize;


    @TableField("CLASSNUMBERCOUNT")
    private String classNumberCount;

    @TableField("ROUGHBINNUMBERCOUNT")
    private String roughBinNumberCount;

    @TableField("CLUSTERNUMBERCOUNT")
    private String clusterNumberCount;

    @TableField("MLCLSTYPECOUNT")
    private String mlclstypeCount;
}
