package com.astrovoluntario.integration;

import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.FlywayException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;

/** Migrations novas sobre um banco que parou na V8, em um banco separado para cada teste. */
class MigracaoTest extends IntegrationTest {

    private DriverManagerDataSource banco;
    private JdbcTemplate sql;

    @BeforeEach
    void bancoNaV8() {
        String nome = "mig_" + UUID.randomUUID().toString().replace("-", "");
        jdbc.execute("CREATE DATABASE " + nome);
        banco = new DriverManagerDataSource(POSTGRES.getJdbcUrl().replace("/" + POSTGRES.getDatabaseName(), "/" + nome),
                POSTGRES.getUsername(), POSTGRES.getPassword());
        sql = new JdbcTemplate(banco);
        Flyway.configure().dataSource(banco).target("8").load().migrate();
    }

    @Test
    void migraBancoComDadosSemAlteraLos() {
        conta("Ana@Teste.com", "VOLUNTARIO");
        conta("ong@teste.com", "ONG");
        conta("admin@teste.com", "ADMIN");
        List<Map<String, Object>> antes = contas();

        migrar();

        assertThat(contas()).isEqualTo(antes);
        assertThat(versoes()).isEqualTo(13);
    }

    @Test
    void contasQueSoDiferemEmMaiusculasInterrompemSemAlterarNada() {
        conta("Ana@Teste.com", "VOLUNTARIO");
        conta("ana@teste.com", "VOLUNTARIO");

        verificarInterrupcao("1 email(s) com mais de uma conta");
    }

    @Test
    void papelDesconhecidoInterrompeAV10() {
        conta("ana@teste.com", "USER");
        List<Map<String, Object>> antes = contas();

        FlywayException erro = catchThrowableOfType(FlywayException.class, this::migrar);

        assertThat(erro).hasMessageContaining("1 conta(s) com papel diferente").hasMessageNotContaining("ana@teste.com");
        assertThat(contas()).isEqualTo(antes);
        assertThat(versoes()).isEqualTo(9);
    }

    @Test
    void soOIndiceDaRestricaoUniqueFicaEmUserId() {
        migrar();

        assertThat(sql.queryForList("SELECT indexname FROM pg_indexes WHERE tablename = 'voluntarios' "
                + "AND indexdef LIKE '%(user_id)%'", String.class)).containsExactly("voluntarios_user_id_key");
    }

    private void verificarInterrupcao(String mensagem) {
        List<Map<String, Object>> antes = contas();

        FlywayException erro = catchThrowableOfType(FlywayException.class, this::migrar);

        assertThat(erro).hasMessageContaining(mensagem);
        assertThat(erro.getMessage()).doesNotContainIgnoringCase("ana@teste.com");
        assertThat(contas()).isEqualTo(antes);
        assertThat(versoes()).isEqualTo(8);
        assertThat(sql.queryForObject("SELECT count(*) FROM pg_indexes WHERE indexname = 'ux_users_email_lower'",
                Integer.class)).isZero();
    }

    private void migrar() {
        Flyway.configure().dataSource(banco).load().migrate();
    }

    private void conta(String email, String role) {
        sql.update("INSERT INTO users (nome, email, senha, role) VALUES ('Conta', ?, 'hash', ?)", email, role);
    }

    private List<Map<String, Object>> contas() {
        return sql.queryForList("SELECT id, nome, email, senha, role FROM users ORDER BY id");
    }

    private int versoes() {
        return sql.queryForObject("SELECT count(*) FROM flyway_schema_history", Integer.class);
    }
}
