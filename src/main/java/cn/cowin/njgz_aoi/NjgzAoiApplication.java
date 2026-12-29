package cn.cowin.njgz_aoi;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@MapperScan("cn.cowin.njgz_aoi.mapper")
@EnableScheduling
public class NjgzAoiApplication {

    public static void main(String[] args) {
        SpringApplication.run(NjgzAoiApplication.class, args);
    }

}
