package com.pr06.asistencia.api.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.ObjectPostProcessor;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.header.HeaderWriterFilter;
import org.springframework.util.Assert;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.pr06.asistencia.api.dto.ErrorDto;
import org.springframework.http.MediaType;
import org.springframework.security.web.header.writers.ReferrerPolicyHeaderWriter.ReferrerPolicy;
import org.springframework.security.web.header.writers.StaticHeadersWriter;

@Configuration
public class SecurityConfig {

    @Bean
    public SecurityFilterChain securityFilterChain(
            HttpSecurity http,
            BasicAuthenticationEntryPoint authenticationEntryPoint,
            ObjectMapper objectMapper)
            throws Exception {
        // Workaround oficial para CVE-2026-22732: escribir antes de invocar la cadena.
        http.headers().addObjectPostProcessor(new ObjectPostProcessor<HeaderWriterFilter>() {
            @Override
            public <O extends HeaderWriterFilter> O postProcess(O filter) {
                filter.setShouldWriteHeadersEagerly(true);
                return filter;
            }
        });
        http
            .headers()
                .referrerPolicy(ReferrerPolicy.NO_REFERRER)
                .and()
                .addHeaderWriter(new StaticHeadersWriter("Permissions-Policy",
                    "camera=(), microphone=(), geolocation=()"))
                .and()
            .csrf()
                .ignoringAntMatchers("/registros", "/sesiones/*/estado", "/telemetria")
                .and()
            .sessionManagement()
                .sessionCreationPolicy(SessionCreationPolicy.STATELESS)
                .and()
            .authorizeRequests()
                .antMatchers(HttpMethod.GET, "/health").permitAll()
                .antMatchers(
                    HttpMethod.GET,
                    "/sesiones",
                    "/participantes",
                    "/registros",
                    "/telemetria"
                ).hasAnyRole("OPERADOR", "CONSULTOR")
                .antMatchers(HttpMethod.POST, "/telemetria").hasRole("OPERADOR")
                .antMatchers(HttpMethod.POST, "/registros").hasRole("OPERADOR")
                .antMatchers(
                    HttpMethod.PATCH,
                    "/sesiones/*/estado"
                ).hasRole("OPERADOR")
                .anyRequest().denyAll()
                .and()
            .exceptionHandling().accessDeniedHandler((request, response, exception) -> {
                response.setStatus(403);
                response.setContentType(MediaType.APPLICATION_JSON_VALUE);
                response.setCharacterEncoding("UTF-8");
                objectMapper.writeValue(response.getOutputStream(),
                    new ErrorDto("ACCESO_DENEGADO", "No tiene permisos para esta operación."));
            }).and()
            .httpBasic()
                .authenticationEntryPoint(authenticationEntryPoint);
        return http.build();
    }

    @Bean
    public UserDetailsService userDetailsService(
            @Value("${pr06.security.username}") String username,
            @Value("${pr06.security.password}") String password,
            @Value("${pr06.security.consultor.username:}") String consultorUsername,
            @Value("${pr06.security.consultor.password:}") String consultorPassword,
            PasswordEncoder passwordEncoder) {
        Assert.hasText(username, "API_BASIC_USER debe estar configurado");
        Assert.hasText(password, "API_BASIC_PASSWORD debe estar configurado");
        UserDetails user = User.withUsername(username)
            .password(passwordEncoder.encode(password))
            .roles("OPERADOR")
            .build();
        boolean hasConsultorUsername = org.springframework.util.StringUtils.hasText(consultorUsername);
        boolean hasConsultorPassword = org.springframework.util.StringUtils.hasText(consultorPassword);
        Assert.isTrue(hasConsultorUsername == hasConsultorPassword,
            "Configure ambas variables del consultor o ninguna");
        InMemoryUserDetailsManager users = new InMemoryUserDetailsManager(user);
        if (hasConsultorUsername) {
            Assert.isTrue(!username.equalsIgnoreCase(consultorUsername),
                "Los usuarios de operador y consultor deben ser distintos");
            users.createUser(User.withUsername(consultorUsername)
                .password(passwordEncoder.encode(consultorPassword))
                .roles("CONSULTOR").build());
        }
        return users;
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }
}
