package cn.cowin.njgz_aoi.service;

import cn.cowin.njgz_aoi.entity.AOIWaferDefect;
import cn.cowin.njgz_aoi.entity.AOIWaferDefectAnalysis;
import cn.cowin.njgz_aoi.entity.AOIWaferDefectList;
import com.baomidou.mybatisplus.extension.service.IService;
import com.fasterxml.jackson.core.JsonProcessingException;

import java.util.ArrayList;

public interface AOIWaferDefectAnalysisService extends IService<AOIWaferDefectAnalysis> {
    void caculateDefectListInfo(AOIWaferDefect aoiwafedefect, ArrayList<AOIWaferDefectList> defectLists) throws JsonProcessingException;
}
