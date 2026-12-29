package cn.cowin.njgz_aoi.dto;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

public class DynamicSortingExample {

    // 定义order1的自定义排序规则
    private static final Map<String, Integer> ORDER1_RANK = new HashMap<>();
    static {
        ORDER1_RANK.put("A1", 1);
        ORDER1_RANK.put("A2", 2);
        ORDER1_RANK.put("A3", 3);
        ORDER1_RANK.put("A4", 4);
    }

    public static void main(String[] args) {
        // 生成30个测试对象
        List<LotOrder> lotOrders = generateTestData(30);

        // 第一次排序：按order1(A1→A4) -> order2 -> order3
        System.out.println("第一次排序（order1(A1→A4) -> order2 -> order3）:");
        sortAndPrint(lotOrders, "order1", "order2", "order3");

        // 第二次排序：按order2 -> order3 -> order1(A1→A4)
        System.out.println("\n第二次排序（order2 -> order3 -> order1(A1→A4)）:");
        sortAndPrint(lotOrders, "order2", "order3", "order1");

        // 第三次排序：按order3 -> order1(A1→A4)
        System.out.println("\n第三次排序（order3 -> order1(A1→A4)）:");
        sortAndPrint(lotOrders, "order3", "order1");

        String[] sortFields = {"order1", "order2", "order3"};

        sortAndPrint(lotOrders, sortFields);
    }

    // 生成测试数据
    private static List<LotOrder> generateTestData(int count) {
        List<LotOrder> list = new ArrayList<>();
        Random random = new Random();
        String[] order1Values = {"A1", "A2", "A3", "A4"};

        for (int i = 1; i <= count; i++) {
            LotOrder item = new LotOrder();
            item.setLotName("Lot" + i);
            item.setOrder1(order1Values[random.nextInt(4)]); // 随机A1-A4
            item.setOrder2(random.nextInt(10) + 1); // 1-10
            item.setOrder3(random.nextInt(10) + 1); // 1-10
            list.add(item);
        }

        return list;
    }

    // 动态排序并打印结果
    private static void sortAndPrint(List<LotOrder> list, String... sortFields) {
        // 复制原始列表，避免修改原始数据
        List<LotOrder> sortedList = new ArrayList<>(list);

        // 动态创建比较器
        Comparator<LotOrder> comparator = createDynamicComparator(sortFields);

        // 应用排序
        sortedList.sort(comparator);

        // 打印排序结果
        printLotOrders(sortedList);
    }

    // 动态创建比较器
    private static Comparator<LotOrder> createDynamicComparator(String[] sortFields) {
        // 字段名到比较器的映射
        Map<String, Comparator<LotOrder>> fieldComparators = new HashMap<>();

        // order1使用自定义排序
        fieldComparators.put("order1", Comparator.comparing(
                LotOrder::getOrder1,
                (o1, o2) -> {
                    // 处理null值和未知值
                    if (o1 == null && o2 == null) return 0;
                    if (o1 == null) return 1;
                    if (o2 == null) return -1;

                    // 使用预定义的排序规则
                    Integer rank1 = ORDER1_RANK.getOrDefault(o1, Integer.MAX_VALUE);
                    Integer rank2 = ORDER1_RANK.getOrDefault(o2, Integer.MAX_VALUE);
                    return rank1.compareTo(rank2);
                }
        ));

        // order2和order3使用数值排序
        fieldComparators.put("order2", Comparator.comparingInt(LotOrder::getOrder2));
        fieldComparators.put("order3", Comparator.comparingInt(LotOrder::getOrder3));

        // 初始比较器
        Comparator<LotOrder> comparator = Comparator.comparingInt(o -> 0);

        // 按指定字段顺序组合比较器
        for (String field : sortFields) {
            Comparator<LotOrder> fieldComparator = fieldComparators.get(field);
            if (fieldComparator == null) {
                throw new IllegalArgumentException("未知排序字段: " + field);
            }
            comparator = comparator.thenComparing(fieldComparator);
        }

        return comparator;
    }

    // 打印LotOrder列表
    private static void printLotOrders(List<LotOrder> list) {
        list.forEach(item -> {
            System.out.printf("LotName: %-5s, Order1: %-2s, Order2: %d, Order3: %d%n",
                    item.getLotName(), item.getOrder1(), item.getOrder2(), item.getOrder3());
        });
    }
}

/*
class LotOrder {
    private String LotName;
    private String order1;  // 修改为String类型
    private int order2;
    private int order3;

    // Getters and setters
    public String getLotName() { return LotName; }
    public void setLotName(String lotName) { LotName = lotName; }
    public String getOrder1() { return order1; }
    public void setOrder1(String order1) { this.order1 = order1; }
    public int getOrder2() { return order2; }
    public void setOrder2(int order2) { this.order2 = order2; }
    public int getOrder3() { return order3; }
    public void setOrder3(int order3) { this.order3 = order3; }
}
*/

