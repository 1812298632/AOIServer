package cn.cowin.njgz_aoi.dto;


import java.util.Arrays;
import java.util.List;

public class StringToListParser {
    public static void main(String[] args) {
        String input = "4399 -18652.624000 -15481.544556 5239.349121 2532.231445 -1 -1 0.250000 0.750000 0.187500 0.750000 0 1 1 0 1 0 0";

        // 直接分割字符串并转为List
        List<String> result = parseStringToList(input);

        // 输出结果
        System.out.println("解析结果:");
        System.out.println(result);
    }

    /**
     * 将空格分隔的字符串解析为List<String>
     */
    public static List<String> parseStringToList(String input) {
        if (input == null || input.isEmpty()) {
            return Arrays.asList(); // 空列表
        }
        return Arrays.asList(input.split("\\s+"));
    }
}
