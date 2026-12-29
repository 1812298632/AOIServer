package cn.cowin.njgz_aoi.service.Impl.ddl;




import java.sql.*;
import java.util.*;

//对比表结构 并生成DDL
public class OracleDatabaseAndIndexSyncGeneratorCowinToGZ {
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

    // 列结构信息类（新增comment字段）
    static class ColumnInfo {
        String name;
        String type;
        String comment;  // 字段注释

        public ColumnInfo(String name, String type, String comment) {
            this.name = name;
            this.type = type;
            this.comment = comment == null ? "" : comment.trim();
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) return true;
            if (o == null || getClass() != o.getClass()) return false;
            ColumnInfo that = (ColumnInfo) o;
            return Objects.equals(name, that.name) &&
                    Objects.equals(type, that.type) &&
                    Objects.equals(comment, that.comment);
        }

        @Override
        public int hashCode() {
            return Objects.hash(name, type, comment);
        }
    }

    // 索引信息类
    static class IndexInfo {
        String name;
        boolean isUnique;
        Set<String> columns;  // 索引包含的列名

        public IndexInfo(String name, boolean isUnique) {
            this.name = name;
            this.isUnique = isUnique;
            this.columns = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) return true;
            if (o == null || getClass() != o.getClass()) return false;
            IndexInfo indexInfo = (IndexInfo) o;
            return isUnique == indexInfo.isUnique &&
                    columns.equals(indexInfo.columns);
        }

        @Override
        public int hashCode() {
            return Objects.hash(isUnique, columns);
        }
    }

    // 主键信息类
    static class PrimaryKeyInfo {
        String name;
        Set<String> columns;  // 主键包含的列名

        public PrimaryKeyInfo(String name) {
            this.name = name;
            this.columns = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) return true;
            if (o == null || getClass() != o.getClass()) return false;
            PrimaryKeyInfo that = (PrimaryKeyInfo) o;
            return columns.equals(that.columns);
        }

        @Override
        public int hashCode() {
            return Objects.hash(columns);
        }
    }

    // 表结构信息类（包含列、注释、索引、主键）
    static class TableStructure {
        String name;
        Map<String, ColumnInfo> columns = new HashMap<>();  // 列名(大写) -> 列信息
        Map<String, IndexInfo> indexes = new HashMap<>();   // 索引名(大写) -> 索引信息
        PrimaryKeyInfo primaryKey;                          // 主键信息
        String tableComment;                                // 表注释

        public TableStructure(String name) {
            this.name = name;
        }

        public void addColumn(String name, String type, String comment) {
            columns.put(name.toUpperCase(), new ColumnInfo(name, type, comment));
        }

        public void addIndex(String indexName, boolean isUnique, String columnName) {
            indexName = indexName.toUpperCase();
            IndexInfo index = indexes.get(indexName);
            if (index == null) {
                index = new IndexInfo(indexName, isUnique);
                indexes.put(indexName, index);
            }
            index.columns.add(columnName);
        }

        public void setPrimaryKey(String pkName, String columnName) {
            if (primaryKey == null) {
                primaryKey = new PrimaryKeyInfo(pkName);
            }
            primaryKey.columns.add(columnName);
        }

        public Set<String> getColumnNames() {
            return columns.keySet();
        }

        public ColumnInfo getColumn(String name) {
            return columns.get(name.toUpperCase());
        }

        public void setTableComment(String comment) {
            this.tableComment = comment == null ? "" : comment.trim();
        }
    }

    // 数据库驱动类
    private String driverClass;
    // 两个数据库的配置
    private DbConfig sourceDb;  // 源数据库
    private DbConfig targetDb;  // 目标数据库

    // 新增：需要过滤的表名集合（不区分大小写）
    private Set<String> ignoredTables = new HashSet<>();

    // 存储两个数据库的表结构信息
    private Map<String, TableStructure> sourceStructures = new HashMap<>();
    private Map<String, TableStructure> targetStructures = new HashMap<>();

    // 新增构造方法，允许传入忽略表列表
    public OracleDatabaseAndIndexSyncGeneratorCowinToGZ(String driverClass, DbConfig sourceDb, DbConfig targetDb, List<String> ignoredTables) {
        this(driverClass, sourceDb, targetDb);
        if (ignoredTables != null) {
            this.ignoredTables.addAll(ignoredTables);
        }
    }

    public OracleDatabaseAndIndexSyncGeneratorCowinToGZ(String driverClass, DbConfig sourceDb, DbConfig targetDb) {
        this.driverClass = driverClass;
        this.sourceDb = sourceDb;
        this.targetDb = targetDb;
    }

    // 初始化数据库驱动
    public void initDriver() throws ClassNotFoundException {
        Class.forName(driverClass);
    }

    // 从数据库加载表结构（包含列、注释、索引、主键）
    public void loadTableStructures() throws SQLException {
        System.out.println("===== 开始读取表结构 =====");
        System.out.println("正在读取 " + sourceDb.name + " 的表结构...");
        sourceStructures = getTableStructures(sourceDb);

        System.out.println("正在读取 " + targetDb.name + " 的表结构...");
        targetStructures = getTableStructures(targetDb);
        System.out.println("===== 表结构读取完成 =====\n");
    }

    // 获取指定数据库的所有表结构（包含列、注释、索引、主键）
    private Map<String, TableStructure> getTableStructures(DbConfig dbConfig) throws SQLException {
        Map<String, TableStructure> structures = new HashMap<>();

        try (Connection conn = DriverManager.getConnection(dbConfig.url, dbConfig.user, dbConfig.password)) {
            DatabaseMetaData metaData = conn.getMetaData();
            String uppercaseSchema = dbConfig.schema.toUpperCase();

            // 1. 获取所有表
            try (ResultSet tables = metaData.getTables(null, uppercaseSchema, "%", new String[]{"TABLE"})) {
                while (tables.next()) {
                    String tableName = tables.getString("TABLE_NAME");

                    // 新增：跳过忽略的表
                    if (ignoredTables.contains(tableName)) {
                        System.out.println("跳过忽略表: " + uppercaseSchema + "." + tableName);
                        continue;
                    }

                    TableStructure table = new TableStructure(tableName);
                    System.out.println("读取表: " + uppercaseSchema + "." + tableName);

                    // 2. 获取表注释
                    table.setTableComment(getTableComment(conn, uppercaseSchema, tableName));

                    // 3. 获取列信息（含列注释）
                    loadColumnInfo(metaData, uppercaseSchema, tableName, table);

                    // 4. 获取主键信息
                    loadPrimaryKeyInfo(metaData, uppercaseSchema, tableName, table);

                    // 5. 获取索引信息
                    loadIndexInfo(metaData, uppercaseSchema, tableName, table);

                    structures.put(tableName.toUpperCase(), table);
                }
            }

            System.out.println(dbConfig.name + " 共读取到 " + structures.size() + " 个表（已过滤" + ignoredTables.size() + "个忽略表）");
        }

        return structures;
    }

    // 获取表注释
    private String getTableComment(Connection conn, String schema, String tableName) throws SQLException {
        String sql = "SELECT COMMENTS FROM ALL_TAB_COMMENTS WHERE OWNER = ? AND TABLE_NAME = ?";
        try (PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setString(1, schema);
            pstmt.setString(2, tableName);
            try (ResultSet rs = pstmt.executeQuery()) {
                if (rs.next()) {
                    return rs.getString("COMMENTS");
                }
            }
        }
        return "";
    }

    // 获取列信息（含列注释）
    private void loadColumnInfo(DatabaseMetaData metaData, String schema, String tableName, TableStructure table) throws SQLException {
        try (ResultSet columns = metaData.getColumns(null, schema, tableName, "%")) {
            while (columns.next()) {
                String columnName = columns.getString("COLUMN_NAME");
                String columnType = columns.getString("TYPE_NAME");
                int dataSize = columns.getInt("COLUMN_SIZE");
                int decimalDigits = columns.getInt("DECIMAL_DIGITS");
                String columnComment = columns.getString("REMARKS");

                // 构建完整的类型描述
                StringBuilder fullType = new StringBuilder(columnType);
                if (decimalDigits > 0) {
                    fullType.append("(").append(dataSize).append(",").append(decimalDigits).append(")");
                } else if (dataSize > 0 && !Arrays.asList("DATE", "TIMESTAMP", "CLOB", "BLOB").contains(columnType)) {
                    fullType.append("(").append(dataSize).append(")");
                }

                table.addColumn(columnName, fullType.toString(), columnComment);
            }
        }
    }

    // 获取主键信息
    private void loadPrimaryKeyInfo(DatabaseMetaData metaData, String schema, String tableName, TableStructure table) throws SQLException {
        try (ResultSet pks = metaData.getPrimaryKeys(null, schema, tableName)) {
            while (pks.next()) {
                String pkName = pks.getString("PK_NAME");
                String columnName = pks.getString("COLUMN_NAME");
                table.setPrimaryKey(pkName, columnName);
            }
        }
    }

    // 获取索引信息
    private void loadIndexInfo(DatabaseMetaData metaData, String schema, String tableName, TableStructure table) throws SQLException {
        try (ResultSet indexes = metaData.getIndexInfo(null, schema, tableName, false, false)) {
            while (indexes.next()) {
                String indexName = indexes.getString("INDEX_NAME");
                // 排除主键索引（单独处理）
                if (indexName != null && !"PRIMARY".equalsIgnoreCase(indexName)) {
                    boolean isUnique = !indexes.getBoolean("NON_UNIQUE");
                    String columnName = indexes.getString("COLUMN_NAME");
                    if (columnName != null) {
                        table.addIndex(indexName, isUnique, columnName);
                    }
                }
            }
        }
    }

    // 对比并打印所有表的差异（列、注释、主键、索引）
    public void compareAndPrintDifferences() {
        System.out.println("===== 开始对比表结构差异 =====");
        System.out.println("源数据库: " + sourceDb.name + " (" + sourceDb.schema + ")");
        System.out.println("目标数据库: " + targetDb.name + " (" + targetDb.schema + ")");
        System.out.println("忽略的表: " + ignoredTables);
        System.out.println("================================\n");

        // 1. 处理源库有但目标库没有的表
        printNewTables();

        // 2. 处理目标库有但源库没有的表
        printDeletedTables();

        // 3. 处理两边都有的表（对比列、注释、主键、索引）
        printTableDifferences();

        System.out.println("===== 差异对比完成 =====");
    }

    // 打印源库有但目标库没有的表
    private void printNewTables() {
        List<String> newTables = new ArrayList<>();
        for (String tableName : sourceStructures.keySet()) {
            // 新增：跳过忽略的表
            if (ignoredTables.contains(tableName)) {
                continue;
            }
            if (!targetStructures.containsKey(tableName)) {
                newTables.add(tableName);
            }
        }

        if (!newTables.isEmpty()) {
            System.out.println("【新增表】源库有但目标库没有的表：");
            for (String tableName : newTables) {
                System.out.println("  - " + sourceDb.schema + "." + tableName);
            }
            System.out.println();
        }
    }

    // 打印目标库有但源库没有的表
    private void printDeletedTables() {
        List<String> deletedTables = new ArrayList<>();
        for (String tableName : targetStructures.keySet()) {
            // 新增：跳过忽略的表
            if (ignoredTables.contains(tableName)) {
                continue;
            }
            if (!sourceStructures.containsKey(tableName)) {
                deletedTables.add(tableName);
            }
        }

        if (!deletedTables.isEmpty()) {
            System.out.println("【删除表】目标库有但源库没有的表：");
            for (String tableName : deletedTables) {
                System.out.println("  - " + targetDb.schema + "." + tableName);
            }
            System.out.println();
        }
    }

    // 对比并打印两边都有的表的差异
    private void printTableDifferences() {
        boolean hasAnyDifference = false;

        for (String tableName : sourceStructures.keySet()) {
            // 新增：跳过忽略的表
            if (ignoredTables.contains(tableName)) {
                continue;
            }

            if (targetStructures.containsKey(tableName)) {
                TableStructure sourceTable = sourceStructures.get(tableName);
                TableStructure targetTable = targetStructures.get(tableName);
                boolean tableHasDiff = false;
                StringBuilder diffMsg = new StringBuilder();

                // 表头
                diffMsg.append("【表差异】").append(sourceDb.schema).append(".").append(tableName).append("\n");

                // 1. 对比表注释
                if (!sourceTable.tableComment.equals(targetTable.tableComment)) {
                    tableHasDiff = true;
                    diffMsg.append("  表注释差异：\n");
                    diffMsg.append("    源库: ").append(sourceTable.tableComment.isEmpty() ? "无注释" : sourceTable.tableComment).append("\n");
                    diffMsg.append("    目标库: ").append(targetTable.tableComment.isEmpty() ? "无注释" : targetTable.tableComment).append("\n");
                }

                // 2. 对比列差异
                boolean columnDiff = printColumnDifferences(sourceTable, targetTable, diffMsg);
                tableHasDiff = tableHasDiff || columnDiff;

                // 3. 对比主键差异
                boolean pkDiff = printPrimaryKeyDifferences(sourceTable, targetTable, diffMsg);
                tableHasDiff = tableHasDiff || pkDiff;

                // 4. 对比索引差异
                boolean indexDiff = printIndexDifferences(sourceTable, targetTable, diffMsg);
                tableHasDiff = tableHasDiff || indexDiff;

                // 如果当前表有差异，打印完整信息
                if (tableHasDiff) {
                    hasAnyDifference = true;
                    System.out.println(diffMsg);
                }
            }
        }

        if (!hasAnyDifference && sourceStructures.keySet().stream().anyMatch(targetStructures::containsKey)) {
            System.out.println("【无差异】所有共有的表结构（列、注释、主键、索引）完全一致\n");
        }
    }

    // 对比并打印列差异（含注释）
    private boolean printColumnDifferences(TableStructure sourceTable, TableStructure targetTable, StringBuilder diffMsg) {
        boolean hasDiff = false;
        Set<String> allColumns = new HashSet<>();
        allColumns.addAll(sourceTable.getColumnNames());
        allColumns.addAll(targetTable.getColumnNames());

        // 新增列
        List<String> newColumns = new ArrayList<>();
        for (String col : sourceTable.getColumnNames()) {
            if (!targetTable.getColumnNames().contains(col)) {
                newColumns.add(col);
            }
        }
        if (!newColumns.isEmpty()) {
            hasDiff = true;
            diffMsg.append("  新增列：\n");
            for (String col : newColumns) {
                ColumnInfo colInfo = sourceTable.getColumn(col);
                diffMsg.append("    - ").append(col).append(" (类型: ").append(colInfo.type)
                        .append(", 注释: ").append(colInfo.comment.isEmpty() ? "无" : colInfo.comment).append(")\n");
            }
        }

        // 删除列
        List<String> deletedColumns = new ArrayList<>();
        for (String col : targetTable.getColumnNames()) {
            if (!sourceTable.getColumnNames().contains(col)) {
                deletedColumns.add(col);
            }
        }
        if (!deletedColumns.isEmpty()) {
            hasDiff = true;
            diffMsg.append("  删除列：\n");
            for (String col : deletedColumns) {
                ColumnInfo colInfo = targetTable.getColumn(col);
                diffMsg.append("    - ").append(col).append(" (类型: ").append(colInfo.type)
                        .append(", 注释: ").append(colInfo.comment.isEmpty() ? "无" : colInfo.comment).append(")\n");
            }
        }

        // 列属性变更（类型/注释）
        List<String> changedColumns = new ArrayList<>();
        for (String col : sourceTable.getColumnNames()) {
            if (targetTable.getColumnNames().contains(col)) {
                ColumnInfo sourceCol = sourceTable.getColumn(col);
                ColumnInfo targetCol = targetTable.getColumn(col);
                if (!sourceCol.type.equalsIgnoreCase(targetCol.type) || !sourceCol.comment.equals(targetCol.comment)) {
                    changedColumns.add(col);
                }
            }
        }
        if (!changedColumns.isEmpty()) {
            hasDiff = true;
            diffMsg.append("  列属性变更：\n");
            for (String col : changedColumns) {
                ColumnInfo sourceCol = sourceTable.getColumn(col);
                ColumnInfo targetCol = targetTable.getColumn(col);
                diffMsg.append("    - ").append(col).append(":\n");
                if (!sourceCol.type.equalsIgnoreCase(targetCol.type)) {
                    diffMsg.append("      类型: 源库=").append(sourceCol.type).append(", 目标库=").append(targetCol.type).append("\n");
                }
                if (!sourceCol.comment.equals(targetCol.comment)) {
                    diffMsg.append("      注释: 源库=").append(sourceCol.comment.isEmpty() ? "无" : sourceCol.comment)
                            .append(", 目标库=").append(targetCol.comment.isEmpty() ? "无" : targetCol.comment).append("\n");
                }
            }
        }

        return hasDiff;
    }

    // 对比并打印主键差异
    private boolean printPrimaryKeyDifferences(TableStructure sourceTable, TableStructure targetTable, StringBuilder diffMsg) {
        boolean hasDiff = false;

        // 源有主键，目标无
        if (sourceTable.primaryKey != null && targetTable.primaryKey == null) {
            hasDiff = true;
            diffMsg.append("  主键差异：\n");
            diffMsg.append("    源库主键: ").append(sourceTable.primaryKey.name)
                    .append(" (列: ").append(String.join(",", sourceTable.primaryKey.columns)).append(")\n");
            diffMsg.append("    目标库: 无主键\n");
        }
        // 源无主键，目标有
        else if (sourceTable.primaryKey == null && targetTable.primaryKey != null) {
            hasDiff = true;
            diffMsg.append("  主键差异：\n");
            diffMsg.append("    源库: 无主键\n");
            diffMsg.append("    目标库主键: ").append(targetTable.primaryKey.name)
                    .append(" (列: ").append(String.join(",", targetTable.primaryKey.columns)).append(")\n");
        }
        // 两边都有主键但不一致
        else if (sourceTable.primaryKey != null && targetTable.primaryKey != null && !sourceTable.primaryKey.equals(targetTable.primaryKey)) {
            hasDiff = true;
            diffMsg.append("  主键差异：\n");
            diffMsg.append("    源库主键: ").append(sourceTable.primaryKey.name)
                    .append(" (列: ").append(String.join(",", sourceTable.primaryKey.columns)).append(")\n");
            diffMsg.append("    目标库主键: ").append(targetTable.primaryKey.name)
                    .append(" (列: ").append(String.join(",", targetTable.primaryKey.columns)).append(")\n");
        }

        return hasDiff;
    }

    // 对比并打印索引差异
    private boolean printIndexDifferences(TableStructure sourceTable, TableStructure targetTable, StringBuilder diffMsg) {
        boolean hasDiff = false;
        Set<String> allIndexNames = new HashSet<>();
        allIndexNames.addAll(sourceTable.indexes.keySet());
        allIndexNames.addAll(targetTable.indexes.keySet());

        // 新增索引
        List<String> newIndexes = new ArrayList<>();
        for (String idx : sourceTable.indexes.keySet()) {
            if (!targetTable.indexes.containsKey(idx)) {
                newIndexes.add(idx);
            }
        }
        if (!newIndexes.isEmpty()) {
            hasDiff = true;
            diffMsg.append("  新增索引：\n");
            for (String idx : newIndexes) {
                IndexInfo idxInfo = sourceTable.indexes.get(idx);
                diffMsg.append("    - ").append(idx).append(" (").append(idxInfo.isUnique ? "唯一索引" : "普通索引")
                        .append(", 列: ").append(String.join(",", idxInfo.columns)).append(")\n");
            }
        }

        // 删除索引
        List<String> deletedIndexes = new ArrayList<>();
        for (String idx : targetTable.indexes.keySet()) {
            if (!sourceTable.indexes.containsKey(idx)) {
                deletedIndexes.add(idx);
            }
        }
        if (!deletedIndexes.isEmpty()) {
            hasDiff = true;
            diffMsg.append("  删除索引：\n");
            for (String idx : deletedIndexes) {
                IndexInfo idxInfo = targetTable.indexes.get(idx);
                diffMsg.append("    - ").append(idx).append(" (").append(idxInfo.isUnique ? "唯一索引" : "普通索引")
                        .append(", 列: ").append(String.join(",", idxInfo.columns)).append(")\n");
            }
        }

        // 索引属性变更
        List<String> changedIndexes = new ArrayList<>();
        for (String idx : sourceTable.indexes.keySet()) {
            if (targetTable.indexes.containsKey(idx)) {
                IndexInfo sourceIdx = sourceTable.indexes.get(idx);
                IndexInfo targetIdx = targetTable.indexes.get(idx);
                if (!sourceIdx.equals(targetIdx)) {
                    changedIndexes.add(idx);
                }
            }
        }
        if (!changedIndexes.isEmpty()) {
            hasDiff = true;
            diffMsg.append("  索引属性变更：\n");
            for (String idx : changedIndexes) {
                IndexInfo sourceIdx = sourceTable.indexes.get(idx);
                IndexInfo targetIdx = targetTable.indexes.get(idx);
                diffMsg.append("    - ").append(idx).append(":\n");
                diffMsg.append("      源库: ").append(sourceIdx.isUnique ? "唯一索引" : "普通索引")
                        .append(", 列: ").append(String.join(",", sourceIdx.columns)).append("\n");
                diffMsg.append("      目标库: ").append(targetIdx.isUnique ? "唯一索引" : "普通索引")
                        .append(", 列: ").append(String.join(",", targetIdx.columns)).append("\n");
            }
        }

        return hasDiff;
    }

    public static void main(String[] args) {
        // 数据库连接信息 - Oracle数据库
        String driverClass = "oracle.jdbc.OracleDriver";

        // 源数据库配置（请根据实际情况修改）
        DbConfig sourceConfig = new DbConfig(
                "njgz_mes",
                "jdbc:oracle:thin:@10.168.1.216:1521:orcl",
                "njgz_mes",
                "mes#1234",
                "NJGZ_MES"
        );

        // 目标数据库: gzmes_uat
       /* DbConfig targetConfig = new DbConfig(
                "gzmes_uat",
                "jdbc:oracle:thin:@172.18.11.55:1521/orcl",
                "gzmes_uat",
                "mes#1234",
                "GZMES_UAT"
        );
*/
       DbConfig targetConfig = new DbConfig(
                "mes",
                "jdbc:oracle:thin:@172.18.11.200:1521/orclpdb",
                "mes",
                "7sK$pR9!qL2&O",
                "MES"
        );
        // 新增：定义需要过滤的表名列表
        List<String> ignoredTables = Arrays.asList(
                "testb"   // 要忽略的表1

        );

        // 使用带忽略表参数的构造方法
        OracleDatabaseAndIndexSyncGeneratorCowinToGZ syncGenerator = new OracleDatabaseAndIndexSyncGeneratorCowinToGZ(
                driverClass, sourceConfig, targetConfig, ignoredTables);

        try {
            System.out.println("初始化数据库驱动...");
            syncGenerator.initDriver();

            System.out.println("连接数据库并加载表结构...");
            syncGenerator.loadTableStructures();

            System.out.println("开始对比并打印差异...");
            syncGenerator.compareAndPrintDifferences();

        } catch (ClassNotFoundException e) {
            System.err.println("错误：找不到Oracle数据库驱动类 - " + e.getMessage());
            System.err.println("请确保已添加Oracle JDBC驱动到项目依赖中");
        } catch (SQLException e) {
            System.err.println("错误：数据库操作异常 - " + e.getMessage());
            e.printStackTrace();
        }
    }
}