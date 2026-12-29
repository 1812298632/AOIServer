package cn.cowin.njgz_aoi.mapper;

import cn.cowin.njgz_aoi.entity.AOIWaferDefectList;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;

import java.util.List;

/**
 * @author yimen
 * @version 1.0
 * @since 2025/2/5 15:46
 */
@Mapper
public interface AOIWaferDefectListMapper extends BaseMapper<AOIWaferDefectList> {
    List<AOIWaferDefectList> getWaferDefectList(String uuid, String stepID, String waferID);
}
