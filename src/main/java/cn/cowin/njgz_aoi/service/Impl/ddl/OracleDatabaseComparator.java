package cn.cowin.njgz_aoi.service.Impl.ddl;
import java.sql.*;
import java.util.*;


//对比表结构 并输出差异的字段和表
public class OracleDatabaseComparator {
    // 数据库连接配置类，便于统一管理和修改
    static class DbConfig {
        String name;           // 数据库名称（如njgz_mes、gzmes_uat）
        String url;            // 连接URL
        String user;           // 用户名
        String password;       // 密码
        String schema;         // 要读取的架构

        public DbConfig(String name, String url, String user, String password, String schema) {
            this.name = name;
            this.url = url;
            this.user = user;
            this.password = password;
            this.schema = schema;
        }
    }

    // 数据库驱动类
    private String driverClass;
    // 两个数据库的配置
    private DbConfig dbConfig1;  // njgz_mes
    private DbConfig dbConfig2;  // gzmes_uat

    // 存储两个数据库的表结构信息
    private Map<String, TableStructure> db1Structures = new HashMap<>();
    private Map<String, TableStructure> db2Structures = new HashMap<>();

    public OracleDatabaseComparator(String driverClass, DbConfig dbConfig1, DbConfig dbConfig2) {
        this.driverClass = driverClass;
        this.dbConfig1 = dbConfig1;
        this.dbConfig2 = dbConfig2;
    }

    // 初始化数据库驱动
    public void initDriver() throws ClassNotFoundException {
        Class.forName(driverClass);
    }

    // 从数据库加载表结构
    public void loadTableStructures() throws SQLException {
        System.out.println("正在读取 " + dbConfig1.name + " 的表结构...");
        db1Structures = getTableStructures(dbConfig1);

        System.out.println("正在读取 " + dbConfig2.name + " 的表结构...");
        db2Structures = getTableStructures(dbConfig2);
    }

    // 获取指定数据库的所有表结构
    private Map<String, TableStructure> getTableStructures(DbConfig dbConfig)
            throws SQLException {
        Map<String, TableStructure> structures = new HashMap<>();

        try (Connection conn = DriverManager.getConnection(dbConfig.url, dbConfig.user, dbConfig.password)) {
            // 获取数据库元数据
            DatabaseMetaData metaData = conn.getMetaData();

            // 获取指定架构下的所有表，Oracle的schema名称通常是大写的
            String uppercaseSchema = dbConfig.schema.toUpperCase();
            try (ResultSet tables = metaData.getTables(
                    null,                // 目录名称，Oracle中通常为null
                    uppercaseSchema,     // 架构名称
                    "%",                 // 表名称模式
                    new String[]{"TABLE"})) {  // 只获取表

                while (tables.next()) {
                    String tableName = tables.getString("TABLE_NAME");
                    TableStructure table = new TableStructure(tableName);

                    // 获取表的所有列
                    try (ResultSet columns = metaData.getColumns(
                            null,
                            uppercaseSchema,
                            tableName,
                            "%")) {

                        while (columns.next()) {
                            String columnName = columns.getString("COLUMN_NAME");
                            String columnType = columns.getString("TYPE_NAME");
                            int dataSize = columns.getInt("COLUMN_SIZE");
                            int decimalDigits = columns.getInt("DECIMAL_DIGITS");

                            // 构建完整的类型描述
                            StringBuilder fullType = new StringBuilder(columnType);
                            if (decimalDigits > 0) {
                                fullType.append("(").append(dataSize).append(",").append(decimalDigits).append(")");
                            } else if (dataSize > 0 &&
                                    !"DATE".equals(columnType) &&
                                    !"TIMESTAMP".equals(columnType) &&
                                    !"CLOB".equals(columnType) &&
                                    !"BLOB".equals(columnType)) {
                                fullType.append("(").append(dataSize).append(")");
                            }

                            table.addColumn(columnName, fullType.toString());
                        }
                    }

                    structures.put(tableName.toUpperCase(), table);
                }
            }

            System.out.println(dbConfig.name + " 共读取到 " + structures.size() + " 个表");
        }

        return structures;
    }

    // 比较两个数据库的表结构
    public void compare() {
        Set<String> allTableNames = new HashSet<>(db1Structures.keySet());
        allTableNames.addAll(db2Structures.keySet());

        System.out.println("\n===== 数据库表结构对比结果 =====");
        System.out.println("数据库1: " + dbConfig1.name + " (" + dbConfig1.schema + ")");
        System.out.println("数据库2: " + dbConfig2.name + " (" + dbConfig2.schema + ")");
        System.out.println("================================\n");

        // 先收集并展示所有缺失的表
        List<String> onlyInDb1 = new ArrayList<>();
        List<String> onlyInDb2 = new ArrayList<>();

        for (String tableName : allTableNames) {
            if (!db2Structures.containsKey(tableName)) {
                onlyInDb1.add(tableName);
            } else if (!db1Structures.containsKey(tableName)) {
                onlyInDb2.add(tableName);
            }
        }

        // 展示数据库2中缺少的表（仅存在于数据库1）
        if (!onlyInDb1.isEmpty()) {
            System.out.println("===== " + dbConfig2.name + " 中缺少的表（仅存在于 " + dbConfig1.name + "） =====");
            for (String tableName : onlyInDb1) {
                System.out.println(" - " + tableName);
            }
            System.out.println("共 " + onlyInDb1.size() + " 个表\n");
        }

        // 展示数据库1中缺少的表（仅存在于数据库2）
        if (!onlyInDb2.isEmpty()) {
            System.out.println("===== " + dbConfig1.name + " 中缺少的表（仅存在于 " + dbConfig2.name + "） =====");
            for (String tableName : onlyInDb2) {
                System.out.println(" - " + tableName);
            }
            System.out.println("共 " + onlyInDb2.size() + " 个表\n");
        }

        // 然后比较两个数据库都存在的表的结构差异
        int differentTables = 0;
        int sameStructure = 0;

        System.out.println("===== 表结构差异对比 =====");
        for (String tableName : allTableNames) {
            // 跳过只存在于一个数据库中的表（已经展示过了）
            if (onlyInDb1.contains(tableName) || onlyInDb2.contains(tableName)) {
                continue;
            }

            TableStructure table1 = db1Structures.get(tableName);
            TableStructure table2 = db2Structures.get(tableName);

            // 比较表的列结构
            boolean hasDifference = compareTables(table1, table2, dbConfig1.name, dbConfig2.name);
            if (hasDifference) {
                differentTables++;
            } else {
                sameStructure++;
            }
        }

        // 输出统计信息
        System.out.println("\n===== 对比统计 =====");
        System.out.println("总表数: " + allTableNames.size());
        System.out.println("结构完全一致的表: " + sameStructure);
        System.out.println("结构不同的表: " + differentTables);
        System.out.println(dbConfig1.name + " 独有的表: " + onlyInDb1.size());
        System.out.println(dbConfig2.name + " 独有的表: " + onlyInDb2.size());
    }

    // 比较两个表的结构，返回是否存在差异
    private boolean compareTables(TableStructure table1, TableStructure table2, String db1Name, String db2Name) {
        String tableName = table1.getTableName();
        Set<String> allColumns = new HashSet<>(table1.getColumns().keySet());
        allColumns.addAll(table2.getColumns().keySet());

        boolean hasDifference = false;

        // 检查列差异
        for (String columnName : allColumns) {
            String type1 = table1.getColumns().get(columnName);
            String type2 = table2.getColumns().get(columnName);

            if (type1 == null) {
                if (!hasDifference) {
                    System.out.println("\n表: " + tableName + " 存在差异:");
                    hasDifference = true;
                }
                System.out.println("  - 列 " + columnName + " 仅存在于 " + db2Name + "，类型: " + type2);
            } else if (type2 == null) {
                if (!hasDifference) {
                    System.out.println("\n表: " + tableName + " 存在差异:");
                    hasDifference = true;
                }
                System.out.println("  - 列 " + columnName + " 仅存在于 " + db1Name + "，类型: " + type1);
            } else if (!type1.equalsIgnoreCase(type2)) {
                if (!hasDifference) {
                    System.out.println("\n表: " + tableName + " 存在差异:");
                    hasDifference = true;
                }
                System.out.println("  - 列 " + columnName + " 类型不同 - " +
                        db1Name + ": " + type1 + ", " +
                        db2Name + ": " + type2);
            }
        }

        return hasDifference;
    }

    // 内部类：表示表结构
    private static class TableStructure {
        private String tableName;
        private Map<String, String> columns = new HashMap<>();

        public TableStructure(String tableName) {
            this.tableName = tableName;
        }

        public String getTableName() {
            return tableName;
        }

        public void addColumn(String columnName, String type) {
            columns.put(columnName.toUpperCase(), type);
        }

        public Map<String, String> getColumns() {
            return columns;
        }
    }

    public static void main(String[] args) {
        // 数据库连接信息 - Oracle数据库
        String driverClass = "oracle.jdbc.OracleDriver";

        // 配置数据库 njgz_mes
        DbConfig njgzMesConfig = new DbConfig(
                "njgz_mes",
                "jdbc:oracle:thin:@10.168.1.212:1521:orclpdb",
                "njgz_mes",
                "mes#1234",
                "NJGZ_MES"
        );

        // 配置数据库 gzmes_uat
        DbConfig gzmesUatConfig = new DbConfig(
                "gzmes_uat",
                "jdbc:oracle:thin:@172.18.11.55:1521/orcl",
                "gzmes_uat",
                "mes#1234",
                "GZMES_UAT"
        );

        OracleDatabaseComparator comparator = new OracleDatabaseComparator(
                driverClass, njgzMesConfig, gzmesUatConfig);

        try {
            System.out.println("初始化数据库驱动...");
            comparator.initDriver();

            System.out.println("连接数据库并加载表结构...");
            comparator.loadTableStructures();

            System.out.println("开始比较表结构...");
            comparator.compare();

        } catch (ClassNotFoundException e) {
            System.err.println("找不到Oracle数据库驱动类: " + e.getMessage());
            System.err.println("请确保已添加Oracle JDBC驱动到项目依赖中");
        } catch (SQLException e) {
            System.err.println("数据库操作错误: " + e.getMessage());
            e.printStackTrace();
        }
    }
}
