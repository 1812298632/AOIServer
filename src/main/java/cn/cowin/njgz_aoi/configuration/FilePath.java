package cn.cowin.njgz_aoi.configuration;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * @author yimen
 * @version 1.0
 * @since 2025/2/17 11:47
 */
@Component
@ConfigurationProperties(prefix = "aoifiles.path")
@Data
public class FilePath {
    private String waferdefect;
    private String targetDefect;
    private String failDefect;
//    private String tiffs;
}
