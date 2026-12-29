package cn.cowin.njgz_aoi.service.Impl;

import cn.cowin.njgz_aoi.entity.AOIWaferDefectList;
import cn.cowin.njgz_aoi.mapper.AOIWaferDefectListMapper;
import cn.cowin.njgz_aoi.service.AOIWaferDefectListService;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.*;

/**
 * @author yimen
 * @version 1.0
 * @since 2025/2/5 15:47
 */
@Service
public class AOIWaferDefectListServiceImpl extends ServiceImpl<AOIWaferDefectListMapper,AOIWaferDefectList> implements AOIWaferDefectListService {


    @Autowired
    private AOIWaferDefectListMapper aoiWaferDefectListMapper;

    @Override
    public List<AOIWaferDefectList> getWaferDefectList(String uuid, String stepID, String waferID) {
        return aoiWaferDefectListMapper.getWaferDefectList(uuid,stepID,waferID);
    }
}
