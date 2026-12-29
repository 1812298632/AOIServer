package cn.cowin.njgz_aoi.service.Impl;

import cn.cowin.njgz_aoi.entity.AOIWaferDefect;
import cn.cowin.njgz_aoi.entity.AOIWaferDefectAnalysis;
import cn.cowin.njgz_aoi.entity.AOIWaferDefectList;
import cn.cowin.njgz_aoi.mapper.AOIWaferDefectAnalysisMapper;
import cn.cowin.njgz_aoi.service.AOIWaferDefectAnalysisService;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

@Service
public class AOIWaferDefectAnalysisServiceImpl extends ServiceImpl<AOIWaferDefectAnalysisMapper, AOIWaferDefectAnalysis> implements AOIWaferDefectAnalysisService {

    @Override
    @Transactional
    public void caculateDefectListInfo(AOIWaferDefect aoiwafedefect, ArrayList<AOIWaferDefectList> defectLists) throws JsonProcessingException {
        AOIWaferDefectAnalysis defectAnalysis = new AOIWaferDefectAnalysis();
        defectAnalysis.setUuid(aoiwafedefect.getUuid());
        defectAnalysis.setFileTimestamp(aoiwafedefect.getFileTimestamp());
        defectAnalysis.setLotID(aoiwafedefect.getLotID());
        defectAnalysis.setWaferID(aoiwafedefect.getWaferID());
        defectAnalysis.setDeviceID(aoiwafedefect.getDeviceID());
        String[] split = aoiwafedefect.getStepID().split("-");
        String input =aoiwafedefect.getStepID();
        defectAnalysis.setStepID(aoiwafedefect.getStepID());
        /*// 获取第一个 - 之前的字符串
        int firstDashIndex = input.indexOf('-');
        //String beforeFirstDash = (firstDashIndex != -1) ? input.substring(0, firstDashIndex) : input;

        // 获取最后一个 - 之后的字符串
        int lastDashIndex = input.lastIndexOf('-');
        String afterLastDash = (lastDashIndex != -1 && lastDashIndex < input.length() - 1) ? input.substring(lastDashIndex + 1) : "";
*/
       /* // 获取第一个 - 和最后一个 - 之间的字符串
        String betweenDashes = "";
        if (firstDashIndex != -1 && lastDashIndex != -1 && firstDashIndex < lastDashIndex) {
            betweenDashes = input.substring(firstDashIndex + 1, lastDashIndex);
            defectAnalysis.setStepID(betweenDashes);

        }*/

        defectAnalysis.setStepSize(aoiwafedefect.getSizeTmp());
        //defectAnalysis.setClassNumberCount(countFieldValues(defectLists,"ClassNumberCount"));
        defectAnalysis.setRoughBinNumberCount(countFieldValues(defectLists,"RoughBinNumberCount"));
        //defectAnalysis.setClusterNumberCount(countFieldValues(defectLists,"ClusterNumberCount"));
        //defectAnalysis.setMlclstypeCount(countFieldValues(defectLists,"MlclstypeCount"));
        save(defectAnalysis);
    }

    /**
     * 统计指定字段的不同值及其出现次数，并返回排序后的 JSON 结果
     *
     * @param defectLists 数据列表
     * @param fieldName   字段名称（支持 ClassNumberCount, RoughBinNumberCount, ClusterNumberCount, MlclsTypeCount）
     * @return 排序后的 JSON 结果
     */
    public String countFieldValues(List<AOIWaferDefectList> defectLists, String fieldName) throws JsonProcessingException {
        // 使用 HashMap 统计每个字段值的出现次数
        Map<Object, Integer> fieldValueCountMap = new HashMap<>();

        for (AOIWaferDefectList defect : defectLists) {
            Object fieldValue = getFieldValue(defect, fieldName);
            if (fieldValue != null && !"0".equals(fieldValue+"")) {
                fieldValueCountMap.put(fieldValue, fieldValueCountMap.getOrDefault(fieldValue, 0) + 1);
            }
        }

        // 使用 TreeMap 对结果进行排序（从小到大）
        Map<Object, Integer> sortedMap = new TreeMap<>(fieldValueCountMap);

        // 将结果转换为 JSON 格式
        ObjectMapper objectMapper = new ObjectMapper();
        return objectMapper.writeValueAsString(sortedMap);
    }

    /**
     * 根据字段名称获取对象的字段值
     *
     * @param defect    对象
     * @param fieldName 字段名称
     * @return 字段值
     */
    private Object getFieldValue(AOIWaferDefectList defect, String fieldName) {
        switch (fieldName) {
            case "ClassNumberCount":
                return defect.getClassNumber();
            case "RoughBinNumberCount":
                return defect.getRoughBinNumber();
            case "ClusterNumberCount":
                return defect.getClusterNumber();
            case "MlclstypeCount":
                return defect.getMlclstype();
            default:
                throw new IllegalArgumentException("Invalid field name: " + fieldName);
        }
    }
}
