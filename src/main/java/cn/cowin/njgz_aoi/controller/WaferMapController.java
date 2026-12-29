package cn.cowin.njgz_aoi.controller;

import cn.cowin.njgz_aoi.configuration.FilePath;
import cn.cowin.njgz_aoi.dto.ImageDto;
import cn.cowin.njgz_aoi.dto.OptionDto;
import cn.cowin.njgz_aoi.dto.TiffPageDto;
import cn.cowin.njgz_aoi.entity.AOIWaferDefect;
import cn.cowin.njgz_aoi.entity.AOIWaferDefectList;
import cn.cowin.njgz_aoi.entity.WaferMap;
import cn.cowin.njgz_aoi.entity.WaferMapDetail;
import cn.cowin.njgz_aoi.service.AOIWaferDefectListService;
import cn.cowin.njgz_aoi.service.AOIWaferDefectService;
import cn.cowin.njgz_aoi.service.WaferMapDetailService;
import cn.cowin.njgz_aoi.service.WaferMapService;
import cn.cowin.njgz_aoi.utils.DateParser;
import cn.cowin.njgz_aoi.utils.TiffUtil;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.*;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.text.ParseException;
import java.util.ArrayList;
import java.util.List;

/**
 * @author yimen
 * @version 1.0
 * @since 2025/2/8 17:26
 */

@RestController
@Slf4j
@RequestMapping("/api/waferMap")
public class WaferMapController {

    @Autowired
    private WaferMapService waferMapService;

    @Autowired
    private WaferMapDetailService waferMapDetailService;
    @PostMapping("/getWaferMapDetailList")
    public List<WaferMapDetail> getWaferMapDetail(@RequestBody WaferMap waferMap) throws ParseException {
        QueryWrapper<WaferMapDetail> wrapper = new QueryWrapper<>();

        wrapper.lambda().eq(WaferMapDetail::getUuid,waferMap.getUuid());
        List<WaferMapDetail> waferMapList = waferMapDetailService.getBaseMapper().selectList(wrapper);

        return waferMapList;
    }

    @PostMapping("/getWaferMap")
    public List<WaferMap> getWaferMap(@RequestBody WaferMap waferMap) throws ParseException {


        QueryWrapper<WaferMap> wrapper = new QueryWrapper<>();

        wrapper.lambda()
                .like(!StringUtils.isEmpty(waferMap.getStepid()), WaferMap::getStepid, waferMap.getStepid());

        if (!StringUtils.isEmpty(waferMap.getStartTime())) {
            wrapper.lambda().ge(WaferMap::getFileTimestamp, DateParser.parseDate(waferMap.getStartTime()));

        }
        if (!StringUtils.isEmpty(waferMap.getEndTime())) {
            wrapper.lambda().le(WaferMap::getFileTimestamp, DateParser.parseDate(waferMap.getEndTime()));

        }
        //wrapper.lambda().orderByDesc(AOIWaferDefect::getFileTimestamp);


        log.info("getWaferMap query start");
        log.info("waiting.....");
        List<WaferMap> waferMapList = waferMapService.getBaseMapper().selectList(wrapper);

        for (WaferMap map : waferMapList) {
            map.setDiePitchX(11992.6500000000);
            map.setDieOriginX(new BigDecimal(0.0000000000));
            map.setStreetWidthX(new BigDecimal(0.0000000000));
            //map.setSampleCenterLocationX(new BigDecimal(11899.3200000000));
            map.setDiePitchY(8461.2330000000);
            map.setDieOriginY(new BigDecimal(0.0000000000));
            map.setStreetWidthY(new BigDecimal(0.0000000000));
            //map.setSampleCenterLocationY(new BigDecimal(9552.5430000000));
        }

        //List<AOIWaferDefect> aoiWaferDefects = aoiWaferDefectService.selectList(aoiWaferDefect);
        /*for (AOIWaferDefect waferDefect : aoiWaferDefects) {
            String stepID = waferDefect.getStepID();
            // 获取第一个 - 之前的字符串
            int firstDashIndex = waferDefect.getStepID().indexOf('-');
            String beforeFirstDash = (firstDashIndex != -1) ? stepID.substring(0, firstDashIndex) : stepID;

            // 获取最后一个 - 之后的字符串
            int lastDashIndex = stepID.lastIndexOf('-');
            String afterLastDash = (lastDashIndex != -1 && lastDashIndex < stepID.length() - 1) ? stepID.substring(lastDashIndex + 1) : "";

            // 获取第一个 - 和最后一个 - 之间的字符串
            String betweenDashes = "";
            if (firstDashIndex != -1 && lastDashIndex != -1 && firstDashIndex < lastDashIndex) {
                betweenDashes = stepID.substring(firstDashIndex + 1, lastDashIndex);
                waferDefect.setStepID(betweenDashes);

            }
        }*/

        log.info("getWaferMap query end, Size {}", waferMapList.size());
        return waferMapList;
    }

}
