package cn.cowin.njgz_aoi;

import cn.cowin.njgz_aoi.dto.TiffPageDto;
import cn.cowin.njgz_aoi.service.Impl.AOIWaferDefectServiceImpl;
import cn.cowin.njgz_aoi.utils.TiffUtil;
import org.junit.jupiter.api.Test;
import org.mybatis.spring.annotation.MapperScan;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.io.IOException;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;

@SpringBootTest
@MapperScan("cn.cowin.njgz_aoi.mapper")
class NjgzAoiApplicationTests {
    @Autowired
    AOIWaferDefectServiceImpl aoiWaferDefectService;
    /*
     解析并插入AOI
     */
    @Test
    void contextLoads() throws IOException {
        //aoiWaferDefectService.insertDataFromFirstFile();
    }
    @Test
    void contextLoads2() throws IOException {
        // 构建完整路径
        //Path fullPath = Paths.get("AOIFiles/Tiffs", "250027-38P-PVD#11.tif").normalize();
        //List<TiffPageDto> dtos = TiffUtil.parseTiff( fullPath);
    }

}
