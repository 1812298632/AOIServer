package cn.cowin.njgz_aoi.service.Impl;

import cn.cowin.njgz_aoi.configuration.FilePath;
import cn.cowin.njgz_aoi.dto.ImageDto;
import cn.cowin.njgz_aoi.dto.OptionDto;
import cn.cowin.njgz_aoi.dto.TestPlanDto;
import cn.cowin.njgz_aoi.entity.AOIWaferDefect;
import cn.cowin.njgz_aoi.entity.AOIWaferDefectAnalysis;
import cn.cowin.njgz_aoi.entity.AOIWaferDefectList;
import cn.cowin.njgz_aoi.mapper.AOIWaferDefectAnalysisMapper;
import cn.cowin.njgz_aoi.mapper.AOIWaferDefectListMapper;
import cn.cowin.njgz_aoi.mapper.AOIWaferDefectMapper;
import cn.cowin.njgz_aoi.service.AOIWaferDefectAnalysisService;
import cn.cowin.njgz_aoi.service.AOIWaferDefectListService;
import cn.cowin.njgz_aoi.service.AOIWaferDefectService;
import com.alibaba.fastjson.JSON;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.CollectionUtils;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.*;
import java.util.stream.Collectors;

/**
 * @author yimen
 * @version 1.0
 * @since 2025/2/5 15:47
 */
@Service
@Slf4j
public class AOIWaferDefectServiceImpl extends ServiceImpl<AOIWaferDefectMapper,AOIWaferDefect> implements AOIWaferDefectService {
    @Autowired
    private AOIWaferDefectMapper aoiWaferDefectMapper;
    @Autowired
    private AOIWaferDefectListMapper aoiWaferDefectListMapper;
    @Autowired
    private AOIWaferDefectListService aoiWaferDefectListService;
    @Autowired
    private AOIWaferDefectAnalysisMapper aoiWaferDefectAnalysisMapper;
    @Autowired
    private AOIWaferDefectAnalysisService aoiWaferDefectAnalysisService;

    @Autowired
    private FilePath filePath;

    private static final SimpleDateFormat dateFormat = new SimpleDateFormat("MM-dd-yy HH:mm:ss");

    public static Date convertStringToDate(String dateString) throws ParseException {
        return dateFormat.parse(dateString);
    }
    @Override
    @Transactional
    public void insertDataFromFirstFile() throws IOException {
        // 获取指定目录下的第一个文件
        List<File> files = Files.list(Paths.get(filePath.getWaferdefect()))
                .filter(Files::isRegularFile)
                .map(java.nio.file.Path::toFile)
                .collect(Collectors.toList());

        if (!files.isEmpty()) {
//            File firstFile = files.get(0);
            for(File f:files){
                insertDataFromFile(f.getAbsolutePath(),"");
            }
        } else {
            throw new IOException("No files found in the directory.");
        }
    }
    @Override
    @Transactional
    public void insertDataFromFile(String filePath,String targetPath) throws IOException {
        log.info("insertDataFromFile  Start");
        try (BufferedReader reader = new BufferedReader(new FileReader(filePath))) {
            String line;
            AOIWaferDefect aoiwafedefect = new AOIWaferDefect();
            ArrayList<AOIWaferDefectList> defectLists = new ArrayList<>();

            ArrayList<String> defectRecordSpec = new ArrayList<String>();
            ArrayList<String> summarySpec = new ArrayList<String>();
            String uuid = UUID.randomUUID().toString().replace("-","");
            aoiwafedefect.setUuid(uuid);
            while ((line = reader.readLine()) != null) {
                // 去除行首的空格和行尾的分号
                line = line.trim();
                if (line.endsWith(";")) {
                    line = line.substring(0, line.length() - 1);
                }
                // 查找第一个空格的位置
                int firstSpaceIndex = line.indexOf(' ');
                if (firstSpaceIndex != -1) {
                    // 提取键和值
                    String key = line.substring(0, firstSpaceIndex);
                    String value = line.substring(firstSpaceIndex + 1);
                    switch (key) {
                        case "FileVersion":
                            aoiwafedefect.setFileVersion(value);
                            break;
                        case "FileTimestamp":
                            Date date = convertStringToDate(value);
                            aoiwafedefect.setFileTimestamp(date);
                            break;
                        case "InspectionStationID":
                            aoiwafedefect.setInspectionStationID(value.replace("\"", ""));
                            break;
                        case "SampleType":
                            aoiwafedefect.setSampleType(value);
                            break;
                        case "ResultTimestamp":
                            Date dateResultTimestamp = convertStringToDate(value);

                            aoiwafedefect.setResultTimestamp(dateResultTimestamp);
                            break;
                        case "LotID":
                            aoiwafedefect.setLotID(value.replace("\"", ""));
                            break;
                        case "SampleSize":
                            aoiwafedefect.setSampleSize(value);
                            break;
                        case "DeviceID":
                            aoiwafedefect.setDeviceID(value.replace("\"", ""));
                            break;
                        case "SetupID":
                            aoiwafedefect.setSetupID(value.replace("\"", ""));
                            break;
                        case "StepID":
                            String input = value.replace("\"", "");

                            int count = input.length() - input.replace("-", "").length();

                            if(count == 1){
                                int index = input.indexOf('-');
                                String result = input.substring(0, index);

                                aoiwafedefect.setSizeTmp(input.substring(index + 1));
                                aoiwafedefect.setStepID(result);
                            }else if(count >= 2 ){
                                // 获取第一个 - 之前的字符串
                                int firstDashIndex = input.indexOf('-');
                                String beforeFirstDash = (firstDashIndex != -1) ? input.substring(0, firstDashIndex) : input;

                                // 获取最后一个 - 之后的字符串
                                int lastDashIndex = input.lastIndexOf('-');
                                String afterLastDash = (lastDashIndex != -1 && lastDashIndex < input.length() - 1) ? input.substring(lastDashIndex + 1) : "";
                                aoiwafedefect.setSizeTmp(afterLastDash);
                                // 获取第一个 - 和最后一个 - 之间的字符串
                                String betweenDashes = "";
                                if (firstDashIndex != -1 && lastDashIndex != -1 && firstDashIndex < lastDashIndex) {
                                    betweenDashes = input.substring(firstDashIndex + 1, lastDashIndex);
                                    aoiwafedefect.setStepID(betweenDashes);

                                }
                            }else{
                                aoiwafedefect.setStepID(input);
                            }


                            //aoiwafedefect.setStepID(value.replace("\"", ""));
                            break;
                        case "SampleOrientationMarkType":
                            aoiwafedefect.setSampleOrientationMarkType(value);
                            break;
                        case "OrientationMarkLocation":
                            aoiwafedefect.setOrientationMarkLocation(value);
                            break;
                        case "DiePitch":
                            String[] diePitch = value.trim().split("\\s+");
                            aoiwafedefect.setDiePitchX(new BigDecimal(diePitch[0]));
                            aoiwafedefect.setDiePitchY(new BigDecimal(diePitch[1]));
                            break;
                        case "DieOrigin":
                            String[] DieOrigin = value.trim().split("\\s+");
                            aoiwafedefect.setDieOriginX(new BigDecimal(DieOrigin[0]));
                            aoiwafedefect.setDieOriginY(new BigDecimal(DieOrigin[1]));
                            break;
                        case "StreetWidth":
                            String[] StreetWidth = value.trim().split("\\s+");
                            aoiwafedefect.setStreetWidthX(new BigDecimal(StreetWidth[0]));
                            aoiwafedefect.setStreetWidthY(new BigDecimal(StreetWidth[1]));
                            break;
                        case "WaferID":
                            aoiwafedefect.setWaferID(value.replace("\"", ""));
                            break;
                        case "Slot":
                            aoiwafedefect.setSlot(value);
                            break;
                        case "SampleCenterLocation":
                            String[] SampleCenterLocation = value.trim().split("\\s+");
                            aoiwafedefect.setSampleCenterLocationX(new BigDecimal(SampleCenterLocation[0]));
                            aoiwafedefect.setSampleCenterLocationY(new BigDecimal(SampleCenterLocation[1]));
                            break;
                        case "TiffFileName":
                            aoiwafedefect.setTiffFileName(targetPath+"/"+value);
                            break;
                        case "InspectionTest":
                            aoiwafedefect.setInspectionTest(value);
                            break;
                        case "SampleTestPlan":
                            //json
                            // 创建第一级的列表
                            List<TestPlanDto> listOfMaps0 = new ArrayList();
                            while ((line = reader.readLine()) != null) {
                                line = line.trim();

                                boolean endFlag = false;
                                if (line.endsWith(";")) {
                                    line = line.substring(0, line.length() - 1);
                                    endFlag = true;
                                }
                                String[] values = line.split("\\s+");
                                TestPlanDto dto = new TestPlanDto(Integer.valueOf(values[0]), Integer.valueOf(values[1]));

                                listOfMaps0.add(dto);
                                if (endFlag) {
                                    aoiwafedefect.setSampleTestPlan(JSON.toJSONString(listOfMaps0));

                                    break;
                                }
                            }
                            break;
                        case "AreaPerTest":
                            aoiwafedefect.setAreaPerTest(value);
                            break;
                        case "DefectRecordSpec":
                            //DefectList的表头 存为list
                            // 以空格为分隔符分割字符串
                            String[] parts = value.split("\\s+");
                            // 将分割后的字符串数组添加到列表中
                            for (String part : parts) {
                                // 检查是否到达分号，如果是，则停止添加
                                if (part.equals(";")) {
                                    break;
                                }
                                defectRecordSpec.add(part);
                            }
                        case "DefectList":
                            Integer num1 = Integer.valueOf(defectRecordSpec.get(0));
                            // 创建第一级的列表
                            List<Map<String, Object>> listOfMaps = new ArrayList<Map<String, Object>>();

                            while ((line = reader.readLine()) != null) {
                                line = line.trim();

                                boolean endFlag = false;
                                if (line.endsWith(";")) {
                                    line = line.substring(0, line.length() - 1);
                                    endFlag = true;
                                }

                                String[] values = line.split("\\s+");
                                if (values.length >= defectRecordSpec.size() - 1 && num1 > 0) {
                                    Map<String, Object> map = new HashMap<>();
                                    AOIWaferDefectList defect = new AOIWaferDefectList();
                                    defect.setUuid(uuid);
                                    for (int i = 1; i <= num1 - 1; i++) {
                                        List<String> defectClos = Arrays.asList(new String[]{"X", "Y", "XREL", "YREL", "XSIZE", "YSIZE", "DEFECTAREA", "DSIZE"});
                                        if (defectClos.contains(defectRecordSpec.get(i))){
                                            map.put(defectRecordSpec.get(i), new BigDecimal(values[i - 1]));
                                        }else{
                                            String valueStr = values[i - 1];
                                            double valueDouble = Double.parseDouble(valueStr);
                                            int intValue = Math.round((float) valueDouble); // 四舍五入（3.000000→3，3.5→4）
                                            map.put(defectRecordSpec.get(i), intValue);

                                            //map.put(defectRecordSpec.get(i), Integer.valueOf(values[i - 1]));
                                        }
                                        switch (defectRecordSpec.get(i)) {
                                            case "DEFECTID": defect.setDefectId(parseInt(values[i - 1])); break;
                                            case "X": defect.setX(parseDouble(values[i - 1])); break;
                                            case "Y": defect.setY(parseDouble(values[i - 1])); break;
                                            case "XREL": defect.setXrel(parseDouble(values[i - 1])); break;
                                            case "YREL": defect.setYrel(parseDouble(values[i - 1])); break;
                                            case "XINDEX": defect.setXindex(parseInt(values[i - 1])); break;
                                            case "YINDEX": defect.setYindex(parseInt(values[i - 1])); break;
                                            case "XSIZE": defect.setXsize(parseDouble(values[i - 1])); break;
                                            case "YSIZE": defect.setYsize(parseDouble(values[i - 1])); break;
                                            case "DEFECTAREA": defect.setDefectArea(parseDouble(values[i - 1])); break;
                                            case "DSIZE": defect.setDsize(parseDouble(values[i - 1])); break;
                                            case "CLASSNUMBER": defect.setClassNumber(parseInt(values[i - 1])); break;
                                            case "ROUGHBINNUMBER": defect.setRoughBinNumber(parseInt(values[i - 1])); break;
                                            case "CLUSTERNUMBER": defect.setClusterNumber(parseInt(values[i - 1])); break;
                                            case "MLCLSTYPE": defect.setMlclstype(values[i - 1]); break;
                                            case "TEST": defect.setTest(parseInt(values[i - 1])); break;
                                            case "IMAGECOUNT": defect.setImageCount(parseInt(values[i - 1])); break;
//                                            case "IMAGELIST": defect.setImageList(values[i - 1]); break;
                                        }
                                        if (i == num1 - 1) {
                                            List<String> strings = Arrays.asList(values).subList(i, values.length);
                                            defect.setImageList( strings.size() > 1 ? strings.get(1) : strings.get(0));
                                            map.put(defectRecordSpec.get(i + 1), strings.size() > 1 ? strings.get(1) : strings.get(0));

                                        }

                                    }
                                    listOfMaps.add(map);
                                    defectLists.add(defect);
//                                    aoiWaferDefectListMapper.insert(defect);

                                }
                                if (endFlag) {
                                    //aoiwafedefect.setDefectList(JSON.toJSONString(listOfMaps));
                                    break;
                                }

                            }
                            aoiWaferDefectListService.saveBatch(defectLists);

                            break;

                        case "SummarySpec":
                            //DefectList的表头 存为list
                            // 以空格为分隔符分割字符串
                            String[] parts2 = value.split("\\s+");
                            // 将分割后的字符串数组添加到列表中
                            for (String part : parts2) {
                                // 检查是否到达分号，如果是，则停止添加
                                if (part.equals(";")) {
                                    break;
                                }
                                summarySpec.add(part);
                            }
                        case "SummaryList":
                            Integer num11 = Integer.valueOf(summarySpec.get(0));
                            // 创建第一级的列表
                            List<Map<String, Object>> listOfMaps1 = new ArrayList<Map<String, Object>>();
                            while ((line = reader.readLine()) != null) {
                                line = line.trim();

                                boolean endFlag = false;
                                if (line.endsWith(";")) {
                                    line = line.substring(0, line.length() - 1);
                                    endFlag = true;
                                }

                                String[] values = line.split("\\s+");
                                if (values.length >= summarySpec.size() - 1 && num11 > 0) {
                                    Map<String, Object> map = new HashMap<>();
                                    for (int i = 1; i <= num11; i++) {
                                        if ("DEFDENSITY".equals(summarySpec.get(i))){
                                            map.put(summarySpec.get(i), new BigDecimal(values[i - 1]));
                                        }else{
                                            map.put(summarySpec.get(i),Integer.valueOf(values[i - 1]));
                                        }
                                    }
                                    listOfMaps1.add(map);
                                }
                                if (endFlag) {
                                    aoiwafedefect.setSummaryList(JSON.toJSONString(listOfMaps1));

                                    break;
                                }

                            }
                            break;
                    }
                }
            }
//            aoiwafedefect.setUuid(uuid);

            //导入之前先查询如果有数据 直接删除
            LambdaQueryWrapper<AOIWaferDefect> wrapper = new LambdaQueryWrapper<>();

            wrapper.eq(AOIWaferDefect::getWaferID,aoiwafedefect.getWaferID())
                    .eq(AOIWaferDefect::getStepID,aoiwafedefect.getStepID());
            List<AOIWaferDefect> aoiWaferDefects = aoiWaferDefectMapper.selectList(wrapper);

            if(!CollectionUtils.isEmpty(aoiWaferDefects)){
                //删除
                List<String> uidList = aoiWaferDefects.stream().map(AOIWaferDefect::getUuid).collect(Collectors.toList());


                int defectDel = aoiWaferDefectMapper.deleteBatchIds(uidList);

                LambdaQueryWrapper<AOIWaferDefectList> deftListWrapper = new LambdaQueryWrapper<>();

                deftListWrapper.in(AOIWaferDefectList::getUuid,uidList);
                int defectListDel = aoiWaferDefectListMapper.delete(deftListWrapper);


                LambdaQueryWrapper<AOIWaferDefectAnalysis> analysisWrapper = new LambdaQueryWrapper<>();

                analysisWrapper.in(AOIWaferDefectAnalysis::getUuid,uidList);
                int anyDel = aoiWaferDefectAnalysisMapper.delete(analysisWrapper);

                log.info("数据已经存在,删除原有数据,UUID {},WaferID {},工步 {}",uidList,aoiwafedefect.getWaferID(),aoiwafedefect.getStepID());
                log.info("AOIWAFERDEFECT 删除数量{},AOIWAFERDEFECTLIST 删除数量{}，AOIWAFERDEFECTANALYSIS 删除数量{}",defectDel,defectListDel,anyDel);
                log.info("删除成功");

            }
            aoiWaferDefectMapper.insert(aoiwafedefect);
            aoiWaferDefectAnalysisService.caculateDefectListInfo(aoiwafedefect,  defectLists);

            log.info("数据保存成功. UUID {},DefectList {}",aoiwafedefect.getUuid(),defectLists.size());
        } catch (ParseException e) {
            e.printStackTrace();
        }
        log.info("insertDataFromFile  End");
    }

    @Override
    public List<OptionDto> getAllWaferIdList() {

        return  aoiWaferDefectMapper.getAllWaferIdList();
    }

    @Override
    public List<ImageDto> getToughbinNumberImageList(String waferID, String stepID) {
        return  aoiWaferDefectMapper.getToughbinNumberImageList(waferID,stepID);
    }

    @Override
    public List<AOIWaferDefect> selectList(AOIWaferDefect aoiWaferDefect) {
        return aoiWaferDefectMapper.selectAoiWaferDefectList(aoiWaferDefect);
    }

    @Override
    public List<OptionDto> getStepIdList(String waferID) {
        return aoiWaferDefectMapper.getStepIdList(waferID);
    }


    private Double parseDouble(String value) {
        return value.isEmpty() ? null : Double.parseDouble(value);
    }

    private Integer parseInt(String value) {
        return value.isEmpty() ? null : Integer.parseInt(value);
    }

}
