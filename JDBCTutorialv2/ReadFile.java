import java.io.BufferedReader;
import java.io.FileReader;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.stream.Stream;

public class ReadFile{
    public static void main(String[] args) {
        String fileName = "debitos.tsv";
        processFile(fileName);
    }
    public static void processFile(String fileName) {
        try (BufferedReader reader = new BufferedReader(new FileReader(fileName))) {
            String line;
            while ((line = reader.readLine()) != null) {
                String[] values = line.split("\t");
                if (values.length == 7) {
                    System.out.println("<<");
                    for (String value : values) {
                        System.out.println(value);
                    }
                    System.out.println(">>");
                    String insertSql = "INSERT INTO debito (numero_debito, valor_debito, motivo_debito, data_debito, numero_conta, nome_agencia, nome_cliente) VALUES (?, ?, ?, ?, ?, ?, ?);";
                    System.out.println(insertSql);
                    System.out.println("\n");
                }
            }
        } catch (IOException e) {
            System.err.println("Erro ao ler o arquivo: " + e.getMessage());
        }
    }
}