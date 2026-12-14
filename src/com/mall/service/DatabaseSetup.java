package com.mall.service;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.io.IOException;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

/**
 * Creates the MySQL tables on startup by running schema.sql.
 *
 * Reads the file with a BufferedReader, skips "--" comment lines, splits the text
 * into statements at each ';' and runs each one with a JDBC Statement.
 * Every statement in schema.sql uses CREATE TABLE IF NOT EXISTS, so this is safe to repeat.
 */
public class DatabaseSetup {

    public static void createTables(File schemaFile) throws SQLException, IOException {
        List<String> statements = readStatements(schemaFile);
        try (Connection conn = DatabaseConnection.getConnection();
             Statement st = conn.createStatement()) {
            for (String sql : statements) {
                st.execute(sql);
            }
        }
    }

    private static List<String> readStatements(File schemaFile) throws IOException {
        List<String> statements = new ArrayList<String>();
        StringBuilder current = new StringBuilder();
        try (BufferedReader br = new BufferedReader(new FileReader(schemaFile))) {
            String line;
            while ((line = br.readLine()) != null) {
                String trimmed = line.trim();
                if (trimmed.isEmpty() || trimmed.startsWith("--")) {
                    continue;
                }
                current.append(line).append('\n');
                if (trimmed.endsWith(";")) {
                    String sql = current.toString().trim();
                    statements.add(sql.substring(0, sql.length() - 1));  // drop the final ';'
                    current.setLength(0);
                }
            }
        }
        return statements;
    }
}
