package com.pr06.asistencia.api.controller;

import static org.mockito.Mockito.when;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;

import com.pr06.asistencia.api.config.BasicAuthenticationEntryPoint;
import com.pr06.asistencia.api.config.SecurityConfig;
import com.pr06.asistencia.api.service.HealthService;
import java.sql.Connection;
import java.sql.SQLException;
import javax.sql.DataSource;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.header.HeaderWriterFilter;

@WebMvcTest(HealthController.class)
@Import({
    HealthService.class,
    SecurityConfig.class,
    BasicAuthenticationEntryPoint.class
})
@TestPropertySource(properties = {
    "pr06.security.username=operador-prueba",
    "pr06.security.password=clave-prueba-segura"
})
class HealthControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private SecurityFilterChain securityFilterChain;

    @MockBean
    private DataSource dataSource;

    @MockBean
    private Connection connection;

    @Test
    void escribeCabecerasAntesDeContinuarLaCadena() throws Exception {
        HeaderWriterFilter filtro = securityFilterChain.getFilters().stream()
            .filter(HeaderWriterFilter.class::isInstance)
            .map(HeaderWriterFilter.class::cast)
            .findFirst().orElseThrow();
        MockHttpServletRequest request = new MockHttpServletRequest();
        MockHttpServletResponse response = new MockHttpServletResponse();
        filtro.doFilter(request, response, (req, res) -> {
            assertEquals("nosniff", response.getHeader("X-Content-Type-Options"));
            assertEquals("no-cache, no-store, max-age=0, must-revalidate",
                response.getHeader("Cache-Control"));
        });
    }

    @Test
    void devuelve200CuandoPostgresqlEstaDisponible() throws Exception {
        when(dataSource.getConnection()).thenReturn(connection);
        when(connection.isValid(2)).thenReturn(true);

        mockMvc.perform(get("/health"))
            .andExpect(status().isOk())
            .andExpect(header().string("X-Content-Type-Options", "nosniff"))
            .andExpect(header().string("X-Frame-Options", "DENY"))
            .andExpect(header().string("Referrer-Policy", "no-referrer"))
            .andExpect(header().string("Permissions-Policy", "camera=(), microphone=(), geolocation=()"))
            .andExpect(header().doesNotExist("Strict-Transport-Security"))
            .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
            .andExpect(jsonPath("$.estado").value("OK"))
            .andExpect(jsonPath("$.baseDatos").value("DISPONIBLE"));
    }

    @Test
    void origenExternoNoRecibePermisoCors() throws Exception {
        when(dataSource.getConnection()).thenReturn(connection);
        when(connection.isValid(2)).thenReturn(true);
        mockMvc.perform(get("/health").header("Origin", "https://externo.example"))
            .andExpect(status().isOk())
            .andExpect(header().doesNotExist("Access-Control-Allow-Origin"));
    }

    @Test
    void devuelve503CuandoFallaLaConexionConPostgresql() throws Exception {
        when(dataSource.getConnection()).thenThrow(
            new SQLException("Fallo simulado de conexión")
        );

        mockMvc.perform(get("/health"))
            .andExpect(status().isServiceUnavailable())
            .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
            .andExpect(jsonPath("$.codigo").value("SERVICIO_NO_DISPONIBLE"))
            .andExpect(jsonPath("$.mensaje").value("La base de datos no está disponible."));
    }
}
