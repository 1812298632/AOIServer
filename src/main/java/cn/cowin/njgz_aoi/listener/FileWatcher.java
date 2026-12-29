package cn.cowin.njgz_aoi.listener;


import cn.cowin.njgz_aoi.configuration.FilePath;
import cn.cowin.njgz_aoi.service.AOIWaferDefectService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.annotation.PostConstruct;
import java.io.IOException;
import java.nio.file.*;
import java.util.stream.Stream;

@Component
@Slf4j
public class FileWatcher {
    @Autowired
    private AOIWaferDefectService aoiWaferDefectService;
    @Autowired
    private FilePath filePath;
    private static final String FILE_EXTENSION = ".A11";

    @Value("${file.sleep}")
    private int someNumber;

   /* @PostConstruct
    public void startWatching() {
        new Thread(this::watchDirectory).start();
    }*/

    private void watchDirectory() {/*
        Path directory = Paths.get(filePath.getWaferdefect());

        try {
//            // 获取初始文件列表并处理
//            Files.list(directory)
//                    .filter(Files::isRegularFile)
//                    .filter(path -> path.toString().endsWith(FILE_EXTENSION))
//                    .forEach(path -> aoiWaferDefectService.insertDataFromFile(path.toAbsolutePath().toString()));

            // 创建 WatchService 监听目录
            WatchService watchService = FileSystems.getDefault().newWatchService();
            directory.register(watchService, StandardWatchEventKinds.ENTRY_CREATE);

            // 监听文件变化
            while (true) {
                WatchKey key = watchService.take();
                for (WatchEvent<?> event : key.pollEvents()) {
                    if (event.kind() == StandardWatchEventKinds.ENTRY_CREATE) {
                        Path newFilePath = directory.resolve((Path) event.context());

                        // 如果是文件夹，递归处理所有 .A11 文件
                        if (Files.isDirectory(newFilePath)) {
                            log.info("FileWatcher 识别到文件夹：{}",newFilePath);
                            log.info("Sleep... {}",someNumber);
                            Thread.sleep(someNumber);

                            Files.walk(newFilePath)
                                    .filter(Files::isRegularFile)
                                    .filter(path -> path.toString().endsWith(FILE_EXTENSION))
                                    .forEach(path -> {
                                        try {
                                            aoiWaferDefectService.insertDataFromFile(path.toAbsolutePath().toString());
                                        } catch (IOException e) {
                                            log.info("FileWatcher 文件夹：{},导入失败",newFilePath);
                                            e.printStackTrace();
                                        }
                                    });
                            log.info("FileWatcher 文件夹：{} 导入完成",newFilePath);
                        }
                        // 如果是文件且后缀为 .A11，直接处理
                        else if (newFilePath.toString().endsWith(FILE_EXTENSION)) {
                            log.info("FileWatcher 识别到文件：{}",newFilePath);
                            aoiWaferDefectService.insertDataFromFile(newFilePath.toAbsolutePath().toString());
                            log.info("FileWatcher 文件：{} 导入完成",newFilePath);
                        }
                    }
                }
                boolean valid = key.reset();
                if (!valid) {
                    break;
                }
            }
        } catch (IOException | InterruptedException e) {
            e.printStackTrace();
        }*/
    }


}
