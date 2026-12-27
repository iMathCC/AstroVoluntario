package com.astrovoluntario.exception;

import org.springframework.core.NestedExceptionUtils;
import org.springframework.dao.DataIntegrityViolationException;

import java.sql.SQLException;

/** Classifica violações pelo SQLState do PostgreSQL. */
public final class ErroDeBanco {

    private ErroDeBanco() {
    }

    public static boolean duplicidade(DataIntegrityViolationException e) {
        return "23505".equals(sqlState(e));
    }

    /** Classe 22: valor que o banco não aceita, como texto com caractere nulo. */
    public static boolean valorInvalido(DataIntegrityViolationException e) {
        return sqlState(e).startsWith("22");
    }

    private static String sqlState(DataIntegrityViolationException e) {
        return NestedExceptionUtils.getMostSpecificCause(e) instanceof SQLException sql && sql.getSQLState() != null
                ? sql.getSQLState() : "";
    }
}
