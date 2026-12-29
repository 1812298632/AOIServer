package cn.cowin.njgz_aoi.service;

import cn.cowin.njgz_aoi.entity.AOIWaferDefectList;
import com.baomidou.mybatisplus.extension.service.IService;

import java.util.List;

/**
 * @author yimen
 * @version 1.0
 * @since 2025/2/10 16:06
 */
public interface AOIWaferDefectListService extends IService<AOIWaferDefectList> {
    List<AOIWaferDefectList> getWaferDefectList(String uuid, String stepID, String waferID);

}
