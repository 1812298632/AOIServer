package cn.cowin.njgz_aoi.service.Impl.ddl;

import java.sql.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class OracleSqlFileExecutor {
    // 数据库连接信息，请替换为实际配置
    private static final String DB_URL = "jdbc:oracle:thin:@10.168.1.212:1521:orclpdb";
    private static final String USER = "njgz_mes";
    private static final String PASS = "mes#1234";

    // SQL语句分隔符
    private static final String SQL_DELIMITER = ";";

    // 用于匹配CLOB/NCLOB字段的模式
    private static final Pattern CLOB_PATTERN = Pattern.compile(
            "INSERT\\s+INTO\\s+BSCUSTOMQUERY\\s*\\((.*?)\\)\\s+VALUES\\s*\\((.*?)\\)",
            Pattern.CASE_INSENSITIVE | Pattern.DOTALL
    );

    /**
     * 从指定TXT文件读取并执行所有SQL语句
     * @param txtFilePath TXT文件路径
     * @return 执行结果信息
     */
    public String executeFromTxtFile(String txtFilePath) {
        StringBuilder result = new StringBuilder();
        Connection conn = null;

        try {
            // 验证文件是否存在
            File txtFile = new File(txtFilePath);
            if (!txtFile.exists()) {
                return "错误: 指定的TXT文件不存在 - " + txtFilePath;
            }
            if (!txtFile.isFile()) {
                return "错误: 指定的路径不是一个文件 - " + txtFilePath;
            }
            if (!txtFile.canRead()) {
                return "错误: 没有权限读取该TXT文件 - " + txtFilePath;
            }

            result.append("开始处理TXT文件: ").append(txtFilePath).append("\n");
            result.append("文件大小: ").append(txtFile.length()).append(" 字节\n\n");

            // 读取TXT文件内容
            String sqlContent = new String(Files.readAllBytes(Paths.get(txtFilePath)), StandardCharsets.UTF_8);

            // 分割SQL语句
            List<String> sqlStatements = splitSqlStatements(sqlContent);
            result.append("成功解析 ").append(sqlStatements.size()).append(" 条SQL语句\n");

            if (sqlStatements.isEmpty()) {
                return result.append("TXT文件中未找到有效的SQL语句").toString();
            }

            // 加载驱动并建立连接
            Class.forName("oracle.jdbc.OracleDriver");
            conn = DriverManager.getConnection(DB_URL, USER, PASS);
            conn.setAutoCommit(false); // 手动控制事务

            int successCount = 0;
            int failCount = 0;

            // 执行每条SQL语句
            for (int i = 0; i < sqlStatements.size(); i++) {
                String sql = sqlStatements.get(i).trim();
                if (sql.isEmpty()) continue;

                try {
                    // 特殊处理BSCUSTOMQUERY表的INSERT语句，特别是CLOB/NCLOB字段
                    if (sql.toUpperCase().startsWith("INSERT INTO BSCUSTOMQUERY")) {
                        executeCustomQueryInsert(conn, sql);
                    } else {
                        // 普通SQL语句执行
                        try (Statement stmt = conn.createStatement()) {
                            stmt.execute(sql);
                        }
                    }
                    successCount++;
                    result.append("语句 ").append(i + 1).append(" 执行成功\n");
                } catch (SQLException e) {
                    failCount++;
                    result.append("语句 ").append(i + 1).append(" 执行失败: ").append(e.getMessage()).append("\n");
                    // 记录失败的SQL语句便于调试
                    result.append("失败的SQL: ").append(sql).append("\n\n");
                }
            }

            // 如果有失败的语句，回滚所有；否则提交
            if (failCount == 0) {
                conn.commit();
                result.append("\n所有语句执行成功，已提交事务");
            } else {
                conn.rollback();
                result.append("\n发现 ").append(failCount).append(" 条失败语句，已回滚所有事务");
            }

            result.append("\n执行统计: 成功 ").append(successCount).append(" 条, 失败 ").append(failCount).append(" 条");

        } catch (ClassNotFoundException e) {
            result.append("错误: Oracle驱动未找到 - ").append(e.getMessage());
        } catch (IOException e) {
            result.append("错误: 读取TXT文件失败 - ").append(e.getMessage());
        } catch (SQLException e) {
            result.append("错误: 数据库连接失败 - ").append(e.getMessage());
            rollbackTransaction(conn);
        } finally {
            closeConnection(conn);
        }

        return result.toString();
    }

    /**
     * 特殊处理BSCUSTOMQUERY表的INSERT语句，处理CLOB/NCLOB字段
     */
    private void executeCustomQueryInsert(Connection conn, String sql) throws SQLException {
        Matcher matcher = CLOB_PATTERN.matcher(sql);
        if (!matcher.matches()) {
            // 如果匹配失败，使用普通方式执行
            try (Statement stmt = conn.createStatement()) {
                stmt.execute(sql);
            }
            return;
        }

        // 解析字段名和值
        String columnsPart = matcher.group(1);
        String valuesPart = matcher.group(2);

        String[] columns = columnsPart.split(",");
        // 处理包含引号的情况，正确分割值
        String[] values = valuesPart.split(",(?=(?:[^']*'[^']*')*[^']*$)");

        // 创建预处理语句
        StringBuilder placeholders = new StringBuilder();
        for (int i = 0; i < columns.length; i++) {
            placeholders.append(i > 0 ? ", ?" : "?");
        }

        String preparedSql = String.format(
                "INSERT INTO BSCUSTOMQUERY (%s) VALUES (%s)",
                columnsPart,
                placeholders.toString()
        );

        try (PreparedStatement pstmt = conn.prepareStatement(preparedSql)) {
            // 设置参数
            for (int i = 0; i < columns.length; i++) {
                String column = columns[i].trim().toUpperCase();
                String value = values[i].trim();

                // 移除值前后的引号
                if ((value.startsWith("'") && value.endsWith("'")) ||
                        (value.startsWith("\"") && value.endsWith("\""))) {
                    value = value.substring(1, value.length() - 1);
                }

                // 处理特殊字段类型
                if (column.equals("OLDQUERYSTRING") || column.equals("PARAMETERS")) {
                    // CLOB字段处理
                    pstmt.setCharacterStream(i + 1, new StringReader(value), value.length());
                } else if (column.equals("QUERYSTRING")) {
                    // NCLOB字段处理
                    pstmt.setNCharacterStream(i + 1, new StringReader(value), value.length());
                } else if (column.equals("CACHELIFETIME")) {
                    // 数字字段处理
                    if (value.isEmpty() || "NULL".equalsIgnoreCase(value)) {
                        pstmt.setNull(i + 1, Types.NUMERIC);
                    } else {
                        pstmt.setInt(i + 1, Integer.parseInt(value));
                    }
                } else if (column.equals("MODIFYTIME") && "CURRENT_TIMESTAMP(6)".equalsIgnoreCase(value)) {
                    // 使用默认值
                    pstmt.setNull(i + 1, Types.TIMESTAMP);
                } else if ("NULL".equalsIgnoreCase(value)) {
                    // NULL值处理
                    pstmt.setNull(i + 1, Types.VARCHAR);
                } else {
                    // 普通字符串字段
                    pstmt.setString(i + 1, value);
                }
            }

            pstmt.executeUpdate();
        }
    }

    /**
     * 将SQL内容分割为多个SQL语句
     */
    private List<String> splitSqlStatements(String sqlContent) {
        List<String> statements = new ArrayList<>();
        StringBuilder currentStatement = new StringBuilder();
        boolean inQuotes = false;
        char quoteChar = '\0';

        for (char c : sqlContent.toCharArray()) {
            // 处理引号内的内容，避免错误分割
            if ((c == '\'' || c == '"') && (quoteChar == '\0' || quoteChar == c)) {
                inQuotes = !inQuotes;
                if (inQuotes) {
                    quoteChar = c;
                } else {
                    quoteChar = '\0';
                }
            }

            // 遇到分隔符且不在引号内时，分割语句
            if (c == SQL_DELIMITER.charAt(0) && !inQuotes) {
                String stmt = currentStatement.toString().trim();
                if (!stmt.isEmpty()) {
                    statements.add(stmt);
                }
                currentStatement.setLength(0);
            } else {
                currentStatement.append(c);
            }
        }

        // 添加最后一个语句
        String lastStmt = currentStatement.toString().trim();
        if (!lastStmt.isEmpty()) {
            statements.add(lastStmt);
        }

        return statements;
    }

    /**
     * 回滚事务
     */
    private void rollbackTransaction(Connection conn) {
        if (conn != null) {
            try {
                conn.rollback();
            } catch (SQLException e) {
                System.err.println("事务回滚失败: " + e.getMessage());
            }
        }
    }

    /**
     * 关闭数据库连接
     */
    private void closeConnection(Connection conn) {
        if (conn != null) {
            try {
                conn.close();
            } catch (SQLException e) {
                System.err.println("关闭数据库连接失败: " + e.getMessage());
            }
        }
    }

    public static void main(String[] args) {
        OracleSqlFileExecutor executor = new OracleSqlFileExecutor();

        // 可以直接在这里指定TXT文件路径
        String txtFilePath;

        // 如果命令行提供了参数，则使用参数作为文件路径
        if (args.length > 0) {
            txtFilePath = args[0];
        } else {
            // 否则使用默认路径，可根据需要修改
            txtFilePath = "E:\\load\\aaa.txt";
            System.out.println("未指定TXT文件路径，使用默认路径: " + txtFilePath);
        }

        String result = executor.executeFromTxtFile(txtFilePath);
        System.out.println(result);
    }
}
