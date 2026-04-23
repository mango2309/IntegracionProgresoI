package com.saludvital.integration.route;

import com.saludvital.integration.processor.CsvValidationProcessor;
import org.apache.camel.Exchange;
import org.apache.camel.builder.RouteBuilder;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class FileTransferRoute extends RouteBuilder {

    @Value("${app.input.dir}")
    private String inputDir;

    @Value("${app.output.dir}")
    private String outputDir;

    @Value("${app.archive.dir}")
    private String archiveDir;

    @Value("${app.error.dir}")
    private String errorDir;

    @Value("${app.polling.delay}")
    private int pollingDelay;

    @Override
    public void configure() {

        // Manejo global de excepciones no controladas
        onException(Exception.class)
            .handled(true)
            .log("ERROR no controlado procesando ${header.CamelFileName}: ${exception.message}")
            .to("file:" + errorDir + "?fileName=error_${date:now:yyyy-MM-dd_HHmmss}_${header.CamelFileNameOnly}");

        // Ruta principal
        from("file:" + inputDir
                + "?include=.*\\.csv"
                + "&delete=true"
                + "&delay=" + pollingDelay
                + "&readLock=changed"
                + "&readLockCheckInterval=1000")
            .routeId("saludvital-file-transfer")
            .log("Archivo detectado: ${header.CamelFileName}")

            // Validacion
            .process(new CsvValidationProcessor())

            // Enrutamiento condicional segun resultado de validacion
            .choice()

                .when(header(CsvValidationProcessor.HEADER_VALIDATION_RESULT)
                        .isEqualTo(CsvValidationProcessor.RESULT_VALID))
                    .log("Procesando archivo valido: ${header.CamelFileName}")

                    // Copia a output para Facturacion
                    .to("file:" + outputDir + "?fileName=${header.CamelFileNameOnly}")
                    .log("Archivo enviado a output: ${header.CamelFileNameOnly}")

                    // Copia a archive con timestamp
                    .to("file:" + archiveDir
                            + "?fileName=pre_registros_${date:now:yyyy-MM-dd_HHmmss}.csv")
                    .log("Archivo archivado: pre_registros_${date:now:yyyy-MM-dd_HHmmss}.csv")

                .otherwise()
                    .log("Archivo invalido: ${header.CamelFileName} - Motivo: ${header.validationReason}")

                    // Mover a error con timestamp para trazabilidad
                    .to("file:" + errorDir
                            + "?fileName=error_${date:now:yyyy-MM-dd_HHmmss}_${header.CamelFileNameOnly}")
                    .log("Archivo movido a error: error_${date:now:yyyy-MM-dd_HHmmss}_${header.CamelFileNameOnly}")

            .end()
            .log("Procesamiento completado para: ${header.CamelFileName}");
    }
}
