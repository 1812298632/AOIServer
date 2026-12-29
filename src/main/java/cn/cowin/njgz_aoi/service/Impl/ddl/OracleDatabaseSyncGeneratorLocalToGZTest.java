package cn.cowin.njgz_aoi.service.Impl.ddl;

import java.sql.*;
import java.util.*;

//对比表结构 并生成DDL
public class OracleDatabaseSyncGeneratorLocalToGZTest {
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

    // 表结构信息类
    static class TableStructure {
        String name;
        Map<String, ColumnInfo> columns = new HashMap<>();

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
    private DbConfig sourceDb;  // 源数据库: njgz_mes
    private DbConfig targetDb;  // 目标数据库: gzmes_uat

    // 存储两个数据库的表结构信息
    private Map<String, TableStructure> sourceStructures = new HashMap<>();
    private Map<String, TableStructure> targetStructures = new HashMap<>();

    // 新增：忽略表名列表（存储大写表名，用于过滤）
    private List<String> ignoreTables = new ArrayList<>();

    public OracleDatabaseSyncGeneratorLocalToGZTest(String driverClass, DbConfig sourceDb, DbConfig targetDb) {
        this.driverClass = driverClass;
        this.sourceDb = sourceDb;
        this.targetDb = targetDb;
        // 初始化需要忽略的表
        initIgnoreTables();
    }

    // 新增：初始化需要忽略的表名（统一转为大写，避免大小写问题）
    private void initIgnoreTables() {
        // 在这里添加需要忽略的表名，示例：
        ignoreTables.add("LOGSTDBY$FLASHBACK_SCN");
        ignoreTables.add("MVIEW$_ADV_PLAN");
        ignoreTables.add("SQLPLUS_PRODUCT_PROFILE");
        ignoreTables.add("ROLLING$STATUS");
        ignoreTables.add("MVIEW$_ADV_FILTER");
        ignoreTables.add("MVIEW$_ADV_SQLDEPEND");
        ignoreTables.add("LOGMNR_INDSUBPART$");
        ignoreTables.add("MVIEW$_ADV_TEMP");
        ignoreTables.add("LOGMNR_SESSION$");
        ignoreTables.add("SCHEDULER_PROGRAM_ARGS_TBL");
        ignoreTables.add("LOGMNRC_CONCOL_GG");
        ignoreTables.add("LOGMNR_SESSION_ACTIONS$");
        ignoreTables.add("LOGSTDBY$APPLY_MILESTONE");
        ignoreTables.add("LOGMNR_INDPART$");
        ignoreTables.add("LOGSTDBY$EDS_TABLES");
        ignoreTables.add("LOGMNR_FILTER$");
        ignoreTables.add("LOGMNRC_TS");
        ignoreTables.add("LOGMNR_SESSION_EVOLVE$");
        ignoreTables.add("LOGMNR_LOBFRAG$");
        ignoreTables.add("WAFERMAPDETAIL");
        ignoreTables.add("WAFERMAP");
        ignoreTables.add("SPECTRA");
        ignoreTables.add("ROLLING$CONNECTIONS");
        ignoreTables.add("MVIEW$_ADV_PARAMETERS");
        ignoreTables.add("MVIEW$_ADV_WORKLOAD");
        ignoreTables.add("ROLLING$PARAMETERS");
        ignoreTables.add("MVIEW$_ADV_FILTERINSTANCE");
        ignoreTables.add("LOGMNR_USER$");
        ignoreTables.add("LOGSTDBY$PLSQL");
        ignoreTables.add("LOGMNR_PARTOBJ$");
        ignoreTables.add("LOGSTDBY$PLSQL");
        ignoreTables.add("LOGMNRGGC_GTLO");
        ignoreTables.add("LOGMNR_RESTART_CKPT$");
        ignoreTables.add("MVIEW$_ADV_INFO");
        ignoreTables.add("LOGMNR_NTAB$");
        ignoreTables.add("OQCWAFERRESULTHISTORY");
        ignoreTables.add("ROLLING$EVENTS");
        ignoreTables.add("MVIEW$_ADV_EXCEPTIONS");
        ignoreTables.add("OQCDIERESULT");
        ignoreTables.add("LOGMNRC_GSBA");
        ignoreTables.add("LOGMNR_PROFILE_TABLE_STATS$");
        ignoreTables.add("LOGMNR_TABPART$");
        ignoreTables.add("LOGSTDBY$PARAMETERS");
        ignoreTables.add("LOGMNR_PROCESSED_LOG$");
        ignoreTables.add("LOGMNR_CDEF$");
        ignoreTables.add("LOGMNR_GT_USER_INCLUDE$");
        ignoreTables.add("LOGMNRC_GSII");
        ignoreTables.add("MVIEW$_ADV_OUTPUT");
        ignoreTables.add("SCHEDULER_JOB_ARGS_TBL");
        ignoreTables.add("LOGMNR_COL$");
        ignoreTables.add("LOGMNR_DICTIONARY$");
        ignoreTables.add("REDO_DB");
        ignoreTables.add("LOGMNR_TABSUBPART$");
        ignoreTables.add("MVIEW$_ADV_LEVEL");
        ignoreTables.add("LOGMNR_CON$");
        ignoreTables.add("LOGSTDBY$EVENTS");
        ignoreTables.add("LOGMNR_CCOL$");
        ignoreTables.add("LOGMNR_ERROR$");
        ignoreTables.add("LOGMNR_GT_XID_INCLUDE$");
        ignoreTables.add("LOGMNR_IDNSEQ$");
        ignoreTables.add("ROLLING$DIRECTIVES");
        ignoreTables.add("LOGMNR_ATTRIBUTE$");
        ignoreTables.add("MVIEW$_ADV_GC");
        ignoreTables.add("MVIEW$_ADV_ELIGIBLE");
        ignoreTables.add("LOGSTDBY$SCN");
        ignoreTables.add("LOGMNR_GT_TAB_INCLUDE$");
        ignoreTables.add("REDO_LOG");
        ignoreTables.add("OL$");
        ignoreTables.add("LOGMNR_AGE_SPILL$");
        ignoreTables.add("MVIEW$_ADV_PRETTY");
        ignoreTables.add("LOGMNR_PARAMETER$");
        ignoreTables.add("LOGMNR_GLOBAL$");
        ignoreTables.add("LOGSTDBY$SKIP");
        ignoreTables.add("LOGMNRC_SEQ_GG");
        ignoreTables.add("LOGMNR_ICOL$");
        ignoreTables.add("LOGMNR_SPILL$");
        ignoreTables.add("OQCWAFERRESULT");
        ignoreTables.add("MVIEW$_ADV_ROLLUP");
        ignoreTables.add("AQ$_SCHEDULES");
        ignoreTables.add("LOGMNR_UID$");
        ignoreTables.add("LOGMNR_SUBCOLTYPE$");
        ignoreTables.add("LOGMNR_ATTRCOL$");
        ignoreTables.add("LOGSTDBY$SKIP_TRANSACTION");
        ignoreTables.add("LOGMNR_TABCOMPART$");
        ignoreTables.add("LOGMNR_LOG$");
        ignoreTables.add("LOGMNR_COLTYPE$");
        ignoreTables.add("LOGMNR_LOB$");
        ignoreTables.add("LOGMNR_PROFILE_PLSQL_STATS$");
        ignoreTables.add("LOGMNRGGC_GTCS");
        ignoreTables.add("MATERIALCHAMBER");
        ignoreTables.add("LOGMNRT_MDDL$");
        ignoreTables.add("LOGSTDBY$APPLY_PROGRESS");
        ignoreTables.add("LOGMNR_INDCOMPART$");
        ignoreTables.add("AQ$_INTERNET_AGENT_PRIVS");
        ignoreTables.add("LOGMNRC_DBNAME_UID_MAP");
        ignoreTables.add("LOGMNR_REFCON$");
        ignoreTables.add("LOGMNR_KOPM$");
        ignoreTables.add("LOGMNRC_CON_GG");
        ignoreTables.add("LOGMNRC_TSPART");
        ignoreTables.add("LOGMNR_IND$");
        ignoreTables.add("MVIEW$_ADV_BASETABLE");
        ignoreTables.add("MVIEW$_ADV_AJG");
        ignoreTables.add("LOGMNRC_GTCS");
        ignoreTables.add("LOGMNRC_SHARD_TS");
        ignoreTables.add("ROLLING$STATISTICS");
        ignoreTables.add("AQ$_KEY_SHARD_MAP");
        ignoreTables.add("LOGMNR_TAB$");
        ignoreTables.add("MVIEW$_ADV_FJG");
        ignoreTables.add("LOGSTDBY$HISTORY");
        ignoreTables.add("LOGMNR_DID$");
        ignoreTables.add("LOGMNRP_CTAS_PART_MAP");
        ignoreTables.add("LOGMNRC_IND_GG");
        ignoreTables.add("LOGMNR_OPQTYPE$");
        ignoreTables.add("OQCDIERESULTHISTORY");
        ignoreTables.add("LOGMNR_TYPE$");
        ignoreTables.add("LOGMNR_SEED$");
        ignoreTables.add("LOGMNR_SHARD_TS");
        ignoreTables.add("ROLLING$DATABASES");
        ignoreTables.add("LOGMNRC_GTLO");
        ignoreTables.add("LOGMNR_CONTAINER$");
        ignoreTables.add("OL$HINTS");
        ignoreTables.add("LOGMNR_LOGMNR_BUILDLOG");
        ignoreTables.add("MVIEW$_ADV_LOG");
        ignoreTables.add("OL$NODES");
        ignoreTables.add("AQ$_QUEUE_TABLES");
        ignoreTables.add("LOGMNR_DICTSTATE$");
        ignoreTables.add("LOGMNR_ENC$");
        ignoreTables.add("LOGSTDBY$SKIP_SUPPORT");
        ignoreTables.add("LOGMNR_PROPS$");
        ignoreTables.add("LOGMNR_RESTART_CKPT_TXINFO$");
        ignoreTables.add("LOGMNR_TS$");
        ignoreTables.add("MVIEW$_ADV_JOURNAL");
        ignoreTables.add("AQ$_QUEUES");
        ignoreTables.add("LOGMNR_OBJ$");
        ignoreTables.add("AQ$_INTERNET_AGENTS");
        ignoreTables.add("MVIEW$_ADV_CLIQUE");
        ignoreTables.add("LOGMNRC_INDCOL_GG");
        ignoreTables.add("ROLLING$PLAN");
        ignoreTables.add("LOGMNR_PDB_INFO$");

        // 可根据实际需求添加更多表名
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

    // 获取指定数据库的所有表结构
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
                    String tableNameUpper = tableName.toUpperCase();

                    // 新增：过滤忽略列表中的表
                    if (ignoreTables.contains(tableNameUpper)) {
                        System.out.println("忽略表：" + uppercaseSchema + ":" + tableName);
                        continue;
                    }

                    System.out.println("处理表：" + uppercaseSchema + ":" + tableName);
                    TableStructure table = new TableStructure(tableName);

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

                    structures.put(tableName.toUpperCase(), table);
                }
            }

            System.out.println(dbConfig.name + " 共读取到 " + structures.size() + " 个表");
        }

        return structures;
    }

    // 生成同步DDL语句
    public void generateSyncDdl() {
        System.out.println("\n===== 生成同步DDL语句 =====");
        System.out.println("源数据库: " + sourceDb.name + " (" + sourceDb.schema + ")");
        System.out.println("目标数据库: " + targetDb.name + " (" + targetDb.schema + ")");
        System.out.println("================================\n");

        // 1. 生成创建目标库中不存在的表的DDL
        generateCreateTableDdl();

        // 2. 生成修改现有表结构的DDL（添加列、修改列类型）
        generateAlterTableDdl();

        System.out.println("\n===== DDL生成完成 =====");
    }

    // 生成创建表的DDL
    private void generateCreateTableDdl() {
        List<String> tablesToCreate = new ArrayList<>();

        // 找出目标库中不存在的表
        for (String tableName : sourceStructures.keySet()) {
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

                // 添加所有列
                List<ColumnInfo> columns = new ArrayList<>(sourceTable.columns.values());
                for (int i = 0; i < columns.size(); i++) {
                    ColumnInfo column = columns.get(i);
                    createDdl.append("    ").append(column.name).append(" ").append(column.type);

                    // 不是最后一列则添加逗号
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

    // 生成修改表的DDL
    private void generateAlterTableDdl() {
        System.out.println("\n-- 2. 修改现有表结构 --");

        // 只处理两个库都存在的表
        for (String tableName : sourceStructures.keySet()) {
            if (targetStructures.containsKey(tableName)) {
                TableStructure sourceTable = sourceStructures.get(tableName);
                TableStructure targetTable = targetStructures.get(tableName);

                boolean tableHasChanges = false;
                StringBuilder alterDdl = new StringBuilder();

                // 检查需要添加的列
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

                // 检查需要修改类型的列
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

                // 如果有变更，完成DDL语句并输出
                if (tableHasChanges) {
                    // 移除最后一个换行符并添加分号
                    String ddl = alterDdl.toString().trim() + ";\n";
                    System.out.println(ddl);
                }
            }
        }
    }

    public static void main(String[] args) {
        // 数据库连接信息 - Oracle数据库
        String driverClass = "oracle.jdbc.OracleDriver";

        // 源数据库: njgz_mes
       /* DbConfig sourceConfig = new DbConfig(
                "njgz_mes",
                "jdbc:oracle:thin:@10.168.1.212:1521:orclpdb",
                "njgz_mes",
                "mes#1234",
                "NJGZ_MES"
        );*/

        // 目标数据库: gzmes_uat
        DbConfig targetConfig = new DbConfig(
                "gzmes_uat",
                "jdbc:oracle:thin:@172.18.11.55:1521/orcl",
                "gzmes_uat",
                "mes#1234",
                "GZMES_UAT"
        );
       /* DbConfig targetConfig = new DbConfig(
                "mes",
                "jdbc:oracle:thin:@172.18.11.200:1521/orclpdb",
                "mes",
                "7sK$pR9!qL2&O",
                "MES"
        );*/


        DbConfig sourceConfig = new DbConfig(
                "SYSTEM",
                "jdbc:oracle:thin:@localhost:1521:orcl",
                "system",
                "system",
                "SYSTEM"
        );

        OracleDatabaseSyncGeneratorLocalToGZTest syncGenerator = new OracleDatabaseSyncGeneratorLocalToGZTest(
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