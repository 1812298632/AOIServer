package cn.cowin.njgz_aoi.service.Impl;


import cn.cowin.njgz_aoi.entity.AOIWaferDefect;
import cn.cowin.njgz_aoi.entity.AOIWaferDefectList;
import cn.cowin.njgz_aoi.entity.WaferMap;
import cn.cowin.njgz_aoi.entity.WaferMapDetail;
import cn.cowin.njgz_aoi.mapper.WaferMapDetailMapper;
import cn.cowin.njgz_aoi.mapper.WaferMapMapper;
import cn.cowin.njgz_aoi.service.WaferMapDetailService;
import cn.cowin.njgz_aoi.service.WaferMapService;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import jdk.nashorn.internal.ir.CallNode;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.util.CollectionUtils;

import java.io.BufferedReader;
import java.io.FileReader;
import java.io.IOException;
import java.text.ParseException;
import java.util.*;
import java.util.stream.Collectors;

/**
 * @author yimen
 * @version 1.0
 * @since 2025/2/10 16:06
 */
@Service
@Slf4j
public class WaferMapServiceImpl extends ServiceImpl<WaferMapMapper, WaferMap> implements WaferMapService {

    @Autowired
    private WaferMapMapper waferMapMapper;

    @Autowired
    private WaferMapService waferMapService;

    @Autowired
    private WaferMapDetailMapper waferMapDetailMapper;

    @Autowired
    private WaferMapDetailService waferMapDetailService;

    @Override
    public void insertDataFromFile(String filePath, String targetPath) throws IOException {

        String eqpId = "";
        ArrayList<String> goodNum = new ArrayList<>();
        goodNum.add("49");
        goodNum.add("31");

        if(filePath.endsWith(".txt")){
            eqpId ="new";
        }else{
            eqpId ="old";
        }


        log.info("insertDataFromFile  Start");
        try (BufferedReader reader = new BufferedReader(new FileReader(filePath))) {
            String line;
            WaferMap waferMap = new WaferMap();
            waferMap.setEqptype(eqpId);
            waferMap.setFileTimestamp(new Date());
            waferMap.setFromfile(filePath);

            ArrayList<WaferMapDetail> waferMapDetails = new ArrayList<>();
            int xIndex = 0;
            int yIndex = 0;

            String uuid = UUID.randomUUID().toString().replace("-", "");
            waferMap.setUuid(uuid);
            while ((line = reader.readLine()) != null) {
                // 去除行首的空格和行尾的分号
                line = line.trim();
                if (line.endsWith(";")) {
                    line = line.substring(0, line.length() - 1);
                }
                // 查找第一个空格的位置
                int firstMaoHaoIndex = line.indexOf(':');


                if (firstMaoHaoIndex != -1) {
                    // 提取键和值
                    String key = line.substring(0, firstMaoHaoIndex);
                    String value = line.substring(firstMaoHaoIndex + 1);
                    switch (key) {
                        case "DEVICE":
                            waferMap.setDevice(value);
                            //waferMap.setWaferid(value);


                            // 获取第一个 - 之前的字符串
                            int firstDashIndex = value.indexOf('-');
                            String beforeFirstDash = (firstDashIndex != -1) ? value.substring(0, firstDashIndex) : value;

                            // 获取最后一个 - 之后的字符串
                            int lastDashIndex = value.lastIndexOf('-');
                            String afterLastDash = (lastDashIndex != -1 && lastDashIndex < value.length() - 1) ? value.substring(lastDashIndex + 1) : "";
                            waferMap.setDevice(beforeFirstDash);
                            // 获取第一个 - 和最后一个 - 之间的字符串
                            String betweenDashes = "";
                            if (firstDashIndex != -1 && lastDashIndex != -1 && firstDashIndex < lastDashIndex) {
                                betweenDashes = value.substring(firstDashIndex + 1, lastDashIndex);
                                waferMap.setStepid(betweenDashes);

                            }


                            break;
                        case "LOT":
                            waferMap.setLot(value);
                            break;
                        case "WAFER":
                            waferMap.setSlotid(Double.valueOf(value));
                            break;
                        case "FNLOC":
                            waferMap.setFnloc(value);
                            break;
                        case "ROWCT":
                            waferMap.setRowct(Double.valueOf(value));
                            break;
                        case "COLCT":
                            waferMap.setColct(Double.valueOf(value));
                            break;
                        case "BCEQU":
                            waferMap.setBcequ(Double.valueOf(value));
                            break;
                        case "REFPX":
                            waferMap.setRefpx(Double.valueOf(value));
                            break;
                        case "REFPY":
                            waferMap.setRefpy(Double.valueOf(value));
                            break;
                        case "DUTMS":
                            waferMap.setDutms(value);
                            break;
                        case "XDIES":
                            waferMap.setXdies(Double.valueOf(value));
                            break;
                        case "YDIES":
                            waferMap.setYdies(Double.valueOf(value));
                            break;
                        case "RowData":

                            yIndex = 0;

                            List<String> lists = Arrays.asList(value.split(" "));

                            for (String s : lists) {
                                WaferMapDetail waferMapDetail = new WaferMapDetail();

                                waferMapDetail.setXindex(xIndex);
                                waferMapDetail.setUuid(uuid);
                                waferMapDetail.setYindex(yIndex);
                                waferMapDetail.setValue(s);

                                waferMapDetails.add(waferMapDetail);
                                yIndex++;
                            }


                            xIndex++;

                            break;

                    }
                }
            }

            int size = waferMapDetails.size();
            long count = waferMapDetails.stream().filter(x -> goodNum.contains(x.getValue())).count();

            waferMap.setSumdie((double) waferMapDetails.size());
            waferMap.setGoodedie((double) count);
            waferMap.setNgdie((double) (size - count));


            LambdaQueryWrapper<WaferMap> wrapper = new LambdaQueryWrapper<>();
            wrapper.eq(WaferMap::getStepid, waferMap.getStepid())
                    .eq(WaferMap::getLot, waferMap.getLot())
                    .eq(WaferMap::getDevice, waferMap.getDevice());


            List<WaferMap> waferMapList = waferMapService.list(wrapper);

            if(!CollectionUtils.isEmpty(waferMapList)){
                //删除
                List<String> uidList = waferMapList.stream().map(WaferMap::getUuid).collect(Collectors.toList());
                int waferMapDel = waferMapMapper.deleteBatchIds(uidList);

                LambdaQueryWrapper<WaferMapDetail> detailLambdaQueryWrapper = new LambdaQueryWrapper<>();
                detailLambdaQueryWrapper.in(WaferMapDetail::getUuid,uidList);

                int anyDel = waferMapDetailMapper.delete(detailLambdaQueryWrapper);
                log.info("数据已经存在,删除原有数据,UUID {},Lot Id {},工步 {}",uidList,waferMap.getLot(),waferMap.getStepid());
                log.info("WaferMap 删除数量{},WaferMapDetail 删除数量{}",waferMapDel,anyDel);
                log.info("删除成功");
            }



            waferMapService.save(waferMap);
            waferMapDetailService.saveBatch(waferMapDetails);

            log.info("数据保存成功. UUID {},DetailList {}",waferMap.getUuid(),waferMapDetails.size());

        } catch (Exception e) {
            e.printStackTrace();
        }
    }

}
