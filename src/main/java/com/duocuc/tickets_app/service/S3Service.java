package com.duocuc.tickets_app.service;

import com.duocuc.tickets_app.model.TicketData;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.*;
import java.nio.file.Path;
import java.util.List;

@Service
public class S3Service {
    private final S3Client s3Client;
    private final String bucket;

    public S3Service(S3Client s3Client, @Value("${aws.bucket}") String bucket) {
        this.s3Client = s3Client;
        this.bucket = bucket;
    }

    public void subirArchivo(String key, Path archivo) {
        s3Client.putObject(putRequest(key), RequestBody.fromFile(archivo));
    }

    public void subirArchivo(String key, byte[] contenido) {
        s3Client.putObject(putRequest(key), RequestBody.fromBytes(contenido));
    }

    private PutObjectRequest putRequest(String key) {
        return PutObjectRequest.builder().bucket(bucket).key(key)
                .contentType("text/plain; charset=UTF-8").build();
    }

    public byte[] descargarArchivo(String key) {
        return s3Client.getObjectAsBytes(GetObjectRequest.builder()
                .bucket(bucket).key(key).build()).asByteArray();
    }

    public boolean existeArchivo(String key) {
        try {
            s3Client.headObject(HeadObjectRequest.builder().bucket(bucket).key(key).build());
            return true;
        } catch (S3Exception e) {
            if (e.statusCode() == 404) return false;
            throw e;
        }
    }

    public void eliminarArchivo(String key) {
        s3Client.deleteObject(DeleteObjectRequest.builder().bucket(bucket).key(key).build());
    }

    public List<String> listarArchivos(String prefijo) {
        return s3Client.listObjectsV2Paginator(ListObjectsV2Request.builder()
                        .bucket(bucket).prefix(prefijo).build()).contents().stream()
                .map(S3Object::key).filter(TicketData::keyValida).sorted().toList();
    }
}