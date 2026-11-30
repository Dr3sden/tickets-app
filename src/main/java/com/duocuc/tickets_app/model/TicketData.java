package com.duocuc.tickets_app.model;

import java.io.IOException;
import java.io.StringReader;
import java.io.StringWriter;
import java.time.Instant;
import java.util.Locale;
import java.util.Properties;

public record TicketData(String eventoId, String usuarioId, String estado,
                         long precio, String detalle, String fecha) {
    public TicketData {
        validarId(eventoId);
        validarId(usuarioId);
        if (estado == null) throw new IllegalArgumentException("Estado obligatorio");
        estado = estado.toUpperCase(Locale.ROOT);
        if (!estado.equals("RESERVADO") && !estado.equals("VENDIDO"))
            throw new IllegalArgumentException("Estado debe ser RESERVADO o VENDIDO");
        if (precio < 0 || precio > 1_000_000_000L)
            throw new IllegalArgumentException("Precio no valido");
        if (detalle == null || detalle.isBlank() || detalle.length() > 500
                || detalle.contains("\n") || detalle.contains("\r"))
            throw new IllegalArgumentException("Detalle no valido");
        try { Instant.parse(fecha); }
        catch (RuntimeException e) { throw new IllegalArgumentException("Fecha ISO-8601 no valida"); }
    }

    public static TicketData crear(String evento, String usuario, String estado, long precio, String detalle) {
        return new TicketData(evento, usuario, estado, precio, detalle, Instant.now().toString());
    }

    public static String validarId(String id) {
        if (id == null || !id.matches("[A-Za-z0-9_-]{1,80}"))
            throw new IllegalArgumentException("Identificador no valido");
        return id;
    }

    public static String key(String evento, String usuario, String nombre) {
        if (nombre == null || !nombre.matches("[A-Za-z0-9_-]{1,120}\\.txt"))
            throw new IllegalArgumentException("Nombre de archivo no valido");
        return "eventos/" + validarId(evento) + "/" + validarId(usuario) + "/" + nombre;
    }

    public static boolean keyValida(String key) {
        if (key == null) return false;
        String[] p = key.split("/", -1);
        try { return p.length == 4 && key.equals(key(p[1], p[2], p[3])); }
        catch (IllegalArgumentException e) { return false; }
    }

    public String aTexto() {
        Properties p = new Properties();
        p.setProperty("eventoId", eventoId);
        p.setProperty("usuarioId", usuarioId);
        p.setProperty("estado", estado);
        p.setProperty("precio", String.valueOf(precio));
        p.setProperty("detalle", detalle);
        p.setProperty("fecha", fecha);
        StringWriter w = new StringWriter();
        try { p.store(w, "Tickets App"); }
        catch (IOException e) { throw new IllegalStateException(e); }
        return w.toString();
    }

    public static TicketData desdeTexto(String texto) {
        Properties p = new Properties();
        try {
            p.load(new StringReader(texto));
            return new TicketData(p.getProperty("eventoId"), p.getProperty("usuarioId"),
                    p.getProperty("estado"), Long.parseLong(p.getProperty("precio", "")),
                    p.getProperty("detalle"), p.getProperty("fecha"));
        } catch (IOException | IllegalArgumentException e) {
            throw new IllegalArgumentException("Archivo de ticket no valido");
        }
    }
}
