/**
 * Programa simples para executar o ProcessadorPedidos fora dos testes.
 * Usa só a API pública que existe nas duas versões (processar e getUltimoTotal),
 * então pode ser compilado tanto com original/ quanto com revisado/ para comparar.
 *
 * Uso: veja a seção 2 do README.
 */
public class Demonstracao {

    public static void main(String[] args) {
        ProcessadorPedidos p = new ProcessadorPedidos();

        pedido(p, "VIP, R$ 200 no crédito em 3x", new double[]{120.0, 80.0}, "CREDITO", true, 3);
        pedido(p, "Sem itens (precos = null)", null, "PIX", false, 1);
        pedido(p, "Forma de pagamento nula", new double[]{999.0}, null, false, 1);
        pedido(p, "Preço negativo", new double[]{-5.0, 150.0}, "PIX", false, 1);
        pedido(p, "\"credito\" em minúsculo", new double[]{100.0}, "credito", false, 1);
        pedido(p, "0,10 + 0,20 no PIX", new double[]{0.1, 0.2}, "PIX", false, 1);
    }

    private static void pedido(ProcessadorPedidos p, String descricao, double[] precos,
                               String pagamento, boolean vip, int parcelas) {
        boolean aprovado = p.processar(precos, pagamento, vip, parcelas);
        System.out.printf("%-32s -> aprovado = %-5s | ultimoTotal = %s%n",
                descricao, aprovado, p.getUltimoTotal());
    }
}
