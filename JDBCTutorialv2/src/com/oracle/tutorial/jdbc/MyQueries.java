package com.oracle.tutorial.jdbc;

import java.io.BufferedReader;
import java.io.FileReader;
import java.io.IOException;
import java.sql.BatchUpdateException;
import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.InputMismatchException;
import java.util.Scanner;
import java.sql.Date;

public class MyQueries {
  Connection con;
  JDBCUtilities settings;
  public MyQueries(Connection connArg, JDBCUtilities settingsArg) {
    this.con = connArg;
    this.settings = settingsArg;
  }

  // T04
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

  //T04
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

  // T04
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

  //Subtarefa 2
  public static void recuperarContas(Connection con) {
    String query = "SELECT numero_conta, nome_agencia, saldo_conta FROM conta";

    // try-with-resources garante o fechamento automatico de pstmt e rs
    try (PreparedStatement pstmt = con.prepareStatement(query);
         ResultSet rs = pstmt.executeQuery()) {

        System.out.println("Contas da Instituicao Bancaria:");
        System.out.println("---------------------------------");

        while (rs.next()) {
            // Acesso por nome da coluna (MAIS RECOMENDADO e robusto)
            int numeroConta = rs.getInt("numero_conta");
            String nomeAgencia = rs.getString("nome_agencia");
            double saldo = rs.getDouble("saldo_conta");

            System.out.printf("Conta: %d, Agencia: %s, Saldo: %.2f%n",
                              numeroConta, nomeAgencia, saldo);

            // Acesso por indice numerico (fragil a mudancas na query SQL)
            // int numeroContaIdx = rs.getInt(1);
            // String nomeAgenciaIdx = rs.getString(2);
            // System.out.printf("(Via Indice: Conta: %d, Agencia: %s)%n",
            //                   numeroContaIdx, nomeAgenciaIdx);
        }
        System.out.println("---------------------------------");

    } catch (SQLException e) {
      JDBCUtilities.printSQLException(e);
    }
  }

  // SubTarefa 3
  // por nome/alias (usarIndice = false) ou por indice numerico (usarIndice = true)
  public static void recuperarTotaisPorCliente(Connection con, boolean usarIndice) {
    String query = """
        SELECT cl.nome_cliente,
               COALESCE(dep.total, 0) AS total_depositos,
               COALESCE(deb.total, 0) AS total_debitos,
               COALESCE(emp.total, 0) AS total_emprestimos
        FROM cliente cl
        LEFT JOIN (SELECT nome_cliente, SUM(saldo_deposito) AS total
                   FROM deposito GROUP BY nome_cliente) dep ON dep.nome_cliente = cl.nome_cliente
        LEFT JOIN (SELECT nome_cliente, SUM(valor_debito) AS total
                   FROM debito GROUP BY nome_cliente) deb ON deb.nome_cliente = cl.nome_cliente
        LEFT JOIN (SELECT nome_cliente, SUM(valor_emprestimo) AS total
                   FROM emprestimo GROUP BY nome_cliente) emp ON emp.nome_cliente = cl.nome_cliente
        ORDER BY cl.nome_cliente
        """;

    try (PreparedStatement pstmt = con.prepareStatement(query);
         ResultSet rs = pstmt.executeQuery()) {

      System.out.println(usarIndice ? "\n--- Acesso por indice ---" : "\n--- Acesso por alias ---");
      System.out.printf("%-35s %12s %12s %12s%n", "CLIENTE", "DEPOSITOS", "DEBITOS", "EMPRESTIMOS");

      while (rs.next()) {
        String nome;
        double dep, deb, emp;
        if (usarIndice) {
          // depende da ordem das colunas no SELECT
          nome = rs.getString(1);
          dep = rs.getDouble(2);
          deb = rs.getDouble(3);
          emp = rs.getDouble(4);
        } else {
          // nome do campo (nome_cliente) e aliases definidos com AS
          nome = rs.getString("nome_cliente");
          dep = rs.getDouble("total_depositos");
          deb = rs.getDouble("total_debitos");
          emp = rs.getDouble("total_emprestimos");
        }
        System.out.printf("%-35s %12.2f %12.2f %12.2f%n", nome, dep, deb, emp);
      }
    } catch (SQLException e) {
      JDBCUtilities.printSQLException(e);
    }
  }

  //Subtarefa 4
  public static void verificarHoldability(Connection conn) throws SQLException {
    DatabaseMetaData dbMetaData = conn.getMetaData();

    System.out.println("\n--- Verificando Holdability ---");
    System.out.println("Valor de ResultSet.HOLD_CURSORS_OVER_COMMIT: " + ResultSet.HOLD_CURSORS_OVER_COMMIT);
    System.out.println("Valor de ResultSet.CLOSE_CURSORS_AT_COMMIT: " + ResultSet.CLOSE_CURSORS_AT_COMMIT);
    System.out.println("Holdability padrao do ResultSet via Driver/DB: " + dbMetaData.getResultSetHoldability());

    boolean supportsHold = dbMetaData.supportsResultSetHoldability(ResultSet.HOLD_CURSORS_OVER_COMMIT);
    System.out.println("Suporta HOLD_CURSORS_OVER_COMMIT? " + supportsHold);

    boolean supportsClose = dbMetaData.supportsResultSetHoldability(ResultSet.CLOSE_CURSORS_AT_COMMIT);
    System.out.println("Suporta CLOSE_CURSORS_AT_COMMIT? " + supportsClose);
    System.out.println("-----------------------------");
  }

  //Subtarefa 5
  public static void verificarConcorrencia(Connection conn) throws SQLException {
    DatabaseMetaData dbMetaData = conn.getMetaData();
    boolean supported;

    System.out.println("\n--- Verificando Tipo x Concorrencia ---");

    supported = dbMetaData.supportsResultSetConcurrency(
                           ResultSet.TYPE_FORWARD_ONLY,
                           ResultSet.CONCUR_READ_ONLY);
    System.out.println("Suporta FORWARD_ONLY com CONCUR_READ_ONLY? " + supported);

    supported = dbMetaData.supportsResultSetConcurrency(
                           ResultSet.TYPE_FORWARD_ONLY,
                           ResultSet.CONCUR_UPDATABLE);
    System.out.println("Suporta FORWARD_ONLY com CONCUR_UPDATABLE? " + supported);

    supported = dbMetaData.supportsResultSetConcurrency(
                           ResultSet.TYPE_SCROLL_INSENSITIVE,
                           ResultSet.CONCUR_READ_ONLY);
    System.out.println("Suporta SCROLL_INSENSITIVE com CONCUR_READ_ONLY? " + supported);

    supported = dbMetaData.supportsResultSetConcurrency(
                           ResultSet.TYPE_SCROLL_INSENSITIVE,
                           ResultSet.CONCUR_UPDATABLE);
    System.out.println("Suporta SCROLL_INSENSITIVE com CONCUR_UPDATABLE? " + supported);

    supported = dbMetaData.supportsResultSetConcurrency(
                           ResultSet.TYPE_SCROLL_SENSITIVE,
                           ResultSet.CONCUR_READ_ONLY);
    System.out.println("Suporta SCROLL_SENSITIVE com CONCUR_READ_ONLY? " + supported);

    supported = dbMetaData.supportsResultSetConcurrency(
                           ResultSet.TYPE_SCROLL_SENSITIVE,
                           ResultSet.CONCUR_UPDATABLE);
    System.out.println("Suporta SCROLL_SENSITIVE com CONCUR_UPDATABLE? " + supported);

    System.out.println("-----------------------------");
  }

  // codigo subtarefa 6 com erro
  public static void tentativaModificarSaldoComErro(Connection con) throws SQLException {
    String query = "SELECT numero_conta, saldo_conta FROM CONTA WHERE nome_agencia = ?";

    try (PreparedStatement pstmt = con.prepareStatement(query,
                                          ResultSet.TYPE_SCROLL_SENSITIVE,
                                          ResultSet.CONCUR_READ_ONLY)) {

      pstmt.setString(1, "Central");
      ResultSet uprs = pstmt.executeQuery();

      System.out.println("\n--- Atualizar saldos ---");
      while (uprs.next()) {
        double saldoAtual = uprs.getDouble("saldo_conta");
        double novoSaldo = saldoAtual * 1.005;

        System.out.printf("Conta %d: Saldo atual %.2f. atualizado para %.2f%n",
                          uprs.getInt("numero_conta"), saldoAtual, novoSaldo);
        uprs.updateDouble("saldo_conta", novoSaldo);
        uprs.updateRow();
      }
      System.out.println("-----------------------------------------------------------");

    } catch (SQLException e) {
      System.err.println("Erro SQL esperado ao tentar atualizar");
      System.err.println("SQL State: " + e.getSQLState());
      System.err.println("Message: " + e.getMessage());
    }
  }

  // Subtarefa 6 corrigida
  public static void modificarSaldo(Connection con) throws SQLException {
    // correcao: a chave de conta e composta
    String query = "SELECT numero_conta, nome_agencia, nome_cliente, saldo_conta FROM CONTA WHERE nome_agencia = ?";

    // correcao: pela questao 5, SCROLL_SENSITIVE nao e suportado e READ_ONLY impede updateRow
    try (PreparedStatement pstmt = con.prepareStatement(query,
                                          ResultSet.TYPE_SCROLL_INSENSITIVE,
                                          ResultSet.CONCUR_UPDATABLE)) {

      pstmt.setString(1, "Central");
      ResultSet uprs = pstmt.executeQuery();

      System.out.println("\n--- Atualizar saldos ---");
      while (uprs.next()) {
        double saldoAtual = uprs.getDouble("saldo_conta");
        double novoSaldo = saldoAtual * 1.005;

        System.out.printf("Conta %d: Saldo atual %.2f. atualizado para %.2f%n",
                          uprs.getInt("numero_conta"), saldoAtual, novoSaldo);
        uprs.updateDouble("saldo_conta", novoSaldo);
        uprs.updateRow();
      }
      System.out.println("-----------------------------------------------------------");

    } catch (SQLException e) {
      JDBCUtilities.printSQLException(e);
    }
  }

  // SubTarefa 7
  public static void aplicarJurosPoupanca(Connection con) throws SQLException {
    String query = "SELECT numero_deposito, saldo_deposito FROM DEPOSITO WHERE nome_agencia = ?";

    try (PreparedStatement pstmt = con.prepareStatement(query,
                                          ResultSet.TYPE_SCROLL_INSENSITIVE,
                                          ResultSet.CONCUR_UPDATABLE)) {

      pstmt.setString(1, "Central");
      ResultSet uprs = pstmt.executeQuery();

      System.out.println("\n--- Aplicar juros de poupanca ---");
      while (uprs.next()) {
        double valorAtual = uprs.getDouble("saldo_deposito");
        double novoValor = valorAtual * 1.005;

        System.out.printf("Deposito %d: Valor atual %.2f. atualizado para %.2f%n",
                          uprs.getInt("numero_deposito"), valorAtual, novoValor);
        uprs.updateDouble("saldo_deposito", novoValor);
        uprs.updateRow();
      }
      System.out.println("-----------------------------------------------------------");

    } catch (SQLException e) {
      JDBCUtilities.printSQLException(e);
    }
  }

  // SubTarefa 8
  public static void aplicarJurosPoupancaTeclado(Connection con, Scanner in) throws SQLException {
    double multiplicador = 1.0;
    boolean inputValido = false;

    while (!inputValido) {
      System.out.print("Digite o multiplicador como um numero real (Ex.: 0.5% = 1.005): ");
      try {
        multiplicador = in.nextDouble();
        if (multiplicador < 0) {
          System.out.println("Multiplicador nao pode ser negativo. Tente novamente.");
        } else {
          inputValido = true;
        }
      } catch (InputMismatchException e) {
        System.out.println("Entrada invalida. Por favor, digite um numero (use virgula ou ponto como separador decimal conforme seu sistema).");
        in.next();
      }
    }

    String query = "SELECT numero_deposito, saldo_deposito FROM DEPOSITO WHERE nome_agencia = ?";

    try (PreparedStatement pstmt = con.prepareStatement(query,
                                          ResultSet.TYPE_SCROLL_INSENSITIVE,
                                          ResultSet.CONCUR_UPDATABLE)) {

      pstmt.setString(1, "Central");
      ResultSet uprs = pstmt.executeQuery();

      System.out.println("\n--- Aplicar juros de poupanca (multiplicador " + multiplicador + ") ---");
      while (uprs.next()) {
        double valorAtual = uprs.getDouble("saldo_deposito");
        double novoValor = valorAtual * multiplicador;

        System.out.printf("Deposito %d: Valor atual %.2f. atualizado para %.2f%n",
                          uprs.getInt("numero_deposito"), valorAtual, novoValor);
        uprs.updateDouble("saldo_deposito", novoValor);
        uprs.updateRow();
      }
      System.out.println("-----------------------------------------------------------");

    } catch (SQLException e) {
      JDBCUtilities.printSQLException(e);
    }
  }

  // SubTarefa 9
  public static void populateDebitoBatch(Connection con, String fileName) throws SQLException {
    String sql = "INSERT INTO DEBITO (numero_debito, valor_debito, motivo_debito, data_debito, "
               + "numero_conta, nome_agencia, nome_cliente) VALUES (?, ?, ?, ?, ?, ?, ?)";

    // SQLite nao tem tipo DATE
    boolean isSQLite = con.getMetaData().getDatabaseProductName().equalsIgnoreCase("SQLite");

    con.setAutoCommit(false);
    try (BufferedReader reader = new BufferedReader(new FileReader(fileName));
         PreparedStatement pstmt = con.prepareStatement(sql)) {

      String line = reader.readLine();
      while ((line = reader.readLine()) != null) {
        String[] values = line.split("\t");
        pstmt.setInt(1, Integer.parseInt(values[0]));
        pstmt.setDouble(2, Double.parseDouble(values[1]));
        pstmt.setInt(3, Integer.parseInt(values[2]));
        if (isSQLite) {
          pstmt.setString(4, values[3]);
        } else {
          pstmt.setDate(4, Date.valueOf(values[3]));
        }
        pstmt.setInt(5, Integer.parseInt(values[4]));
        pstmt.setString(6, values[5]);
        pstmt.setString(7, values[6]);
        pstmt.addBatch();
      }

      int[] updateCounts = pstmt.executeBatch();
      con.commit();
      System.out.println("Batch executado: " + updateCounts.length + " linhas inseridas em DEBITO.");

    } catch (BatchUpdateException e) {
      JDBCUtilities.printBatchUpdateException(e);
      JDBCUtilities.printSQLException(e);
      con.rollback();
      System.out.println("Rollback executado.");
    } catch (SQLException e) {
      JDBCUtilities.printSQLException(e);
      con.rollback();
      System.out.println("Rollback executado.");
    } catch (IOException e) {
      System.err.println("Erro ao ler o arquivo " + fileName + ": " + e.getMessage());
      con.rollback();
    } finally {
      con.setAutoCommit(true);
    }
  }

  // SubTarefa 10
  public static void insertRow(Connection con) throws SQLException {
    int[] numeros = {2000, 2001, 2002};
    double[] valores = {150.00, 200.00, 500.00};
    int[] motivos = {1, 2, 3};
    String data_debito = "2014-01-23";
    int[] contas = {46248, 26892, 70044};
    String[] agencias = {"UFU", "Glória", "Cidade Jardim"};
    String[] clientes = {"Carla Soares Sousa", "Carolina Soares Souza", "Eurides Alves da Silva"};

    try (Statement stmt = con.createStatement(ResultSet.TYPE_SCROLL_INSENSITIVE,
                                              ResultSet.CONCUR_UPDATABLE);
         ResultSet uprs = stmt.executeQuery("SELECT * FROM DEBITO")) {

      for (int i = 0; i < numeros.length; i++) {
        uprs.moveToInsertRow();
        uprs.updateInt("numero_debito", numeros[i]);
        uprs.updateDouble("valor_debito", valores[i]);
        uprs.updateInt("motivo_debito", motivos[i]);
        uprs.updateDate("data_debito", Date.valueOf(data_debito));
        uprs.updateInt("numero_conta", contas[i]);
        uprs.updateString("nome_agencia", agencias[i]);
        uprs.updateString("nome_cliente", clientes[i]);
        uprs.insertRow();
        uprs.beforeFirst();
        System.out.println("Debito " + numeros[i] + " inserido.");
      }

    } catch (SQLException e) {
      JDBCUtilities.printSQLException(e);
    }
  }

  // Menu de execuao
  private static void exibirMenu() {
    System.out.println("\n========== T05 - Recuperando e modificando valores ==========");
    System.out.println(" 1 - SubTarefa 2: listar contas");
    System.out.println(" 2 - SubTarefas 1 e 3: totais por cliente (acesso por alias)");
    System.out.println(" 3 - SubTarefas 1 e 3: totais por cliente (acesso por indice)");
    System.out.println(" 4 - SubTarefa 4: holdability");
    System.out.println(" 5 - SubTarefa 5: tipo x concorrencia");
    System.out.println(" 6 - SubTarefa 6: modificar saldo (codigo com erro)");
    System.out.println(" 7 - SubTarefa 6: modificar saldo (corrigido)");
    System.out.println(" 8 - SubTarefa 7: juros de poupanca (0.5%)");
    System.out.println(" 9 - SubTarefa 8: juros de poupanca (multiplicador do teclado)");
    System.out.println("10 - SubTarefa 9: inserir debitos em batch");
    System.out.println("11 - SubTarefa 10: inserir debitos via ResultSet atualizavel");
    System.out.println(" ESC, q ou Q - sair");
    System.out.print("Opcao: ");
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
        Scanner in = new Scanner(System.in);
        boolean continuar = true;

        while (continuar) {
          exibirMenu();
          if (!in.hasNext()) break;

          int opcao;
          try {
            opcao = Integer.parseInt(in.next());
          } catch (NumberFormatException e) {
            opcao = -1; // pra encerrar o progrma
          }

          try {
            switch (opcao) {
              case 1 -> recuperarContas(myConnection);
              case 2 -> recuperarTotaisPorCliente(myConnection, false);
              case 3 -> recuperarTotaisPorCliente(myConnection, true);
              case 4 -> verificarHoldability(myConnection);
              case 5 -> verificarConcorrencia(myConnection);
              case 6 -> tentativaModificarSaldoComErro(myConnection);
              case 7 -> modificarSaldo(myConnection);
              case 8 -> aplicarJurosPoupanca(myConnection);
              case 9 -> aplicarJurosPoupancaTeclado(myConnection, in);
              case 10 -> populateDebitoBatch(myConnection, "debitos_batch.tsv");
              case 11 -> insertRow(myConnection);
              default -> continuar = false;
            }
          } catch (SQLException e) {
            JDBCUtilities.printSQLException(e);
          }
        }
        System.out.println("Programa encerrado.");
      }
    } catch (IOException e) {
      System.err.println("Problem reading properties file " + propertiesFile);
      e.printStackTrace();
    } catch (SQLException e) {
      JDBCUtilities.printSQLException(e);
    }
  }
}