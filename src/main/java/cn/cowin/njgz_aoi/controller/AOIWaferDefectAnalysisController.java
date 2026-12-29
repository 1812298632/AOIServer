package cn.cowin.njgz_aoi.controller;

import cn.cowin.njgz_aoi.dto.AnalysisQueryParamsDto;
import cn.cowin.njgz_aoi.entity.AOIWaferDefect;
import cn.cowin.njgz_aoi.entity.AOIWaferDefectAnalysis;
import cn.cowin.njgz_aoi.service.AOIWaferDefectAnalysisService;
import cn.cowin.njgz_aoi.utils.DateParser;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.*;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.text.ParseException;
import java.util.*;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/aoiWaferDefectAnalysis")
@Slf4j
public class AOIWaferDefectAnalysisController {

    @Autowired
    private AOIWaferDefectAnalysisService aoiWaferDefectAnalysisService;


    @GetMapping("/{uuid}")
    public AOIWaferDefectAnalysis getById(@PathVariable String uuid) {
        return aoiWaferDefectAnalysisService.getById(uuid);
    }
    @PostMapping("/getAOIWaferDefectAnalysis")
    public List<AOIWaferDefectAnalysis> getById(@RequestBody AnalysisQueryParamsDto aoiWaferDefectAnalysis) throws ParseException {

//        // 手动将对象属性提取到 Map 中
//        Map<String, Object> map = new HashMap<>();
//        Field[] fields = aoiWaferDefectAnalysis.getClass().getDeclaredFields();
//        for (Field field : fields) {
//            try {
//                field.setAccessible(true); // 允许访问私有字段
//                Object value = field.get(aoiWaferDefectAnalysis);
//                if (!StringUtils.isEmpty(value)) {
//                    map.put(field.getName(), value); // 将非空字段添加到 Map 中
//                }
//            } catch (IllegalAccessException e) {
//                e.printStackTrace(); // 处理异常
//            }
//        }

        // 设置查询条件
        QueryWrapper<AOIWaferDefectAnalysis> wrapper = new QueryWrapper<>();
        wrapper.lambda()
              //  .eq(!StringUtils.isEmpty(aoiWaferDefectAnalysis.getLotID()),AOIWaferDefectAnalysis::getLotID, aoiWaferDefectAnalysis.getLotID())
                .like(!StringUtils.isEmpty(aoiWaferDefectAnalysis.getWaferId()),AOIWaferDefectAnalysis::getWaferID, aoiWaferDefectAnalysis.getWaferId())
                .like(!StringUtils.isEmpty(aoiWaferDefectAnalysis.getDeviceId()),AOIWaferDefectAnalysis::getDeviceID, aoiWaferDefectAnalysis.getDeviceId())
                .ge(!StringUtils.isEmpty(aoiWaferDefectAnalysis.getStartTime()),AOIWaferDefectAnalysis::getFileTimestamp, StringUtils.isEmpty(aoiWaferDefectAnalysis.getStartTime())?"":DateParser.parseDate(aoiWaferDefectAnalysis.getStartTime()))
                .le(!StringUtils.isEmpty(aoiWaferDefectAnalysis.getEndTime()),AOIWaferDefectAnalysis::getFileTimestamp, StringUtils.isEmpty(aoiWaferDefectAnalysis.getEndTime())?"":DateParser.parseDate(aoiWaferDefectAnalysis.getEndTime()));

        wrapper.lambda().orderByDesc(AOIWaferDefectAnalysis::getFileTimestamp);
        log.info("getAOIWaferDefectAnalysis query start");
        log.info("waiting.....");
        List<AOIWaferDefectAnalysis> aoiWaferDefectAnalyses = aoiWaferDefectAnalysisService.getBaseMapper().selectList(wrapper);
        log.info("getAOIWaferDefectAnalysis query end, Size {}",aoiWaferDefectAnalyses.size());

        return aoiWaferDefectAnalyses;
    }
}
