package com.ccmms.files;

/**
 * Storage port for private uploaded files (S3-compatible in production; local
 * filesystem adapter in local development outside the public web root).
 */
public interface FileStorageService {

    void store(String objectKey, byte[] content);

    byte[] load(String objectKey);

    void deleteQuietly(String objectKey);
}
