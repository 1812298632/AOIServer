package cn.cowin.njgz_aoi.service;

import cn.cowin.njgz_aoi.dto.ImageDto;
import cn.cowin.njgz_aoi.dto.OptionDto;
import cn.cowin.njgz_aoi.entity.AOIWaferDefect;
import com.baomidou.mybatisplus.extension.service.IService;
import org.springframework.transaction.annotation.Transactional;

import java.io.IOException;
import java.util.List;

/**
 * @author yimen
 * @version 1.0
 * @since 2025/2/10 16:06
 */
public interface AOIWaferDefectService  extends IService<AOIWaferDefect> {
    void insertDataFromFirstFile() throws IOException;

    @Transactional
    void insertDataFromFile(String filePath,String targetPath) throws IOException;

    List<OptionDto> getAllWaferIdList();

    List<ImageDto> getToughbinNumberImageList(String waferID, String stepID);


    List<AOIWaferDefect> selectList(AOIWaferDefect aoiWaferDefect);

    List<OptionDto> getStepIdList(String waferID);

}
