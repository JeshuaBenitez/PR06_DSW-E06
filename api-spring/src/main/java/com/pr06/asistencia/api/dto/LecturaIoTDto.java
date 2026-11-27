package com.pr06.asistencia.api.dto;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import javax.validation.constraints.*;

public class LecturaIoTDto {
    @NotNull @Min(1) public Integer idDispositivo;
    @NotNull @Min(1) public Integer idSesion;
    @NotNull public OffsetDateTime fechaHora;
    @NotBlank @Size(max = 20) public String variable;
    @NotBlank @Size(max = 20) public String unidad;
    @NotNull @DecimalMin("0") @DecimalMax("100") public BigDecimal valor;
    @NotBlank @Size(max = 30) public String origen;
}
