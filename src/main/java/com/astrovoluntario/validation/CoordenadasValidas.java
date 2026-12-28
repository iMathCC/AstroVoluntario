package com.astrovoluntario.validation;

import com.astrovoluntario.dto.VoluntarioRequestDTO;
import jakarta.validation.Constraint;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import jakarta.validation.Payload;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/** Latitude de -90 a 90 e longitude de -180 a 180, as duas juntas ou nenhuma. NaN e infinito são recusados. */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
@Constraint(validatedBy = CoordenadasValidas.Validador.class)
public @interface CoordenadasValidas {

    String message() default "Coordenadas inválidas";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};

    class Validador implements ConstraintValidator<CoordenadasValidas, VoluntarioRequestDTO> {

        @Override
        public boolean isValid(VoluntarioRequestDTO dto, ConstraintValidatorContext contexto) {
            contexto.disableDefaultConstraintViolation();
            Double latitude = dto.getLatitude();
            Double longitude = dto.getLongitude();

            if ((latitude == null) != (longitude == null)) {
                return recusar(contexto, latitude == null ? "latitude" : "longitude",
                        "Latitude e longitude devem ser enviadas juntas");
            }
            boolean valida = true;
            if (foraDoLimite(latitude, 90)) {
                valida = recusar(contexto, "latitude", "Latitude deve estar entre -90 e 90");
            }
            if (foraDoLimite(longitude, 180)) {
                valida = recusar(contexto, "longitude", "Longitude deve estar entre -180 e 180");
            }
            return valida;
        }

        // Escrito como negação para que NaN, que falha em toda comparação, seja recusado
        private static boolean foraDoLimite(Double valor, double limite) {
            return valor != null && !(Math.abs(valor) <= limite);
        }

        private static boolean recusar(ConstraintValidatorContext contexto, String campo, String mensagem) {
            contexto.buildConstraintViolationWithTemplate(mensagem).addPropertyNode(campo).addConstraintViolation();
            return false;
        }
    }
}
