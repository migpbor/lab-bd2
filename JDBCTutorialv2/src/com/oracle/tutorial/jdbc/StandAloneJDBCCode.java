import java.util.Properties;    // Objeto genérico que armazena propriedades com usuário e senha
import java.sql.DriverManager;  // Objeto que criará a conexão do sistema de banco de dados
import java.sql.Connection;     // Objeto que armazenará o objeto de conexão ao banco de dados
import java.sql.Statement;      // Objeto para disparar um comando para o SGBD
import java.sql.ResultSet;      // Objeto que armazenará as tuplas resultantes de um comando SQL
import java.sql.SQLException;   // Objeto para capturar eventos de erro no acesso ao banco de dados

public class StandAloneJDBCCode {

    public static Connection getConnection(String dbms) {
        Connection con = null;
        String currentUrlString = null;
        Properties connectionProps = new Properties();

        try {
            if (dbms.equalsIgnoreCase("PostgreSQL")) {
                // Ajuste usuário, senha, porta e nome do banco conforme sua configuração
                connectionProps.put("user", "postgres");
                connectionProps.put("password", "postgres");
                currentUrlString = "jdbc:postgresql://localhost:5432/IB2";
                con = DriverManager.getConnection(currentUrlString, connectionProps);

            } else if (dbms.equalsIgnoreCase("SQLite")) {
                // Ajuste o caminho para o arquivo do banco SQLite IB2
                currentUrlString = "jdbc:sqlite:/home/miguel/Projects/university/lab-bd2/JDBCTutorialv2/ib2.db";
                con = DriverManager.getConnection(currentUrlString);

            } else {
                System.err.println("SGBD inválido. Use 'PostgreSQL' ou 'SQLite'.");
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }

        return con;
    }

    public static void myquery(Connection con) throws SQLException {
        if (con == null) {
            System.err.println("Falha ao estabelecer conexão com o banco de dados.");
            return;
        }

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

        try (Statement stmt = con.createStatement();
             ResultSet rs = stmt.executeQuery(query)) {

            int columnCount = rs.getMetaData().getColumnCount();
            System.out.println("Resultado da consulta (Saúde Financeira - IB2):");

            while (rs.next()) {
                StringBuilder row = new StringBuilder();
                for (int i = 1; i <= columnCount; i++) {
                    String colName = rs.getMetaData().getColumnName(i);
                    String val = rs.getString(i);
                    row.append(colName).append(": ").append(val);
                    if (i < columnCount) {
                        row.append(" | ");
                    }
                }
                System.out.println(row.toString());
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
    }

    public static void main(String[] args) {
        if (args.length == 0) {
            System.err.println("No arguments. Informe 'PostgreSQL' ou 'SQLite'.");
            return;
        }

        String dbms = args[0];

        try (Connection myConnection = StandAloneJDBCCode.getConnection(dbms)) {
            if (myConnection != null) {
                StandAloneJDBCCode.myquery(myConnection);
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
    }
}

