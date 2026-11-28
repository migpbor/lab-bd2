package com.oracle.tutorial.jdbc;

import java.io.BufferedReader;
import java.io.FileReader;
import java.io.IOException;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;

public class MyQueries4 {
  Connection con;
  JDBCUtilities settings;
  public MyQueries4(Connection connArg, JDBCUtilities settingsArg) {
    this.con = connArg;
    this.settings = settingsArg;
  }

  public static void executeUpdate(Connection con, String sqlToExecute) {
    try (Statement stmt = con.createStatement()) {
      System.out.println("Executando SQL: " + sqlToExecute);
      stmt.executeUpdate(sqlToExecute);
      System.out.println("Comando executado com sucesso.");
    } catch (SQLException e) {
      System.err.println("Falha ao executar o comando SQL.");
      JDBCUtilities.printSQLException(e);
    }
  }

  public static void populateTable(Connection con, String fileName, String tableName,
                                   String columns, boolean[] isText) {
    try (BufferedReader reader = new BufferedReader(new FileReader(fileName))) {
      String line = reader.readLine();
      while ((line = reader.readLine()) != null) {
        String[] values = line.split("\t");
        if (values.length == isText.length) {
          StringBuilder sql = new StringBuilder(
              "INSERT INTO " + tableName + " (" + columns + ") VALUES (");
          for (int i = 0; i < values.length; i++) {
            if (i > 0) sql.append(", ");
            if (isText[i]) {
              sql.append("'").append(values[i]).append("'");
            } else {
              sql.append(values[i]);
            }
          }
          sql.append(") ON CONFLICT DO NOTHING;");
          executeUpdate(con, sql.toString());
        }
      }
    } catch (IOException e) {
      System.err.println("Erro ao ler o arquivo " + fileName + ": " + e.getMessage());
    }
  }

  public static void getSaudeFinanceira(Connection con) {
    String query =
        "SELECT c.nome_cliente, " +
        "       COALESCE(d.total_dep, 0) AS total_depositos, " +
        "       COALESCE(b.total_deb, 0) AS total_debitos, " +
        "       COALESCE(d.total_dep, 0) - COALESCE(b.total_deb, 0) AS saude_financeira " +
        "FROM cliente c " +
        "LEFT JOIN (SELECT nome_cliente, SUM(saldo_deposito) AS total_dep " +
        "           FROM deposito GROUP BY nome_cliente) d ON d.nome_cliente = c.nome_cliente " +
        "LEFT JOIN (SELECT nome_cliente, SUM(valor_debito) AS total_deb " +
        "           FROM debito GROUP BY nome_cliente) b ON b.nome_cliente = c.nome_cliente " +
        "ORDER BY c.nome_cliente";

    try (PreparedStatement pstmt = con.prepareStatement(query);
         ResultSet rs = pstmt.executeQuery()) {
      System.out.println();
      System.out.println(String.format("%-35s %15s %15s %15s",
          "CLIENTE", "DEPOSITOS", "DEBITOS", "SAUDE"));
      boolean found = false;
      while (rs.next()) {
        found = true;
        System.out.println(String.format("%-35s %15.2f %15.2f %15.2f",
            rs.getString("nome_cliente"),
            rs.getDouble("total_depositos"),
            rs.getDouble("total_debitos"),
            rs.getDouble("saude_financeira")));
      }
      if (!found) {
        System.out.println("     Nenhum cliente encontrado");
      }
    } catch (SQLException e) {
      JDBCUtilities.printSQLException(e);
    }
  }

  public static void main(String[] args) {
    if (args.length < 1) {
      System.err.println("Usage: java com.oracle.tutorial.jdbc.MyQueries <properties_file>");
      return;
    }
    String propertiesFile = args[0];

    try {
      var myJDBCUtilities = new JDBCUtilities(propertiesFile);

      try (Connection myConnection = myJDBCUtilities.getConnection()) {
        populateTable(myConnection, "clientes.tsv", "cliente",
            "nome_cliente, rua_cliente, cidade_cliente",
            new boolean[] {true, true, true});
        populateTable(myConnection, "contas.tsv", "conta",
            "numero_conta, nome_agencia, nome_cliente, saldo_conta",
            new boolean[] {false, true, true, false});
        populateTable(myConnection, "depositos.tsv", "deposito",
            "numero_deposito, numero_conta, nome_agencia, nome_cliente, data_deposito, saldo_deposito",
            new boolean[] {false, false, true, true, true, false});
        executeUpdate(myConnection, "TRUNCATE TABLE debito;"); // passo 21
        populateTable(myConnection, "debitos.tsv", "debito",
            "numero_debito, valor_debito, motivo_debito, data_debito, numero_conta, nome_agencia, nome_cliente",
            new boolean[] {false, false, false, true, false, true, true});

        getSaudeFinanceira(myConnection);
      }
    } catch (IOException e) {
      System.err.println("Problem reading properties file " + propertiesFile);
      e.printStackTrace();
    } catch (SQLException e) {
      JDBCUtilities.printSQLException(e);
    }
  }
}