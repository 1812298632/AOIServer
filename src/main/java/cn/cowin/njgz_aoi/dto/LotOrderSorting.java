package cn.cowin.njgz_aoi.dto;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;

public class LotOrderSorting {

    public static void main(String[] args) {
        List<LotOrder> lotOrders = generateLotOrders(30);

        System.out.println("排序前:");
        printLotOrders(lotOrders);

        sortLotOrders(lotOrders);

        System.out.println("\n排序后:");
        printLotOrders(lotOrders);
    }

    private static List<LotOrder> generateLotOrders(int count) {
        List<LotOrder> list = new ArrayList<>();
        String[] order1Values = {"A1", "A2", "A3", "A4"};

        for (int i = 1; i <= count; i++) {
            LotOrder lotOrder = new LotOrder();
            lotOrder.setLotName("Lot" + i);
            lotOrder.setOrder1(order1Values[ThreadLocalRandom.current().nextInt(0, 4)]);
            lotOrder.setOrder2(ThreadLocalRandom.current().nextInt(1, 11));
            lotOrder.setOrder3(ThreadLocalRandom.current().nextInt(1, 11));
            list.add(lotOrder);
        }
        return list;
    }

    private static void sortLotOrders(List<LotOrder> list) {
        // 在静态方法内部创建映射
        Map<String, Integer> order1Rank = new HashMap<>();
        order1Rank.put("A1", 4);
        order1Rank.put("A2", 2);
        order1Rank.put("A3", 3);
        order1Rank.put("A4", 1);


     /*   Collections.sort(list, Comparator
                .comparingInt(lot -> order1Rank.get(lot.getOrder1()))
                .thenComparingInt(LotOrder::getOrder2)
                .thenComparingInt(LotOrder::getOrder3));

*/
    /*    Collections.sort(list, Comparator.comparingInt(lot -> order1Rank.getOrDefault(lot.getOrder1(), 0))
                .thenComparingInt(LotOrder::getOrder2));*/

        Collections.sort(list, Comparator.<LotOrder>comparingInt(lot -> order1Rank.getOrDefault(lot.getOrder1(), 0))
                .thenComparingInt(LotOrder::getOrder2));
        // 明确指定比较器的类型参数
        Collections.sort(list, Comparator.<LotOrder, Integer>comparing(
                lot -> order1Rank.get(lot.getOrder1()))
                .thenComparingInt(LotOrder::getOrder2)
                .thenComparingInt(LotOrder::getOrder3));

    }

    private static void printLotOrders(List<LotOrder> list) {
        for (LotOrder lotOrder : list) {
            System.out.printf("LotName: %-5s, Order1: %-2s, Order2: %d, Order3: %d%n",
                    lotOrder.getLotName(), lotOrder.getOrder1(),
                    lotOrder.getOrder2(), lotOrder.getOrder3());
        }
    }
}

class LotOrder {
    private String LotName;
    private String order1;
    private int order2;
    private int order3;

    public String getLotName() { return LotName; }
    public void setLotName(String lotName) { LotName = lotName; }
    public String getOrder1() { return order1; }
    public void setOrder1(String order1) { this.order1 = order1; }
    public int getOrder2() { return order2; }
    public void setOrder2(int order2) { this.order2 = order2; }
    public int getOrder3() { return order3; }
    public void setOrder3(int order3) { this.order3 = order3; }
}