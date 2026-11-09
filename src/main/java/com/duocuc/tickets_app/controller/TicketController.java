package com.duocuc.tickets_app.controller;

import com.duocuc.tickets_app.service.S3Service;
import com.duocuc.tickets_app.service.TicketEfsService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.io.File;
import java.io.IOException;
import java.util.List;

@RestController
@RequestMapping("/api/tickets")
public class TicketController {

    private final TicketEfsService efsService;
    private final S3Service s3Service;

    public TicketController(TicketEfsService efsService, S3Service s3Service) {
        this.efsService = efsService;
        this.s3Service = s3Service;
    }

    @GetMapping("/generar")
    public ResponseEntity<String> generarYSubir(
            @RequestParam String eventoId,
            @RequestParam String usuarioId) throws IOException {

        String contenido = "Ticket para evento: " + eventoId + " - Usuario: " + usuarioId
                + "\nFecha: " + java.time.LocalDateTime.now();
        String rutaEfs = efsService.generarTicketEnEfs(eventoId, usuarioId, contenido);

        File archivo = new File(rutaEfs);
        String keyS3 = "eventos/" + eventoId + "/" + usuarioId + "/" + archivo.getName();
        s3Service.subirArchivo(keyS3, archivo);

        return ResponseEntity.ok("Ticket generado en EFS y subido a S3: " + keyS3);
    }

    @GetMapping("/descargar")
    public ResponseEntity<byte[]> descargar(@RequestParam String keyS3) {
        byte[] contenido = s3Service.descargarArchivo(keyS3);
        return ResponseEntity.ok()
                .header("Content-Disposition", "attachment; filename=ticket.txt")
                .body(contenido);
    }

    @PutMapping("/modificar")
    public ResponseEntity<String> modificar(
            @RequestParam String eventoId,
            @RequestParam String usuarioId,
            @RequestParam String nombreArchivo,
            @RequestParam String nuevoContenido) throws IOException {

        String rutaEfs = efsService.generarTicketEnEfs(eventoId, usuarioId, nuevoContenido);
        File archivo = new File(rutaEfs);
        String keyS3 = "eventos/" + eventoId + "/" + usuarioId + "/" + nombreArchivo;
        s3Service.subirArchivo(keyS3, archivo);
        return ResponseEntity.ok("Ticket modificado en S3: " + keyS3);
    }

    @DeleteMapping("/eliminar")
    public ResponseEntity<String> eliminar(@RequestParam String keyS3) {
        s3Service.eliminarArchivo(keyS3);
        return ResponseEntity.ok("Ticket eliminado: " + keyS3);
    }

    @GetMapping("/historial")
    public ResponseEntity<List<String>> historial(
            @RequestParam String eventoId,
            @RequestParam String usuarioId) {
        String prefijo = "eventos/" + eventoId + "/" + usuarioId + "/";
        return ResponseEntity.ok(s3Service.listarArchivos(prefijo));
    }

    @GetMapping("/estadisticas")
    public ResponseEntity<String> estadisticas(@RequestParam String eventoId) {
        List<String> archivos = s3Service.listarArchivos("eventos/" + eventoId + "/");
        return ResponseEntity.ok("Evento " + eventoId + " tiene " + archivos.size() + " tickets vendidos");
    }
}