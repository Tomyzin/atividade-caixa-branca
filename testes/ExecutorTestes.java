import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.Map;

import org.junit.runner.Description;
import org.junit.runner.JUnitCore;
import org.junit.runner.Result;
import org.junit.runner.notification.Failure;
import org.junit.runner.notification.RunListener;

/**
 * Executor repetível dos testes JUnit 4 que imprime uma linha por caso
 * (ID, situação e motivo da falha), no formato usado como evidência no README.
 *
 * Uso: java ExecutorTestes <rotulo> <ClasseDeTeste>
 */
public class ExecutorTestes {

    public static void main(String[] args) throws Exception {
        String rotulo = args[0];
        Class<?> classe = Class.forName(args[1]);
        Map<String, String> resultados = new LinkedHashMap<>();

        JUnitCore core = new JUnitCore();
        core.addListener(new RunListener() {
            @Override public void testStarted(Description d) { resultados.put(d.getMethodName(), "PASSOU"); }
            @Override public void testFailure(Failure f) {
                String msg = f.getException().getClass().getSimpleName() + ": " + f.getMessage();
                resultados.put(f.getDescription().getMethodName(), "FALHOU  -> " + msg.replace('\n', ' '));
            }
        });

        System.out.println("=".repeat(100));
        System.out.println("Versão testada : " + rotulo);
        System.out.println("Classe de teste: " + classe.getName());
        System.out.println("Data/hora      : " + LocalDateTime.now().format(DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm:ss")));
        System.out.println("Java           : " + System.getProperty("java.version"));
        System.out.println("=".repeat(100));

        Result r = core.run(classe);

        resultados.forEach((teste, situacao) -> System.out.printf("%-60s %s%n", teste, situacao));
        System.out.println("-".repeat(100));
        System.out.printf("Executados: %d | Passaram: %d | Falharam: %d | Tempo: %d ms%n",
                r.getRunCount(), r.getRunCount() - r.getFailureCount(), r.getFailureCount(), r.getRunTime());
        System.out.println();
    }
}
