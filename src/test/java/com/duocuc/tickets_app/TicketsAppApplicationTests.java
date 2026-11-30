
package com.duocuc.tickets_app;

import com.duocuc.tickets_app.model.TicketData;
import com.duocuc.tickets_app.service.S3Service;
import com.duocuc.tickets_app.service.TicketEfsService;
import com.duocuc.tickets_app.service.TicketService;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.nio.file.Path;
import java.nio.file.Files;
import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = {
        "AZURE_TENANT_ID=test-tenant",
        "AZURE_API_CLIENT_ID=test-api",
        "AZURE_B2C_DOMAIN=test.b2clogin.com",
        "AZURE_B2C_TENANT_DOMAIN=test.onmicrosoft.com",
        "AZURE_B2C_POLICY=B2C_1_tickets_signin",
        "AZURE_ALLOWED_USER_ID=test-user",
        "AZURE_POSTMAN_CLIENT_ID=test-client"
})
@Import(TicketsAppApplicationTests.Config.class)
class TicketsAppApplicationTests {

    @Autowired
    WebApplicationContext context;

    @TempDir
    Path temporal;

    @Test
    void todasLasRutasProtegidas() throws Exception {

        var mvc = MockMvcBuilders.webAppContextSetup(context)
                .apply(springSecurity())
                .build();

        for (var ruta : List.of(
                post("/api/tickets/generar"),
                post("/api/tickets/subir"),
                get("/api/tickets/descargar"),
                get("/api/tickets/descargar/usuario"),
                get("/api/tickets/descargar/evento"),
                put("/api/tickets/modificar"),
                delete("/api/tickets/eliminar"),
                get("/api/tickets/historial"),
                get("/api/tickets/estadisticas"))) {

            mvc.perform(ruta)
                    .andExpect(status().isUnauthorized());
        }
    }

    @Test
    void permisosJwt() throws Exception {

        var mvc = MockMvcBuilders.webAppContextSetup(context)
                .apply(springSecurity())
                .build();

        // JWT sin el permiso requerido
        mvc.perform(get("/api/tickets/historial")
                .param("eventoId", "e1")
                .param("usuarioId", "u1")
                .with(jwt()
                        .jwt(token -> token
                                .claim("oid", "test-user")
                                .claim("azp", "test-client")
                                .claim("tfp", "B2C_1_tickets_signin"))
                        .authorities(new SimpleGrantedAuthority(
                                "SCOPE_Otro"))))
                .andExpect(status().isForbidden());

        // JWT con usuario no autorizado
        mvc.perform(get("/api/tickets/historial")
                .param("eventoId", "e1")
                .param("usuarioId", "u1")
                .with(jwt()
                        .jwt(token -> token
                                .claim("oid", "otro-usuario")
                                .claim("azp", "test-client")
                                .claim("tfp", "B2C_1_tickets_signin"))
                        .authorities(new SimpleGrantedAuthority(
                                "SCOPE_Tickets.Access"))))
                .andExpect(status().isForbidden());

        // JWT perteneciente a otro cliente
        mvc.perform(get("/api/tickets/historial")
                .param("eventoId", "e1")
                .param("usuarioId", "u1")
                .with(jwt()
                        .jwt(token -> token
                                .claim("oid", "test-user")
                                .claim("azp", "otro-cliente")
                                .claim("tfp", "B2C_1_tickets_signin"))
                        .authorities(new SimpleGrantedAuthority(
                                "SCOPE_Tickets.Access"))))
                .andExpect(status().isForbidden());

        // JWT perteneciente a otro flujo B2C
        mvc.perform(get("/api/tickets/historial")
                .param("eventoId", "e1")
                .param("usuarioId", "u1")
                .with(jwt()
                        .jwt(token -> token
                                .claim("oid", "test-user")
                                .claim("azp", "test-client")
                                .claim("tfp", "B2C_1_otro_flujo"))
                        .authorities(new SimpleGrantedAuthority(
                                "SCOPE_Tickets.Access"))))
                .andExpect(status().isForbidden());

        // JWT con todos los permisos requeridos
        mvc.perform(get("/api/tickets/historial")
                .param("eventoId", "e1")
                .param("usuarioId", "u1")
                .with(jwt()
                        .jwt(token -> token
                                .claim("oid", "test-user")
                                .claim("azp", "test-client")
                                .claim("tfp", "B2C_1_tickets_signin"))
                        .authorities(new SimpleGrantedAuthority(
                                "SCOPE_Tickets.Access"))))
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
                new TicketEfsService(temporal.toString()), s3)
                .estadisticas("e1");

        assertEquals(1L, resultado.get("ticketsVendidos"));
        assertEquals(1L, resultado.get("ticketsReservados"));
        assertEquals(15000L, resultado.get("ingresosTotalesCLP"));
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
    }
}
