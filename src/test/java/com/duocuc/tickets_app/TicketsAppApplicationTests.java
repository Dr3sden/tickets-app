package com.duocuc.tickets_app;

import com.duocuc.tickets_app.model.TicketData;
import com.duocuc.tickets_app.service.S3Service;
import com.duocuc.tickets_app.service.TicketEfsService;
import com.duocuc.tickets_app.service.TicketService;
import com.duocuc.tickets_app.service.TicketProducer;
import com.duocuc.tickets_app.service.TicketConsumer;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.jdbc.core.JdbcTemplate;

import javax.sql.DataSource;

import java.nio.file.Path;
import java.nio.file.Files;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = {
        "AZURE_TENANT_ID=test-tenant",
        "AZURE_API_CLIENT_ID=test-api",
        "AZURE_B2C_DOMAIN=test.b2clogin.com",
        "AZURE_B2C_TENANT_DOMAIN=test.onmicrosoft.com",
        "AZURE_B2C_POLICY=B2C_1_tickets_signin",
        "AZURE_ALLOWED_USER_ID=test-admin",
        "AZURE_READER_USER_ID=test-reader",
        "AZURE_POSTMAN_CLIENT_ID=test-client",
        "RABBITMQ_PASSWORD=test-password",
        "ORACLE_DB_PASSWORD=test-password",
        "spring.rabbitmq.dynamic=false",
        "spring.rabbitmq.listener.simple.auto-startup=false",
        "spring.sql.init.mode=never"
})
@Import(TicketsAppApplicationTests.Config.class)
class TicketsAppApplicationTests {

    @Autowired
    WebApplicationContext context;

    @Autowired
    JwtDecoder decoder;

    @Autowired
    S3Service s3;

    @Autowired
    TicketConsumer consumer;

    @TempDir
    Path temporal;

    private MockMvc mvc() {
        return MockMvcBuilders.webAppContextSetup(context)
                .apply(springSecurity())
                .build();
    }

    private void prepararToken(String valor,
                               String usuario,
                               String cliente,
                               String politica,
                               String scope) {

        Jwt token = Jwt.withTokenValue(valor)
                .header("alg", "RS256")
                .claim("sub", usuario)
                .claim("oid", usuario)
                .claim("azp", cliente)
                .claim("tfp", politica)
                .claim("scp", scope)
                .claim("aud", List.of("test-api"))
                .build();

        when(decoder.decode(valor)).thenReturn(token);
    }

    @Test
    void todasLasRutasProtegidas() throws Exception {

        var mvc = mvc();

        for (var ruta : List.of(
                post("/api/tickets/generar"),
                post("/api/tickets/subir"),
                get("/api/tickets/descargar"),
                get("/api/tickets/descargar/usuario"),
                get("/api/tickets/descargar/evento"),
                put("/api/tickets/modificar"),
                delete("/api/tickets/eliminar"),
                get("/api/tickets/historial"),
                get("/api/tickets/estadisticas"),
                post("/api/tickets/procesar"))) {

            mvc.perform(ruta)
                    .andExpect(status().isUnauthorized());
        }
    }

    @Test
    void permisosJwt() throws Exception {

        var mvc = mvc();

        prepararToken("sin-scope",
                "test-admin",
                "test-client",
                "B2C_1_tickets_signin",
                "Otro");

        prepararToken("usuario-no-autorizado",
                "otro-usuario",
                "test-client",
                "B2C_1_tickets_signin",
                "Tickets.Access");

        prepararToken("cliente-incorrecto",
                "test-admin",
                "otro-cliente",
                "B2C_1_tickets_signin",
                "Tickets.Access");

        prepararToken("politica-incorrecta",
                "test-admin",
                "test-client",
                "B2C_1_otro_flujo",
                "Tickets.Access");

        prepararToken("admin-valido",
                "test-admin",
                "test-client",
                "B2C_1_tickets_signin",
                "Tickets.Access");

        for (String token : List.of(
                "sin-scope",
                "usuario-no-autorizado",
                "cliente-incorrecto",
                "politica-incorrecta")) {

            mvc.perform(get("/api/tickets/historial")
                    .param("eventoId", "e1")
                    .param("usuarioId", "u1")
                    .header("Authorization", "Bearer " + token))
                    .andExpect(status().isForbidden());
        }

        when(s3.listarArchivos("eventos/e1/u1/"))
                .thenReturn(List.of());

        mvc.perform(get("/api/tickets/historial")
                .param("eventoId", "e1")
                .param("usuarioId", "u1")
                .header("Authorization", "Bearer admin-valido"))
                .andExpect(status().isOk());
    }

    @Test
    void permisosAdmin() throws Exception {

        var mvc = mvc();

        prepararToken("token-admin",
                "test-admin",
                "test-client",
                "B2C_1_tickets_signin",
                "Tickets.Access");

        for (var ruta : List.of(
                get("/api/tickets/descargar"),
                get("/api/tickets/descargar/usuario"),
                get("/api/tickets/descargar/evento"))) {

            mvc.perform(ruta.header(
                            "Authorization", "Bearer token-admin"))
                    .andExpect(status().isForbidden());
        }

        when(consumer.procesar()).thenReturn(Map.of(
                "estado", "COLA_VACIA",
                "mensaje", "No hay tickets pendientes"));

        mvc.perform(post("/api/tickets/procesar")
                .header("Authorization", "Bearer token-admin"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("COLA_VACIA"));
    }

    @Test
    void permisosLector() throws Exception {

        var mvc = mvc();

        prepararToken("token-lector",
                "test-reader",
                "test-client",
                "B2C_1_tickets_signin",
                "Tickets.Access");

        for (var ruta : List.of(
                post("/api/tickets/generar"),
                post("/api/tickets/subir"),
                put("/api/tickets/modificar"),
                delete("/api/tickets/eliminar"),
                get("/api/tickets/historial"),
                get("/api/tickets/estadisticas"),
                post("/api/tickets/procesar"))) {

            mvc.perform(ruta.header(
                            "Authorization", "Bearer token-lector"))
                    .andExpect(status().isForbidden());
        }

        String key = "eventos/e1/u1/ticket_123.txt";

        when(s3.existeArchivo(key)).thenReturn(true);

        when(s3.descargarArchivo(key))
                .thenReturn(TicketData.crear(
                        "e1", "u1", "VENDIDO", 15000, "VIP")
                        .aTexto()
                        .getBytes(StandardCharsets.UTF_8));

        mvc.perform(get("/api/tickets/descargar")
                .param("keyS3", key)
                .header("Authorization", "Bearer token-lector"))
                .andExpect(status().isOk());
    }

    @Test
    void modeloYEfs() throws Exception {

        var ticket = TicketData.crear(
                "e1", "u1", "VENDIDO", 15000, "Entrada VIP");

        var archivo = new TicketEfsService(temporal.toString())
                .generarTicketEnEfs(ticket);

        assertEquals(ticket,
                TicketData.desdeTexto(Files.readString(archivo)));

        assertFalse(
                TicketData.keyValida("eventos/../u1/ticket.txt"));

        assertThrows(IllegalArgumentException.class,
                () -> TicketData.crear(
                        "e1", "u1", "OTRO", 0, "Entrada"));
    }

    @Test
    void estadisticas() {

        var s3 = mock(S3Service.class);
        var producer = mock(TicketProducer.class);

        String a = "eventos/e1/u1/a.txt";
        String b = "eventos/e1/u2/b.txt";

        when(s3.listarArchivos("eventos/e1/"))
                .thenReturn(List.of(a, b));

        when(s3.descargarArchivo(a))
                .thenReturn(TicketData.crear(
                        "e1", "u1", "VENDIDO", 15000, "VIP")
                        .aTexto()
                        .getBytes(StandardCharsets.UTF_8));

        when(s3.descargarArchivo(b))
                .thenReturn(TicketData.crear(
                        "e1", "u2", "RESERVADO", 10000, "General")
                        .aTexto()
                        .getBytes(StandardCharsets.UTF_8));

        var resultado = new TicketService(
                new TicketEfsService(temporal.toString()),
                s3,
                producer)
                .estadisticas("e1");

        assertEquals(1L, resultado.get("ticketsVendidos"));
        assertEquals(1L, resultado.get("ticketsReservados"));
        assertEquals(15000L, resultado.get("ingresosTotalesCLP"));

        verifyNoInteractions(producer);
    }

    @TestConfiguration(proxyBeanMethods = false)
    static class Config {

        @Bean
        @Primary
        JwtDecoder decoder() {
            return mock(JwtDecoder.class);
        }

        @Bean
        @Primary
        S3Service s3Pruebas() {
            return mock(S3Service.class);
        }

        @Bean
        @Primary
        RabbitTemplate rabbitTemplatePruebas() {
            return mock(RabbitTemplate.class);
        }

        @Bean
        @Primary
        DataSource dataSourcePruebas() {
            return mock(DataSource.class);
        }

        @Bean
        @Primary
        JdbcTemplate jdbcTemplatePruebas() {
            return mock(JdbcTemplate.class);
        }

        @Bean
        @Primary
        TicketProducer producerPruebas() {
            return mock(TicketProducer.class);
        }

        @Bean
        @Primary
        TicketConsumer consumerPruebas() {
            return mock(TicketConsumer.class);
        }
    }
}
