package cn.cowin.njgz_aoi.mapper;

import cn.cowin.njgz_aoi.dto.ImageDto;
import cn.cowin.njgz_aoi.dto.OptionDto;
import cn.cowin.njgz_aoi.entity.AOIWaferDefect;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;

import java.util.List;

/**
 * @author yimen
 * @version 1.0
 * @since 2025/2/5 15:46
 */
@Mapper
public interface AOIWaferDefectMapper extends BaseMapper<AOIWaferDefect> {


    List<OptionDto> getAllWaferIdList();


    List<ImageDto> getToughbinNumberImageList(String waferId, String stepID);


    List<AOIWaferDefect> selectAoiWaferDefectList(AOIWaferDefect aoiWaferDefect);

    List<OptionDto> getStepIdList(String waferID);

}
