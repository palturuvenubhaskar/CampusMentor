package com.ccmms.files;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

@Service
public class PrivateFileService {

    public static final long MAX_FILE_BYTES = 5L * 1024L * 1024L;

    private final FileMetadataRepository metadataRepository;
    private final FileStorageService storageService;

    public PrivateFileService(
            FileMetadataRepository metadataRepository, FileStorageService storageService) {
        this.metadataRepository = metadataRepository;
        this.storageService = storageService;
    }

    /**
     * Validates extension, magic bytes (never trusting browser Content-Type alone),
     * and file size, then persists bytes under an unpredictable object key.
     */
    public FileMetadata storePrivateDocument(
            UUID ownerStudentId, String category, MultipartFile file, UUID uploadedByUserId) {
        if (file == null || file.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Uploaded file is empty");
        }
        if (file.getSize() > MAX_FILE_BYTES) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Supporting document exceeds the 5 MB limit");
        }

        String sanitizedName = sanitizeFilename(file.getOriginalFilename());
        String extension = extensionOf(sanitizedName);
        byte[] bytes = readBytes(file);
        String verifiedContentType = verifySignatureAndType(extension, bytes);

        String objectKey = category.toLowerCase(Locale.ROOT)
                + "/" + (ownerStudentId == null ? "general" : ownerStudentId)
                + "/" + UUID.randomUUID() + "." + extension;

        storageService.store(objectKey, bytes);
        try {
            return metadataRepository.save(new FileMetadata(
                    ownerStudentId,
                    category,
                    sanitizedName,
                    objectKey,
                    verifiedContentType,
                    bytes.length,
                    uploadedByUserId));
        } catch (RuntimeException ex) {
            storageService.deleteQuietly(objectKey);
            throw ex;
        }
    }

    public StoredFileContent loadAuthorizedFile(UUID fileId) {
        FileMetadata metadata = metadataRepository.findById(fileId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Document not found"));
        byte[] bytes = storageService.load(metadata.getObjectKey());
        return new StoredFileContent(metadata.getOriginalFilename(), metadata.getContentType(), bytes);
    }

    private static byte[] readBytes(MultipartFile file) {
        try {
            byte[] bytes = file.getBytes();
            if (bytes.length == 0) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Uploaded file is empty");
            }
            if (bytes.length > MAX_FILE_BYTES) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST, "Supporting document exceeds the 5 MB limit");
            }
            return bytes;
        } catch (IOException ex) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Could not read uploaded file");
        }
    }

    private static String verifySignatureAndType(String extension, byte[] bytes) {
        return switch (extension) {
            case "pdf" -> {
                if (!matchesPdf(bytes)) {
                    throw invalidFileType();
                }
                yield "application/pdf";
            }
            case "png" -> {
                if (!matchesPng(bytes)) {
                    throw invalidFileType();
                }
                yield "image/png";
            }
            case "jpg", "jpeg" -> {
                if (!matchesJpeg(bytes)) {
                    throw invalidFileType();
                }
                yield "image/jpeg";
            }
            default -> throw invalidFileType();
        };
    }

    private static ResponseStatusException invalidFileType() {
        return new ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                "Supporting document must be a valid PDF, PNG, or JPG image");
    }

    private static boolean matchesPdf(byte[] bytes) {
        if (bytes.length < 5) {
            return false;
        }
        String header = new String(bytes, 0, 5, StandardCharsets.US_ASCII);
        return "%PDF-".equals(header);
    }

    private static boolean matchesPng(byte[] bytes) {
        return bytes.length >= 8
                && (bytes[0] & 0xFF) == 0x89
                && bytes[1] == 0x50
                && bytes[2] == 0x4E
                && bytes[3] == 0x47
                && bytes[4] == 0x0D
                && bytes[5] == 0x0A
                && bytes[6] == 0x1A
                && bytes[7] == 0x0A;
    }

    private static boolean matchesJpeg(byte[] bytes) {
        return bytes.length >= 3
                && (bytes[0] & 0xFF) == 0xFF
                && (bytes[1] & 0xFF) == 0xD8
                && (bytes[2] & 0xFF) == 0xFF;
    }

    private static String sanitizeFilename(String raw) {
        String name = raw == null ? "document" : raw.replace('\\', '/');
        int slash = name.lastIndexOf('/');
        if (slash >= 0) {
            name = name.substring(slash + 1);
        }
        name = name.replaceAll("[^A-Za-z0-9._-]", "_").trim();
        if (name.isEmpty()) {
            return "document";
        }
        return name.length() > 180 ? name.substring(name.length() - 180) : name;
    }

    private static String extensionOf(String filename) {
        int dot = filename.lastIndexOf('.');
        if (dot < 0 || dot == filename.length() - 1) {
            return "";
        }
        return filename.substring(dot + 1).toLowerCase(Locale.ROOT);
    }

    public record StoredFileContent(String filename, String contentType, byte[] bytes) {
    }
}
