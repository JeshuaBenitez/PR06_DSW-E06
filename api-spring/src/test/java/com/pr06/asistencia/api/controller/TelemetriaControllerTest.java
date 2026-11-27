package com.pr06.asistencia.api.controller;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.pr06.asistencia.api.config.BasicAuthenticationEntryPoint;
import com.pr06.asistencia.api.config.SecurityConfig;
import com.pr06.asistencia.api.dto.LecturaIoTRespuesta;
import com.pr06.asistencia.api.exception.ApiExceptionHandler;
import com.pr06.asistencia.api.service.TelemetriaService;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.Collections;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(TelemetriaController.class)
@Import({ApiExceptionHandler.class, SecurityConfig.class, BasicAuthenticationEntryPoint.class})
@TestPropertySource(properties={"pr06.security.username=operador-prueba", "pr06.security.password=clave-prueba-segura", "pr06.security.consultor.username=consultor-prueba", "pr06.security.consultor.password=consultor-clave-prueba"})
class TelemetriaControllerTest {
    @Autowired MockMvc mvc;
    @MockBean TelemetriaService service;

    @Test void rechazaCadenasQueExcedenColumnasYValoresFueraDeRango() throws Exception {
        String[] cuerpos = {
            solicitud("A".repeat(21), "personas", "SIMULADOR_HTTP", 26),
            solicitud("AFORO", "A".repeat(21), "SIMULADOR_HTTP", 26),
            solicitud("AFORO", "personas", "A".repeat(31), 26),
            solicitud("AFORO", "personas", "SIMULADOR_HTTP", 101),
            solicitud("AFORO", "personas", "SIMULADOR_HTTP", -1)
        };
        for (String cuerpo : cuerpos) {
            mvc.perform(post("/telemetria").with(httpBasic("operador-prueba", "clave-prueba-segura"))
                    .contentType(MediaType.APPLICATION_JSON).content(cuerpo))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("DATOS_INVALIDOS"))
                .andExpect(jsonPath("$.mensaje").value("Los datos enviados no son válidos."));
        }
        verifyNoInteractions(service);
    }

    @Test void aceptaLongitudesMaximasEnLaCapaDeValidacion() throws Exception {
        when(service.guardar(any())).thenReturn(new LecturaIoTRespuesta(1L, 1, 1,
            OffsetDateTime.parse("2026-11-14T12:00:00Z"), "AFORO", "personas", BigDecimal.ZERO, "SIMULADOR_HTTP"));
        mvc.perform(post("/telemetria").with(httpBasic("operador-prueba", "clave-prueba-segura"))
                .contentType(MediaType.APPLICATION_JSON)
                .content(solicitud("A".repeat(20), "B".repeat(20), "C".repeat(30), 0)))
            .andExpect(status().isCreated());
    }

    private String solicitud(String variable, String unidad, String origen, int valor) {
        return String.format("{\"idDispositivo\":1,\"idSesion\":1,\"fechaHora\":\"2026-11-14T12:00:00Z\",\"variable\":\"%s\",\"unidad\":\"%s\",\"valor\":%d,\"origen\":\"%s\"}", variable, unidad, valor, origen);
    }

    @Test void rolesProtegenTelemetria() throws Exception {
        when(service.listar(eq(1), any())).thenReturn(Collections.emptyList());
        mvc.perform(get("/telemetria").with(httpBasic("consultor-prueba", "consultor-clave-prueba")))
            .andExpect(status().isOk());
        mvc.perform(get("/telemetria")).andExpect(status().isUnauthorized());
        mvc.perform(post("/telemetria").with(httpBasic("consultor-prueba", "consultor-clave-prueba"))
                .contentType(MediaType.APPLICATION_JSON).content("{}"))
            .andExpect(status().isForbidden()).andExpect(jsonPath("$.codigo").value("ACCESO_DENEGADO"));
        when(service.guardar(any())).thenReturn(new LecturaIoTRespuesta(1L,1,1,
            OffsetDateTime.parse("2026-11-14T12:00:00Z"),"AFORO","personas",new BigDecimal("26"),"SIMULADOR_HTTP"));
        mvc.perform(post("/telemetria").with(httpBasic("operador-prueba", "clave-prueba-segura"))
            .contentType(MediaType.APPLICATION_JSON)
            .content("{\"idDispositivo\":1,\"idSesion\":1,\"fechaHora\":\"2026-11-14T12:00:00Z\",\"variable\":\"AFORO\",\"unidad\":\"personas\",\"valor\":26,\"origen\":\"SIMULADOR_HTTP\"}"))
            .andExpect(status().isCreated());
    }

    @Test void consultaAutorizadaDevuelveHistorialYAlerta() throws Exception {
        when(service.listar(eq(1), any())).thenReturn(Collections.singletonList(
            new LecturaIoTRespuesta(7L,1,1,OffsetDateTime.parse("2026-11-14T12:00:00Z"),
                "AFORO","personas",new BigDecimal("26"),"SIMULADOR_HTTP")));
        mvc.perform(get("/telemetria").with(httpBasic("operador-prueba","clave-prueba-segura")).param("sesionId","1"))
            .andExpect(status().isOk()).andExpect(jsonPath("$[0].alerta").value("AFORO_ALTO"));
    }

    @Test void escrituraRequiereClaveYValidaCuerpo() throws Exception {
        String json="{\"idDispositivo\":1,\"idSesion\":1,\"fechaHora\":\"2026-11-14T12:00:00Z\",\"variable\":\"AFORO\",\"unidad\":\"personas\",\"valor\":26,\"origen\":\"SIMULADOR_HTTP\"}";
        mvc.perform(post("/telemetria").contentType(MediaType.APPLICATION_JSON).content(json))
            .andExpect(status().isUnauthorized());
        mvc.perform(post("/telemetria").with(httpBasic("operador-prueba","clave-prueba-segura"))
            .contentType(MediaType.APPLICATION_JSON).content("{}"))
            .andExpect(status().isBadRequest());
        verifyNoInteractions(service);
    }
}
