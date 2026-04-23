package com.saludvital.integration.processor;

import org.apache.camel.Exchange;
import org.apache.camel.Processor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.Arrays;
import java.util.Set;
import java.util.regex.Pattern;

@Component
public class CsvValidationProcessor implements Processor {

    private static final Logger log = LoggerFactory.getLogger(CsvValidationProcessor.class);

    public static final String HEADER_VALIDATION_RESULT = "validationResult";
    public static final String HEADER_VALIDATION_REASON = "validationReason";
    public static final String RESULT_VALID = "VALID";
    public static final String RESULT_INVALID = "INVALID";

    private static final String EXPECTED_HEADER = "patient_id,full_name,appointment_date,insurance_code";
    private static final Pattern DATE_PATTERN = Pattern.compile("^\\d{4}-\\d{2}-\\d{2}$");
    private static final Set<String> VALID_INSURANCE_CODES = Set.of("IESS", "PRIVADO", "NINGUNO");

    @Override
    public void process(Exchange exchange) {
        String fileName = exchange.getIn().getHeader(Exchange.FILE_NAME, String.class);
        String body = exchange.getIn().getBody(String.class);

        log.debug("Iniciando validacion del archivo: {}", fileName);

        CsvValidationResult result = validate(body, fileName);

        if (result.isValid()) {
            exchange.getIn().setHeader(HEADER_VALIDATION_RESULT, RESULT_VALID);
            log.info("[VALIDO] {} - todas las filas cumplen las reglas de validacion", fileName);
        } else {
            exchange.getIn().setHeader(HEADER_VALIDATION_RESULT, RESULT_INVALID);
            exchange.getIn().setHeader(HEADER_VALIDATION_REASON, result.getReason());
            log.warn("[INVALIDO] {} - motivo: {}", fileName, result.getReason());
        }
    }

    private CsvValidationResult validate(String body, String fileName) {
        if (body == null || body.isBlank()) {
            return CsvValidationResult.fail("El archivo esta vacio");
        }

        String[] lines = body.lines()
                .map(String::trim)
                .filter(l -> !l.isEmpty())
                .toArray(String[]::new);

        if (lines.length == 0) {
            return CsvValidationResult.fail("El archivo no contiene lineas");
        }

        String header = lines[0];
        if (!EXPECTED_HEADER.equals(header)) {
            return CsvValidationResult.fail(
                "Encabezado incorrecto. Esperado: [" + EXPECTED_HEADER + "] - Encontrado: [" + header + "]"
            );
        }

        if (lines.length == 1) {
            return CsvValidationResult.fail("El archivo no contiene registros de datos (solo encabezado)");
        }

        for (int i = 1; i < lines.length; i++) {
            int rowNumber = i;
            String line = lines[i];
            String[] fields = line.split(",", -1);

            if (fields.length != 4) {
                return CsvValidationResult.fail(
                    "Fila " + rowNumber + ": se esperaban 4 columnas, se encontraron " + fields.length
                );
            }

            String patientId = fields[0].trim();
            String fullName = fields[1].trim();
            String appointmentDate = fields[2].trim();
            String insuranceCode = fields[3].trim();

            if (patientId.isEmpty()) {
                return CsvValidationResult.fail("Fila " + rowNumber + ": patient_id esta vacio");
            }
            if (fullName.isEmpty()) {
                return CsvValidationResult.fail("Fila " + rowNumber + ": full_name esta vacio");
            }
            if (appointmentDate.isEmpty()) {
                return CsvValidationResult.fail("Fila " + rowNumber + ": appointment_date esta vacio");
            }
            if (insuranceCode.isEmpty()) {
                return CsvValidationResult.fail("Fila " + rowNumber + ": insurance_code esta vacio");
            }

            if (!DATE_PATTERN.matcher(appointmentDate).matches()) {
                return CsvValidationResult.fail(
                    "Fila " + rowNumber + ": appointment_date [" + appointmentDate + "] no cumple formato YYYY-MM-DD"
                );
            }

            if (!VALID_INSURANCE_CODES.contains(insuranceCode)) {
                return CsvValidationResult.fail(
                    "Fila " + rowNumber + ": insurance_code [" + insuranceCode + "] no es valido. Valores aceptados: IESS, PRIVADO, NINGUNO"
                );
            }
        }

        return CsvValidationResult.ok();
    }
}
