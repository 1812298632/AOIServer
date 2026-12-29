package cn.cowin.njgz_aoi.service.Impl.newddl;

import java.sql.*;
import java.util.*;

//对比表结构 并生成DDL 包含主键、索引、外键，仅控制台输出DDL，不执行，兼容JDK1.8
public class GZSC {

    // ========== 配置：不需要同步的表名，全部大写，多个逗号分隔 ==========
    private static final Set<String> SKIP_TABLE_SET = new HashSet<>(Arrays.asList(
            "TESTB",
            "testb"
            //在这里继续加你不想同步的表名（Oracle表名大写）
    ));
    private static final Set<String> ignoredTables = new HashSet<>(Arrays.asList(
            "testb",
            "TESTB",
            "AOIWAFERDEFECT",
            "AOIWAFERDEFECTANALYSIS",
            "AOIWAFERDEFECTLIST",
            "MACHINEHISTORY"

            //在这里继续加你不想同步的表名（Oracle表名大写）
    ));

    // 数据库连接配置类
    static class DbConfig {
        String name;           // 数据库名称
        String url;            // 连接URL
        String user;           // 用户名
        String password;       // 密码
        String schema;         // 架构
        public DbConfig(String name, String url, String user, String password, String schema) {
            this.name = name;
            this.url = url;
            this.user = user;
            this.password = password;
            this.schema = schema;
        }
    }
    // 列结构信息类
    static class ColumnInfo {
        String name;
        String type;
        public ColumnInfo(String name, String type) {
            this.name = name;
            this.type = type;
        }
    }
    //主键信息
    static class PrimaryKeyInfo {
        String constraintName;
        List<String> columns = new ArrayList<>();
    }
    //索引信息
    static class IndexInfo {
        String indexName;
        boolean isUnique;
        List<String> columns = new ArrayList<>();
        //是否是主键自动生成的索引，该类索引不要重复create index
        boolean associatedWithPk;
    }
    //外键约束
    static class ForeignKeyInfo {
        String fkName;
        List<String> localColumns = new ArrayList<>();
        String refTable;
        List<String> refColumns = new ArrayList<>();
    }
    // 表结构信息类
    static class TableStructure {
        String name;
        Map<String, ColumnInfo> columns = new HashMap<>();
        PrimaryKeyInfo primaryKey;
        Map<String, IndexInfo> indexMap = new HashMap<>();
        Map<String, ForeignKeyInfo> fkMap = new HashMap<>();
        public TableStructure(String name) {
            this.name = name;
        }
        public void addColumn(String name, String type) {
            columns.put(name.toUpperCase(), new ColumnInfo(name, type));
        }
        public Set<String> getColumnNames() {
            return columns.keySet();
        }
        public ColumnInfo getColumn(String name) {
            return columns.get(name.toUpperCase());
        }
    }
    // 数据库驱动类
    private String driverClass;
    // 两个数据库的配置
    private DbConfig sourceDb;  // 源数据库
    private DbConfig targetDb;  // 目标数据库
    // 存储两个数据库的表结构信息
    private Map<String, TableStructure> sourceStructures = new HashMap<>();
    private Map<String, TableStructure> targetStructures = new HashMap<>();
    public GZSC(String driverClass, DbConfig sourceDb, DbConfig targetDb) {
        this.driverClass = driverClass;
        this.sourceDb = sourceDb;
        this.targetDb = targetDb;
    }
    // 初始化数据库驱动
    public void initDriver() throws ClassNotFoundException {
        Class.forName(driverClass);
    }
    // 从数据库加载表结构
    public void loadTableStructures() throws SQLException {
        System.out.println("正在读取 " + sourceDb.name + " 的表结构...");
        sourceStructures = getTableStructures(sourceDb);
        System.out.println("正在读取 " + targetDb.name + " 的表结构...");
        targetStructures = getTableStructures(targetDb);
    }
    // 获取指定数据库的所有表结构（列、主键、索引、外键）
    private Map<String, TableStructure> getTableStructures(DbConfig dbConfig)
            throws SQLException {
        Map<String, TableStructure> structures = new HashMap<>();
        try (Connection conn = DriverManager.getConnection(dbConfig.url, dbConfig.user, dbConfig.password)) {
            DatabaseMetaData metaData = conn.getMetaData();
            String uppercaseSchema = dbConfig.schema.toUpperCase();
            try (ResultSet tables = metaData.getTables(
                    null, uppercaseSchema, "%", new String[]{"TABLE"})) {
                while (tables.next()) {
                    String tableName = tables.getString("TABLE_NAME");
                    if (ignoredTables.contains(tableName)) {
                        System.out.println("跳过忽略表: " + uppercaseSchema + "." + tableName);
                        continue;
                    }
                    System.out.println("读取表: " + uppercaseSchema + "." + tableName);
                    TableStructure table = new TableStructure(tableName);
                    //读取列信息
                    try (ResultSet columns = metaData.getColumns(
                            null, uppercaseSchema, tableName, "%")) {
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
                    //读取主键
                    PrimaryKeyInfo pkInfo = new PrimaryKeyInfo();
                    try (ResultSet pkRs = metaData.getPrimaryKeys(null, uppercaseSchema, tableName)) {
                        while (pkRs.next()) {
                            pkInfo.constraintName = pkRs.getString("PK_NAME");
                            String col = pkRs.getString("COLUMN_NAME");
                            pkInfo.columns.add(col.toUpperCase());
                        }
                    }
                    if (!pkInfo.columns.isEmpty()) {
                        table.primaryKey = pkInfo;
                    }
                    //读取索引
                    try (ResultSet idxRs = metaData.getIndexInfo(null, uppercaseSchema, tableName, false, false)) {
                        Map<String, IndexInfo> tmpIdxMap = new HashMap<>();
                        while (idxRs.next()) {
                            String idxName = idxRs.getString("INDEX_NAME");
                            if (idxName == null) continue;
                            boolean nonUnique = idxRs.getBoolean("NON_UNIQUE");
                            String colName = idxRs.getString("COLUMN_NAME");
                            if (colName == null) continue;
                            final String idxKey = idxName.toUpperCase();
                            if (!tmpIdxMap.containsKey(idxKey)) {
                                IndexInfo ii = new IndexInfo();
                                ii.indexName = idxName;
                                ii.isUnique = !nonUnique;
                                tmpIdxMap.put(idxKey, ii);
                            }
                            IndexInfo idx = tmpIdxMap.get(idxKey);
                            idx.columns.add(colName.toUpperCase());
                        }
                        //标记主键自带索引
                        if (table.primaryKey != null) {
                            Set<String> pkColSet = new HashSet<>(table.primaryKey.columns);
                            for (IndexInfo ii : tmpIdxMap.values()) {
                                Set<String> idxColSet = new HashSet<>(ii.columns);
                                if (ii.isUnique && pkColSet.equals(idxColSet)) {
                                    ii.associatedWithPk = true;
                                }
                            }
                        }
                        table.indexMap.putAll(tmpIdxMap);
                    }
                    //读取外键约束
                    try (ResultSet fkRs = metaData.getImportedKeys(null, uppercaseSchema, tableName)) {
                        Map<String, ForeignKeyInfo> tmpFkMap = new HashMap<>();
                        while (fkRs.next()) {
                            String fkName = fkRs.getString("FK_NAME");
                            if (fkName == null) continue;
                            String localCol = fkRs.getString("FKCOLUMN_NAME");
                            String refTab = fkRs.getString("PKTABLE_NAME");
                            String refCol = fkRs.getString("PKCOLUMN_NAME");
                            final String fkKey = fkName.toUpperCase();
                            if (!tmpFkMap.containsKey(fkKey)) {
                                ForeignKeyInfo f = new ForeignKeyInfo();
                                f.fkName = fkName;
                                f.refTable = refTab;
                                tmpFkMap.put(fkKey, f);
                            }
                            ForeignKeyInfo fk = tmpFkMap.get(fkKey);
                            fk.localColumns.add(localCol.toUpperCase());
                            fk.refColumns.add(refCol.toUpperCase());
                        }
                        table.fkMap.putAll(tmpFkMap);
                    }
                    structures.put(tableName.toUpperCase(), table);
                }
            }
            System.out.println(dbConfig.name + " 共读取到 " + structures.size() + " 个表");
        }
        return structures;
    }
    // 生成同步DDL语句，全部打印控制台，不执行SQL
    public void generateSyncDdl() {
        System.out.println("\n===== 生成同步DDL语句（仅输出，不会执行数据库变更） =====");
        System.out.println("源数据库: " + sourceDb.name + " (" + sourceDb.schema + ")");
        System.out.println("目标数据库: " + targetDb.name + " (" + targetDb.schema + ")");
        System.out.println("【跳过不同步的表】:" + SKIP_TABLE_SET);
        System.out.println("================================\n");
        //1 创建表
        generateCreateTableDdl();
        //2 alter add/modify列
        generateAlterTableDdl();
        //3 主键约束
        generatePkDdl();
        //4 索引
        generateIndexDdl();
        //5 外键约束
        generateFkDdl();
        System.out.println("\n===== DDL生成完成，请人工审核后在目标库执行 =====");
    }
    //生成创建表DDL
    private void generateCreateTableDdl() {
        List<String> tablesToCreate = new ArrayList<>();
        for (String tableName : sourceStructures.keySet()) {
            //黑名单跳过
            if(SKIP_TABLE_SET.contains(tableName)){
                System.out.println("--跳过建表："+tableName);
                continue;
            }
            if (!targetStructures.containsKey(tableName)) {
                tablesToCreate.add(tableName);
            }
        }
        if (!tablesToCreate.isEmpty()) {
            System.out.println("-- 1. 创建目标库中不存在的表 --");
            for (String tableName : tablesToCreate) {
                TableStructure sourceTable = sourceStructures.get(tableName);
                StringBuilder createDdl = new StringBuilder();
                createDdl.append("CREATE TABLE ").append(targetDb.schema).append(".").append(tableName).append(" (\n");
                List<ColumnInfo> columns = new ArrayList<>(sourceTable.columns.values());
                for (int i = 0; i < columns.size(); i++) {
                    ColumnInfo column = columns.get(i);
                    createDdl.append("    ").append(column.name).append(" ").append(column.type);
                    if (i < columns.size() - 1) {
                        createDdl.append(",");
                    }
                    createDdl.append("\n");
                }
                createDdl.append(");\n");
                System.out.println(createDdl.toString());
            }
        } else {
            System.out.println("-- 1. 目标库中没有需要创建的新表 --");
        }
    }
    //生成alter add列 / modify列 DDL
    private void generateAlterTableDdl() {
        System.out.println("\n-- 2. 修改现有表结构：新增列、修改列类型 --");
        for (String tableName : sourceStructures.keySet()) {
            //黑名单跳过
            if(SKIP_TABLE_SET.contains(tableName)){
                continue;
            }
            if (targetStructures.containsKey(tableName)) {
                TableStructure sourceTable = sourceStructures.get(tableName);
                TableStructure targetTable = targetStructures.get(tableName);
                boolean tableHasChanges = false;
                StringBuilder alterDdl = new StringBuilder();
                for (String columnName : sourceTable.getColumnNames()) {
                    if (!targetTable.getColumnNames().contains(columnName)) {
                        if (!tableHasChanges) {
                            alterDdl.append("ALTER TABLE ").append(targetDb.schema).append(".").append(tableName).append("\n");
                            tableHasChanges = true;
                        }
                        ColumnInfo sourceColumn = sourceTable.getColumn(columnName);
                        alterDdl.append("    ADD ").append(sourceColumn.name).append(" ").append(sourceColumn.type).append("\n");
                    }
                }
                for (String columnName : sourceTable.getColumnNames()) {
                    if (targetTable.getColumnNames().contains(columnName)) {
                        ColumnInfo sourceColumn = sourceTable.getColumn(columnName);
                        ColumnInfo targetColumn = targetTable.getColumn(columnName);
                        if (!sourceColumn.type.equalsIgnoreCase(targetColumn.type)) {
                            if (!tableHasChanges) {
                                alterDdl.append("ALTER TABLE ").append(targetDb.schema).append(".").append(tableName).append("\n");
                                tableHasChanges = true;
                            }
                            alterDdl.append("    MODIFY ").append(sourceColumn.name).append(" ").append(sourceColumn.type).append("\n");
                        }
                    }
                }
                if (tableHasChanges) {
                    String ddl = alterDdl.toString().trim() + ";\n";
                    System.out.println(ddl);
                }
            }
        }
    }
    //生成主键DDL
    private void generatePkDdl() {
        System.out.println("\n--3. 主键约束DDL --");
        for (String tableName : sourceStructures.keySet()) {
            //黑名单跳过
            if(SKIP_TABLE_SET.contains(tableName)){
                continue;
            }
            TableStructure sourceTable = sourceStructures.get(tableName);
            if (sourceTable.primaryKey == null) {
                continue;
            }
            if (!targetStructures.containsKey(tableName)) {
                continue;
            }
            TableStructure targetTable = targetStructures.get(tableName);
            String fullTableName = targetDb.schema + "." + tableName;
            PrimaryKeyInfo srcPk = sourceTable.primaryKey;
            PrimaryKeyInfo tarPk = targetTable.primaryKey;
            String colStr = String.join(",", srcPk.columns);
            if (tarPk == null) {
                System.out.printf("ALTER TABLE %s ADD CONSTRAINT %s PRIMARY KEY (%s);%n",
                        fullTableName, srcPk.constraintName, colStr);
            } else {
                Set<String> srcPkSet = new HashSet<>(srcPk.columns);
                Set<String> tarPkSet = new HashSet<>(tarPk.columns);
                if (!srcPkSet.equals(tarPkSet)) {
                    System.out.printf("ALTER TABLE %s DROP CONSTRAINT %s;%n", fullTableName, tarPk.constraintName);
                    System.out.printf("ALTER TABLE %s ADD CONSTRAINT %s PRIMARY KEY (%s);%n",
                            fullTableName, srcPk.constraintName, colStr);
                }
            }
        }
    }
    //生成索引DDL
    private void generateIndexDdl() {
        System.out.println("\n--4. 索引DDL（仅源存在目标缺失；主键自带索引跳过）--");
        for (String tableName : sourceStructures.keySet()) {
            //黑名单跳过
            if(SKIP_TABLE_SET.contains(tableName)){
                continue;
            }
            if (!targetStructures.containsKey(tableName)) continue;
            TableStructure sourceTable = sourceStructures.get(tableName);
            TableStructure targetTable = targetStructures.get(tableName);
            String fullTableName = targetDb.schema + "." + tableName;
            for (IndexInfo srcIdx : sourceTable.indexMap.values()) {
                if (srcIdx.associatedWithPk) continue;
                String idxKey = srcIdx.indexName.toUpperCase();
                if (targetTable.indexMap.containsKey(idxKey)) continue;
                String colStr = String.join(",", srcIdx.columns);
                String unique = srcIdx.isUnique ? "UNIQUE " : "";
                System.out.printf("CREATE %sINDEX %s ON %s (%s);%n", unique, srcIdx.indexName, fullTableName, colStr);
            }
            //目标多出索引只输出提示，不生成drop
            for (IndexInfo tarIdx : targetTable.indexMap.values()) {
                if (!sourceTable.indexMap.containsKey(tarIdx.indexName.toUpperCase())) {
                    System.out.printf("-- NOTICE:目标表%s存在源库没有的索引 %s，请人工确认是否删除%n", fullTableName, tarIdx.indexName);
                }
            }
        }
    }
    //生成外键DDL
    private void generateFkDdl() {
        System.out.println("\n--5. 外键约束DDL --");
        for (String tableName : sourceStructures.keySet()) {
            //黑名单跳过
            if(SKIP_TABLE_SET.contains(tableName)){
                continue;
            }
            if (!targetStructures.containsKey(tableName)) continue;
            TableStructure sourceTable = sourceStructures.get(tableName);
            TableStructure targetTable = targetStructures.get(tableName);
            String fullTableName = targetDb.schema + "." + tableName;
            for (ForeignKeyInfo srcFk : sourceTable.fkMap.values()) {
                String fkKey = srcFk.fkName.toUpperCase();
                String localCols = String.join(",", srcFk.localColumns);
                String refCols = String.join(",", srcFk.refColumns);
                if (!targetTable.fkMap.containsKey(fkKey)) {
                    System.out.printf("ALTER TABLE %s ADD CONSTRAINT %s FOREIGN KEY (%s) REFERENCES %s(%s);%n",
                            fullTableName, srcFk.fkName, localCols, srcFk.refTable, refCols);
                } else {
                    ForeignKeyInfo tarFk = targetTable.fkMap.get(fkKey);
                    if (!tarFk.localColumns.equals(srcFk.localColumns)
                            || !tarFk.refTable.equalsIgnoreCase(srcFk.refTable)
                            || !tarFk.refColumns.equals(srcFk.refColumns)) {
                        System.out.printf("ALTER TABLE %s DROP CONSTRAINT %s;%n", fullTableName, tarFk.fkName);
                        System.out.printf("ALTER TABLE %s ADD CONSTRAINT %s FOREIGN KEY (%s) REFERENCES %s(%s);%n",
                                fullTableName, srcFk.fkName, localCols, srcFk.refTable, refCols);
                    }
                }
            }
            //目标多出外键只输出提示
            for (ForeignKeyInfo tarFk : targetTable.fkMap.values()) {
                if (!sourceTable.fkMap.containsKey(tarFk.fkName.toUpperCase())) {
                    System.out.printf("-- NOTICE:目标表%s存在源库没有的外键 %s，请人工确认是否删除%n", fullTableName, tarFk.fkName);
                }
            }
        }
    }
    public static void main(String[] args) {
        // Oracle驱动
        String driverClass = "oracle.jdbc.OracleDriver";
        //源库
        DbConfig sourceConfig = new DbConfig(
                "njgz_mes",
                "jdbc:oracle:thin:@10.168.1.216:1521:orcl",
                "njgz_mes",
                "mes#1234",
                "NJGZ_MES"
        );
        //目标库，按需修改连接信息
        DbConfig targetConfig = new DbConfig(
                "mes",
                "jdbc:oracle:thin:@172.18.11.200:1521/orclpdb",
                "mes",
                "7sK$pR9!qL2&O",
                "MES"
        );
        GZSC syncGenerator = new GZSC(
                driverClass, sourceConfig, targetConfig);
        try {
            System.out.println("初始化数据库驱动...");
            syncGenerator.initDriver();
            System.out.println("连接数据库并加载表结构...");
            syncGenerator.loadTableStructures();
            System.out.println("开始生成同步DDL语句...");
            syncGenerator.generateSyncDdl();
        } catch (ClassNotFoundException e) {
            System.err.println("找不到Oracle数据库驱动类: " + e.getMessage());
            System.err.println("请确保已添加Oracle JDBC驱动到项目依赖中");
        } catch (SQLException e) {
            System.err.println("数据库操作错误: " + e.getMessage());
            e.printStackTrace();
        }
    }
}