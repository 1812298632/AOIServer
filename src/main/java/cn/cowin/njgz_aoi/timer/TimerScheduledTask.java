package cn.cowin.njgz_aoi.timer;

import cn.cowin.njgz_aoi.configuration.FilePath;
import cn.cowin.njgz_aoi.service.AOIWaferDefectService;
import cn.cowin.njgz_aoi.service.WaferMapService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.text.SimpleDateFormat;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Date;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.Stream;

@Component
@Slf4j
public class TimerScheduledTask {

    @Autowired
    private AOIWaferDefectService aoiWaferDefectService;
    @Autowired
    private WaferMapService waferMapService;
    @Autowired
    private FilePath filePath;
    private static final String FILE_EXTENSION = ".A11";
    private static final String FILE_IGNORE = "Bare";
    private static final String FILE_EXTENSION_TIF = ".tif";

    @Value("${file.sleep}")
    private int someNumber;

    private static final DateTimeFormatter formatter = DateTimeFormatter.ofPattern("yyyyMMddHHmm");

    //@Scheduled(cron = "${schedul.fiveMinute}")
    public void timerJobWaferMap() {
        String timestamp = LocalDateTime.now().format(formatter);
        log.info("=================自动任务开始执行{}======================", timestamp);
        try {
            Path newFilePath = Paths.get(filePath.getWaferdefect());

            if (Files.isDirectory(newFilePath)) {
                log.info("自动任务 识别到文件夹：{}", newFilePath);
                //log.info("Sleep... {}", someNumber);
                //Thread.sleep(someNumber);

                Stream<Path> pathStream = Files.walk(newFilePath)
                        .filter(Files::isRegularFile)
                        .filter(path -> path.toString().endsWith(".txt") || path.toString().endsWith(".0"));

                List<Path> pathList = pathStream.collect(Collectors.toList());

                // 获取当前日期
                Date currentDate = new Date();
                // 创建 SimpleDateFormat 对象，指定日期格式
                SimpleDateFormat dateFormat = new SimpleDateFormat("yyyyMMdd");

                for (Path path : pathList) {
                    try {



                        String newPath = filePath.getTargetDefect() + "/" + dateFormat.format(currentDate);
                        // 确保目标文件夹存在
                        Path targetFolderPath = Paths.get(newPath);

                        //aoiWaferDefectService.insertDataFromFile(path.toAbsolutePath().toString(), newPath);
                        waferMapService.insertDataFromFile(path.toAbsolutePath().toString(), newPath);

                        if (!Files.exists(targetFolderPath)) {
                            Files.createDirectories(targetFolderPath);
                            log.info("目标文件夹 {} 已创建", targetFolderPath);
                        }

                        // 移动文件到目标文件夹
                        moveFile(path, targetFolderPath);


                        // 查找并移动同名的 .TIF 文件
                        Path tifFilePath = getTifFilePath(path);
                        if (tifFilePath != null && Files.exists(tifFilePath)) {
                            moveFile(tifFilePath, targetFolderPath);
                        }

                    } catch (Exception e) {
                        log.info("文件夹：{},导入失败", newFilePath);
                        log.error(e.getMessage());

                        String newPath = filePath.getFailDefect() + "/" + dateFormat.format(currentDate);
                        // 确保目标文件夹存在
                        Path targetFolderPath = Paths.get(newPath);
                        if (!Files.exists(targetFolderPath)) {
                            Files.createDirectories(targetFolderPath);
                            log.info("目标文件夹 {} 已创建", targetFolderPath);
                        }

                    }
                }
                log.info("自动任务 文件夹：{} 导入完成", newFilePath);
            }

        } catch (IOException e) {
            log.error("自动任务执行失败"+e.getMessage());
        }

        log.info("=================自动任务执行结束{}======================", timestamp);
    }



    @Scheduled(cron = "${schedul.fiveMinute}")
    public void timerJob() {
        String timestamp = LocalDateTime.now().format(formatter);
        log.info("=================自动任务开始执行{}======================", timestamp);
        try {
            Path newFilePath = Paths.get(filePath.getWaferdefect());

            if (Files.isDirectory(newFilePath)) {
                log.info("自动任务 识别到文件夹：{}", newFilePath);
                //log.info("Sleep... {}", someNumber);
                //Thread.sleep(someNumber);

                Stream<Path> pathStream = Files.walk(newFilePath)
                        .filter(Files::isRegularFile)
                        .filter(path -> path.toString().endsWith(FILE_EXTENSION))
                        .filter(path -> !path.toString().contains(FILE_IGNORE))
                        .filter(path -> !path.toString().endsWith(".A11.A11"));




                List<Path> pathList = pathStream.collect(Collectors.toList());

                // 获取当前日期
                Date currentDate = new Date();
                // 创建 SimpleDateFormat 对象，指定日期格式
                SimpleDateFormat dateFormat = new SimpleDateFormat("yyyyMMdd");

                int i = 1;
                for (Path path : pathList) {
                    try {
                        log.info("当前第"+i+"次");
                        //log.info("Sleep... {}", someNumber);
                        //Thread.sleep(someNumber);


                        // 格式化日期
                        //String formattedDate = dateFormat.format(currentDate);

                        String newPath = filePath.getTargetDefect() + "/" + dateFormat.format(currentDate);
                        // 确保目标文件夹存在
                        Path targetFolderPath = Paths.get(newPath);

                        aoiWaferDefectService.insertDataFromFile(path.toAbsolutePath().toString(), newPath);


                        if (!Files.exists(targetFolderPath)) {
                            Files.createDirectories(targetFolderPath);
                            log.info("目标文件夹 {} 已创建", targetFolderPath);
                        }


                        // 移动文件到目标文件夹
                        moveFile(path, targetFolderPath);


                        // 查找并移动同名的 .TIF 文件
                        Path tifFilePath = getTifFilePath(path);
                        if (tifFilePath != null && Files.exists(tifFilePath)) {
                            moveFile(tifFilePath, targetFolderPath);
                        }

                    } catch (Exception e) {
                        log.info("文件夹：{},导入失败", newFilePath);
                        log.error(e.getMessage());

                        String newPath = filePath.getFailDefect() + "/" + dateFormat.format(currentDate);
                        // 确保目标文件夹存在
                        Path targetFolderPath = Paths.get(newPath);
                        if (!Files.exists(targetFolderPath)) {
                            Files.createDirectories(targetFolderPath);
                            log.info("目标文件夹 {} 已创建", targetFolderPath);
                        }
                        // 移动文件到目标文件夹
                        moveFile(path, targetFolderPath);


                        Path tifFilePath = getTifFilePath(path);
                        if (tifFilePath != null && Files.exists(tifFilePath)) {
                            moveFile(tifFilePath, targetFolderPath);
                        }
                    }finally {
                        i++;
                    }
                }
                log.info("自动任务 文件夹：{} 导入完成", newFilePath);


                List<Path> failList = Files.walk(newFilePath)
                        .filter(Files::isRegularFile)
                        .filter(path -> !path.toString().contains(FILE_IGNORE))
                        .filter(path -> path.toString().endsWith(".A11.A11")).collect(Collectors.toList());


                for (Path path : failList) {
                    log.info("开始移动.A11.A11");

                    String newPath = filePath.getFailDefect() + "/" + dateFormat.format(currentDate);
                    // 确保目标文件夹存在
                    Path targetFolderPath = Paths.get(newPath);
                    if (!Files.exists(targetFolderPath)) {
                        Files.createDirectories(targetFolderPath);
                        log.info("目标文件夹 {} 已创建", targetFolderPath);
                    }
                    // 移动文件到目标文件夹
                    moveFile(path, targetFolderPath);

                    log.info(".A11.A11文件直接移动到失败文件夹{}", path);

                    Path tifFilePath = getTifFilePath(path);
                    if (tifFilePath != null && Files.exists(tifFilePath)) {
                        moveFile(tifFilePath, targetFolderPath);
                    }
                }


               /* Files.walk(newFilePath)
                        .filter(Files::isRegularFile)
                        .filter(path -> path.toString().endsWith(FILE_EXTENSION))
                        .forEach(path -> {
                            try {
                                log.info("Sleep... {}", someNumber);
                                Thread.sleep(someNumber);

                                // 获取当前日期
                                Date currentDate = new Date();
                                // 创建 SimpleDateFormat 对象，指定日期格式
                                SimpleDateFormat dateFormat = new SimpleDateFormat("yyyyMMdd");
                                // 格式化日期
                                //String formattedDate = dateFormat.format(currentDate);

                                String newPath = filePath.getTargetDefect() + "/" + dateFormat.format(currentDate);
                                // 确保目标文件夹存在
                                Path targetFolderPath = Paths.get(newPath);

                                aoiWaferDefectService.insertDataFromFile(path.toAbsolutePath().toString(), newPath);


                                if (!Files.exists(targetFolderPath)) {
                                    Files.createDirectories(targetFolderPath);
                                    log.info("目标文件夹 {} 已创建", targetFolderPath);
                                }

                                // 移动文件到目标文件夹
                                moveFile(path, targetFolderPath);


                                // 查找并移动同名的 .TIF 文件
                                Path tifFilePath = getTifFilePath(path);
                                if (tifFilePath != null && Files.exists(tifFilePath)) {
                                    moveFile(tifFilePath, targetFolderPath);
                                }

                            } catch (IOException | InterruptedException e) {
                                log.info("文件夹：{},导入失败", newFilePath);
                                log.error(e.getMessage());
                                //e.printStackTrace();
                            }
                        });*/

            }

        } catch (IOException e) {
            log.error("自动任务执行失败"+e.getMessage());
        }

        log.info("=================自动任务执行结束{}======================", timestamp);
    }

    private Path getTifFilePath(Path a11FilePath) {
        String a11FileName = a11FilePath.getFileName().toString();
        String tifFileName = a11FileName.replace(FILE_EXTENSION, FILE_EXTENSION_TIF);
        return a11FilePath.getParent().resolve(tifFileName);
    }

    private void moveFile(Path sourcePath, Path targetFolderPath) throws IOException {
        Path targetPath = targetFolderPath.resolve(sourcePath.getFileName());
        // 检查目标文件是否已经存在
        if (Files.exists(targetPath)) {
            // 如果存在，对原文件进行重命名
            targetPath = renameExistingFile(targetPath);
        }
        Files.move(sourcePath, targetPath, StandardCopyOption.REPLACE_EXISTING);
        log.info("文件 {} 已移动到 {}", sourcePath, targetPath);
    }

    private Path renameExistingFile(Path existingPath) throws IOException {
        String fileName = existingPath.getFileName().toString();
        String baseName = getBaseName(fileName);
        String extension = getExtension(fileName);
        // 获取当前时间并格式化
        String timestamp = LocalDateTime.now().format(formatter);
        // 生成新的文件名，格式为：原文件名+时间戳+扩展名
        String newFileName = baseName + timestamp+"_bak" + (extension.isEmpty() ? "" : "." + extension);
        return existingPath.getParent().resolve(newFileName);
    }

    private String getBaseName(String fileName) {
        int dotIndex = fileName.lastIndexOf('.');
        return dotIndex == -1 ? fileName : fileName.substring(0, dotIndex);
    }

    private String getExtension(String fileName) {
        int dotIndex = fileName.lastIndexOf('.');
        return dotIndex == -1 ? "" : fileName.substring(dotIndex + 1);
    }
}
