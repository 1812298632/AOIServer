package cn.cowin.njgz_aoi.controller;

import cn.cowin.njgz_aoi.configuration.FilePath;
import cn.cowin.njgz_aoi.dto.ImageDto;
import cn.cowin.njgz_aoi.dto.OptionDto;
import cn.cowin.njgz_aoi.dto.TiffPageDto;
import cn.cowin.njgz_aoi.entity.AOIWaferDefect;
import cn.cowin.njgz_aoi.entity.AOIWaferDefectList;

import cn.cowin.njgz_aoi.service.AOIWaferDefectListService;
import cn.cowin.njgz_aoi.service.AOIWaferDefectService;
import cn.cowin.njgz_aoi.timer.TimerScheduledTask;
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
@RequestMapping("/api/aoiWaferDefect")
public class AOIWaferDefectController {
    @Autowired
    private FilePath filePath;
    @Autowired
    private AOIWaferDefectService aoiWaferDefectService;
    @Autowired
    private AOIWaferDefectListService aoiWaferDefectListService;
    @Autowired
    private TimerScheduledTask timerScheduledTask;

    /**
     * 分页查询AOI Wafer Defect列表
     *
     * @param currentPage 当前页码
     * @param pageSize    每页记录数
     * @return 分页结果
     */
    @GetMapping("/list")
    public Page<AOIWaferDefect> list(@RequestParam(defaultValue = "1") int currentPage,
                                     @RequestParam(defaultValue = "10") int pageSize) {
        Page<AOIWaferDefect> page = new Page<>(currentPage, pageSize);
        return aoiWaferDefectService.page(page);
    }


    @PostMapping("/getWaferIdList")
    public List<OptionDto> getWaferIdList() {

        return  aoiWaferDefectService.getAllWaferIdList();

    }

    @PostMapping("/getStepIdList")
    public List<OptionDto> getStepIdList(@RequestBody AOIWaferDefect aoiWaferDefect) {

        return  aoiWaferDefectService.getStepIdList(aoiWaferDefect.getWaferID());

    }


    @PostMapping("/getWaferDefectList")
    public String getWaferDefectList(@RequestBody AOIWaferDefect aoiWaferDefect) {
        // 创建 ObjectMapper 实例
        ObjectMapper objectMapper = new ObjectMapper();

        List<AOIWaferDefectList> aoiWaferDefectLists = aoiWaferDefectListService.getWaferDefectList(aoiWaferDefect.getUuid(),aoiWaferDefect.getStepID(),aoiWaferDefect.getWaferID());

        for (AOIWaferDefectList aoiWaferDefectList : aoiWaferDefectLists) {
            aoiWaferDefectList.setStepId(aoiWaferDefect.getStepID());
        }
        // 将 List 转换为 JSON 字符串
        String json = null;

        try {
            json = objectMapper.writeValueAsString(aoiWaferDefectLists);
        } catch (Exception e) {
            e.printStackTrace();
        }
        return json;

    }

    /**
     * 根据ID获取AOI Wafer Defect详情
     *
     * @param uuid ID
     * @return AOI Wafer Defect详情
     */
    @GetMapping("/getById")
    public AOIWaferDefect getById(@RequestParam String uuid) {
        return aoiWaferDefectService.getById(uuid);
    }


    @GetMapping("/timeJob")
    public void timeJob() {
         log.info("=================timeJob");
         timerScheduledTask.timerJob();
    }

    @PostMapping("/getWaferDefect")
    public List<AOIWaferDefect> getById(@RequestBody AOIWaferDefect aoiWaferDefect) throws ParseException {
        // 手动将对象属性提取到 Map 中
        /*Map<String, Object> map = new HashMap<>();
        Field[] fields = aoiWaferDefect.getClass().getDeclaredFields();


        for (Field field : fields) {
            try {
                field.setAccessible(true); // 允许访问私有字段
                Object value = field.get(aoiWaferDefect);
                if (!StringUtils.isEmpty(value)) {
                    map.put(field.getName(), value); // 将非空字段添加到 Map 中
                }
            } catch (IllegalAccessException e) {
                e.printStackTrace(); // 处理异常
            }
        }
        QueryWrapper<AOIWaferDefect> wrapper = new QueryWrapper<>();
        wrapper.allEq(map);*/

        QueryWrapper<AOIWaferDefect> wrapper = new QueryWrapper<>();

        wrapper.lambda().like(!StringUtils.isEmpty(aoiWaferDefect.getWaferID()), AOIWaferDefect::getWaferID, aoiWaferDefect.getWaferID())


                .like(!StringUtils.isEmpty(aoiWaferDefect.getStepID()), AOIWaferDefect::getStepID, aoiWaferDefect.getStepID());

        if (!StringUtils.isEmpty(aoiWaferDefect.getStartTime())) {
            wrapper.lambda().ge(AOIWaferDefect::getFileTimestamp, DateParser.parseDate(aoiWaferDefect.getStartTime()));

        }
        if (!StringUtils.isEmpty(aoiWaferDefect.getEndTime())) {
            wrapper.lambda().le(AOIWaferDefect::getFileTimestamp, DateParser.parseDate(aoiWaferDefect.getEndTime()));

        }
        wrapper.lambda().orderByDesc(AOIWaferDefect::getFileTimestamp);


        log.info("getWaferDefect query start");
        log.info("waiting.....");
        List<AOIWaferDefect> aoiWaferDefects = aoiWaferDefectService.getBaseMapper().selectList(wrapper);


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

        log.info("getWaferDefect query end, Size {}", aoiWaferDefects.size());
        return aoiWaferDefects;
    }

    /**
     * 添加AOI Wafer Defect记录
     *
     * @param aoiWaferDefect 添加的记录
     * @return 成功标志
     */
    @PostMapping("/add")
    public void add(@RequestBody AOIWaferDefect aoiWaferDefect) throws IOException {
        aoiWaferDefectService.insertDataFromFirstFile();

    }

    /**
     * 更新AOI Wafer Defect记录
     *
     * @param aoiWaferDefect 更新的记录
     * @return 成功标志
     */
    @PostMapping("/update")
    public boolean update(@RequestBody AOIWaferDefect aoiWaferDefect) {
        return aoiWaferDefectService.updateById(aoiWaferDefect);
    }

    @PostMapping("/getAllWaferIdList")
    public List<ImageDto> getAllWaferIdList() {


        //List<ImageDto> allWaferIdList = aoiWaferDefectService.getAllWaferIdList();
        return null;
    }

    @PostMapping("/getToughbinNumberImageList")
    public List<ImageDto> getToughbinNumberImageList(@RequestBody AOIWaferDefect aoiWaferDefect) {


        List<ImageDto> allWaferIdList = aoiWaferDefectService.getToughbinNumberImageList(aoiWaferDefect.getWaferID(),aoiWaferDefect.getStepID());
        return allWaferIdList;
    }

    // 根据文件名和 defectId 获取指定页
    @PostMapping("/getTiffs")
    public ResponseEntity<?> getTiffPage(
            @RequestBody TiffPageDto dto
    ) {
        try {
            // 构建完整路径
//            Path fullPath = Paths.get("AOIFiles/Tiffs", "250027-38P-PVD#11.tif").normalize();
//            Path fullPath = Paths.get(filePath.getTiffs(), dto.getFileName()).normalize();
            Path path = Paths.get(dto.getFileName()); // 替换为你的文件夹路径
            String targetFileName = dto.getFileName();

            /*if(!StringUtils.isEmpty(dto.getUuid())){

                AOIWaferDefect aoiWaferDefect = aoiWaferDefectService.getBaseMapper().selectById(dto.getUuid());

                targetFileName = aoiWaferDefect.getTiffFileName();
            }*/
            if (!StringUtils.isEmpty(dto.getWaferId()) && StringUtils.isEmpty(dto.getFileName())) {
                QueryWrapper<AOIWaferDefect> wrapper = new QueryWrapper<>();
                wrapper.lambda().eq(AOIWaferDefect::getWaferID, dto.getWaferId());

                if(!StringUtils.isEmpty(dto.getStepId())){
                    wrapper.lambda().eq(AOIWaferDefect::getStepID, dto.getStepId());
                }

                AOIWaferDefect aoiWaferDefect = aoiWaferDefectService.getBaseMapper().selectList(wrapper).get(0);

                path = Paths.get(aoiWaferDefect.getTiffFileName());
                targetFileName = aoiWaferDefect.getTiffFileName();
            }

            if (Files.exists(path)) {
                log.info("文件找到:{} ", targetFileName);
            }

            // 用于存储解析后的结果
            List<TiffPageDto> dtos = new ArrayList<>();

            try {

                dtos.addAll(TiffUtil.parseTiff(path.toAbsolutePath(), dto.getWaferId(),dto.getStepId()));
            } catch (IOException e) {
                log.info("访问文件失败:{} ", targetFileName);

                e.printStackTrace();
            }
           /* try {

                String finalTargetFileName = targetFileName;
                Files.walkFileTree(startDir, new SimpleFileVisitor<Path>() {
                    @Override
                    public FileVisitResult visitFile(Path file, BasicFileAttributes attrs) throws IOException {
                        if (file.getFileName().toString().equals(finalTargetFileName)) {
                            log.info("文件找到:{} ", file.toAbsolutePath());
                            dtos.addAll(TiffUtil.parseTiff(file.toAbsolutePath(), dto.getWaferId()));
                            return FileVisitResult.TERMINATE; // 找到文件后终止遍历
                        }
                        return FileVisitResult.CONTINUE;
                    }

                    @Override
                    public FileVisitResult visitFileFailed(Path file, IOException exc) throws IOException {
                        log.error("访问文件失败: {}", file);
                        return FileVisitResult.CONTINUE;
                    }
                });
            } catch (IOException e) {
                e.printStackTrace();
            }*/


//            List<TiffPageDto> dtos = TiffUtil.parseTiff(fullPath);
            return ResponseEntity.ok(dtos);
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(e.getMessage());
        }
    }


}
