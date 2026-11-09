package com.duocuc.tickets_app.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.*;

import java.io.File;
import java.util.List;
import java.util.stream.Collectors;

@Service
public class S3Service {

    private final S3Client s3Client;
    @Value("${aws.bucket}")
    private String bucketName;

    public S3Service(S3Client s3Client) {
        this.s3Client = s3Client;
    }

    public void subirArchivo(String keyS3, File archivo) {
        PutObjectRequest request = PutObjectRequest.builder()
                .bucket(bucketName)
                .key(keyS3)
                .build();
        s3Client.putObject(request, RequestBody.fromFile(archivo));
    }

    public byte[] descargarArchivo(String keyS3) {
        GetObjectRequest request = GetObjectRequest.builder()
                .bucket(bucketName)
                .key(keyS3)
                .build();
        return s3Client.getObjectAsBytes(request).asByteArray();
    }

    public void eliminarArchivo(String keyS3) {
        DeleteObjectRequest request = DeleteObjectRequest.builder()
                .bucket(bucketName)
                .key(keyS3)
                .build();
        s3Client.deleteObject(request);
    }

    public List<String> listarArchivos(String prefijo) {
        ListObjectsV2Request request = ListObjectsV2Request.builder()
                .bucket(bucketName)
                .prefix(prefijo)
                .build();
        return s3Client.listObjectsV2(request).contents()
                .stream()
                .map(S3Object::key)
                .collect(Collectors.toList());
    }
}