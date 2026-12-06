
package school.sptech.consumer;

import school.sptech.megusta.notificacao.AlertaEstoqueMensagem;

import java.math.BigDecimal;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

public final class MensagemFormatter {

    private static final Pattern EMAIL =
            Pattern.compile("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$");

    private static final DateTimeFormatter FORMATO_DATA =
            DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm:ss 'UTC'");

    private MensagemFormatter() {}

    public static String email(String value) {
        if (value == null)
            throw new IllegalArgumentException("E-mail inválido");

        String normalized = value.trim();

        if (normalized.isBlank()
                || normalized.length() > 254
                || !EMAIL.matcher(normalized).matches())
            throw new IllegalArgumentException("E-mail inválido");

        return normalized;
    }

    private static void validarAlertas(AlertaEstoqueMensagem m) {

        if (m == null || m.alertas() == null || m.alertas().isEmpty())
            throw new IllegalArgumentException("Alertas vazios");

        for (var a : m.alertas()) {
            if (a == null
                    || a.nome() == null
                    || a.nome().isBlank()
                    || a.codigoInsumo() == null
                    || a.qtdAtual() == null
                    || a.estoqueMinimo() == null
                    || !Double.isFinite(a.qtdAtual())
                    || !Double.isFinite(a.estoqueMinimo())
                    || a.qtdAtual() < 0
                    || a.estoqueMinimo() < 0)
                throw new IllegalArgumentException("Alerta inválido");
        }
    }

    public static String resumo(AlertaEstoqueMensagem m) {

        validarAlertas(m);

        String result = m.alertas().stream()
                .map(a -> limpar(a.nome())
                        + " (" + limpar(a.codigoInsumo()) + ")"
                        + ": atual " + numero(a.qtdAtual())
                        + ", mínimo " + numero(a.estoqueMinimo()))
                .collect(Collectors.joining("; "));

        if (result.length() > 800)
            throw new IllegalArgumentException(
                    "Resumo excede 800 caracteres; dividir no producer"
            );

        return result;
    }

    public static String corpoEmail(AlertaEstoqueMensagem m) {

        validarAlertas(m);

        StringBuilder corpo = new StringBuilder();

        corpo.append("""
                ========================================
                ALERTA DE ESTOQUE BAIXO - MEGUSTA
                ========================================

                O sistema identificou item(ns) abaixo do estoque mínimo.
                Recomendamos reposição o quanto antes para evitar falta no atendimento.

                """);

        int contador = 1;

        for (var a : m.alertas()) {

            BigDecimal deficit = BigDecimal.valueOf(a.estoqueMinimo())
                    .subtract(BigDecimal.valueOf(a.qtdAtual()))
                    .max(BigDecimal.ZERO);

            String deficitFormatado = deficit
                    .stripTrailingZeros()
                    .toPlainString()
                    .replace('.', ',');

            corpo.append("----------------------------------------\n");

            corpo.append("ITEM ")
                    .append(contador++)
                    .append(": ")
                    .append(limpar(a.nome()))
                    .append("\n");

            corpo.append("----------------------------------------\n");

            corpo.append("Código:          ")
                    .append(limpar(a.codigoInsumo()))
                    .append("\n");

            corpo.append("Qtd. atual:      ")
                    .append(numero(a.qtdAtual()))
                    .append("\n");

            corpo.append("Estoque mínimo:  ")
                    .append(numero(a.estoqueMinimo()))
                    .append("\n");

            corpo.append("Déficit:         ")
                    .append(deficitFormatado)
                    .append(" unidade(s)\n");

            corpo.append("Ação sugerida:   repor pelo menos ")
                    .append(deficitFormatado)
                    .append(" unidade(s)\n\n");
        }

        corpo.append("----------------------------------------\n");
        corpo.append("RESUMO DO ALERTA\n");
        corpo.append("----------------------------------------\n");

        corpo.append("Itens em alerta: ")
                .append(m.alertas().size())
                .append("\n");

        corpo.append("Gerado em:       ")
                .append(ZonedDateTime.now(ZoneOffset.UTC)
                        .format(FORMATO_DATA))
                .append("\n\n");

        corpo.append("--\n");
        corpo.append("Mensagem automática do sistema MeGusta.\n");
        corpo.append("Não responda este e-mail.");

        return corpo.toString();
    }

    private static String limpar(String s) {
        return s.replaceAll("\\s+", " ").trim();
    }

    private static String numero(Double n) {
        return BigDecimal.valueOf(n)
                .stripTrailingZeros()
                .toPlainString()
                .replace('.', ',');
    }
}
