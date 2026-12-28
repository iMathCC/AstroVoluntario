package com.astrovoluntario.service;

import com.astrovoluntario.exception.MuitasTentativasException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.DependsOn;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.time.Duration;
import java.util.HexFormat;

/**
 * Limita as tentativas de login por email + IP e por IP, em janelas fixas guardadas no PostgreSQL.
 */
@Service
@DependsOn("jwtService") // é ele que valida JWT_SECRET_KEY, com uma mensagem clara
public class LimiteDeLogin {

    // Uma só instrução: requisições simultâneas esperam na mesma linha, e cada uma recebe um número diferente
    private static final String CONTAR = """
            INSERT INTO tentativas_login AS t (chave, tentativas, expira_em)
            VALUES (?, 1, now() + ? * interval '1 second')
            ON CONFLICT (chave) DO UPDATE SET
                tentativas = CASE WHEN t.expira_em <= now() THEN 1 ELSE t.tentativas + 1 END,
                expira_em = CASE WHEN t.expira_em <= now() THEN excluded.expira_em ELSE t.expira_em END
            RETURNING tentativas, greatest(1, ceil(extract(epoch FROM expira_em - now())))::bigint AS espera
            """;

    // SKIP LOCKED: a limpeza nunca espera outro login
    private static final String APAGAR_VENCIDOS = """
            DELETE FROM tentativas_login WHERE chave IN (
                SELECT chave FROM tentativas_login WHERE expira_em <= now() LIMIT 100 FOR UPDATE SKIP LOCKED)
            """;

    private final JdbcTemplate jdbc;
    private final TransactionTemplate transacao;
    private final SecretKeySpec chave;
    private final int porPar;
    private final int porIp;
    private final long janelaEmSegundos;

    public LimiteDeLogin(JdbcTemplate jdbc, PlatformTransactionManager transacoes,
                         @Value("#{@variaveis.valorBruto('JWT_SECRET_KEY')}") String segredo,
                         @Value("${login.limite.por-par}") int porPar,
                         @Value("${login.limite.por-ip}") int porIp,
                         @Value("${login.limite.janela}") Duration janela) {
        if (porPar < 1 || porIp < 1 || janela.toSeconds() < 1) {
            throw new IllegalStateException("Os limites de login e a janela devem ser maiores que zero.");
        }
        this.jdbc = jdbc;
        this.transacao = new TransactionTemplate(transacoes);
        this.transacao.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        this.chave = new SecretKeySpec(segredo.getBytes(StandardCharsets.UTF_8), "HmacSHA256");
        this.porPar = porPar;
        this.porIp = porIp;
        this.janelaEmSegundos = janela.toSeconds();
    }

    /**
     * Conta a tentativa e confirma no banco antes de a senha ser conferida, para que a falha do login não a desfaça.
     * Uma tentativa recusada não é contada em nenhum dos dois limites. O email já deve vir em minúsculas, igual ao
     * usado na autenticação.
     */
    public void registrar(String email, String ip) {
        long espera = transacao.execute(status -> {
            // Sempre o par antes do IP, para duas requisições não travarem uma à outra
            long esperaTotal = Math.max(contar(chaveDoPar(email, ip), porPar), contar(resumo("ip", ip), porIp));
            if (esperaTotal > 0) {
                status.setRollbackOnly();
            } else {
                jdbc.update(APAGAR_VENCIDOS);
            }
            return esperaTotal;
        });
        if (espera > 0) {
            throw new MuitasTentativasException(espera);
        }
    }

    /** Login correto: zera só o par. O contador do IP continua. */
    public void zerarPar(String email, String ip) {
        jdbc.update("DELETE FROM tentativas_login WHERE chave = ?", chaveDoPar(email, ip));
    }

    /** Segundos até poder tentar de novo, ou 0 se a tentativa está dentro do limite. */
    private long contar(String chave, int limite) {
        return jdbc.queryForObject(CONTAR,
                (linha, n) -> linha.getInt("tentativas") > limite ? linha.getLong("espera") : 0L,
                chave, janelaEmSegundos);
    }

    private String chaveDoPar(String email, String ip) {
        return resumo("par", ip + "|" + email);
    }

    /** HMAC, e não um hash simples: sem a chave não dá para testar emails contra a tabela. */
    private String resumo(String tipo, String valor) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(chave);
            return HexFormat.of().formatHex(
                    mac.doFinal(("tentativa-login|" + tipo + "|" + valor).getBytes(StandardCharsets.UTF_8)));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("HmacSHA256 indisponível", e);
        }
    }
}
