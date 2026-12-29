package com.nucleusteq.isms.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.web.client.HttpStatusCodeException;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.util.Locale;
import java.util.Set;

/**
 * Reusable Google Drive importer that fetches a user-selected file (using the short-lived
 * OAuth access token from Google Picker) and returns it as a standard {@link MultipartFile}
 * so existing storage, validation, and audit flows work identically.
 *
 * Never logs or persists the caller's Google access token.
 */
@Service
@Slf4j
public class GoogleDriveFileService {

    private static final String DRIVE_API_BASE = "https://www.googleapis.com/drive/v3/files/";
    private static final Set<String> EXPORT_TO_PDF_TYPES = Set.of(
            "application/vnd.google-apps.document",
            "application/vnd.google-apps.spreadsheet",
            "application/vnd.google-apps.presentation"
    );
    private static final Set<String> ALLOWED_CONTENT_TYPES = Set.of(
            "application/pdf",
            "image/jpeg",
            "image/png"
    );

    private final RestTemplate restTemplate = new RestTemplate();
    private final ObjectMapper objectMapper = new ObjectMapper();

    /**
     * Downloads a PDF/JPG/PNG (or exports a Google Doc/Sheet/Slide as PDF) from Google Drive.
     *
     * @param fileId      Google Drive file ID selected in Google Picker
     * @param accessToken short-lived OAuth token with drive.file scope
     * @param maxBytes    maximum allowed file size in bytes
     */
    public MultipartFile fetchAsMultipartFile(String fileId, String accessToken, long maxBytes) {
        if (fileId == null || fileId.isBlank() || !fileId.matches("[A-Za-z0-9_-]+")) {
            throw new IllegalArgumentException("Invalid Google Drive file reference");
        }
        if (accessToken == null || accessToken.isBlank()) {
            throw new IllegalArgumentException("Google Drive authorization is required. Please reconnect and try again.");
        }

        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(accessToken.trim());
        HttpEntity<Void> authEntity = new HttpEntity<>(headers);

        JsonNode metadata = fetchMetadata(fileId, authEntity);
        String originalName = metadata.path("name").asText("drive-evidence").trim();
        String mimeType = metadata.path("mimeType").asText("").toLowerCase(Locale.ROOT);
        long reportedSize = metadata.path("size").asLong(-1L);

        boolean exportToPdf = EXPORT_TO_PDF_TYPES.contains(mimeType);
        if (!exportToPdf && !ALLOWED_CONTENT_TYPES.contains(mimeType)) {
            throw new IllegalArgumentException(
                    "Only PDF, JPG, PNG, and Google Docs/Sheets/Slides files can be imported from Google Drive.");
        }
        if (!exportToPdf && reportedSize > maxBytes) {
            throw new ResponseStatusException(HttpStatus.PAYLOAD_TOO_LARGE, "File size exceeds 5MB limit");
        }

        String targetContentType = exportToPdf ? "application/pdf" : mimeType;
        String finalFileName = normalizeFileName(originalName, targetContentType, exportToPdf);
        String downloadUrl = exportToPdf
                ? DRIVE_API_BASE + fileId + "/export?mimeType=application/pdf"
                : DRIVE_API_BASE + fileId + "?alt=media";

        byte[] content = downloadBytes(downloadUrl, authEntity, fileId);
        if (content.length == 0) {
            throw new IllegalArgumentException("The selected Google Drive file is empty");
        }
        if (content.length > maxBytes) {
            throw new ResponseStatusException(HttpStatus.PAYLOAD_TOO_LARGE, "File size exceeds 5MB limit");
        }

        log.info("Imported file from Google Drive fileId={} name='{}' contentType={} sizeBytes={}",
                fileId, finalFileName, targetContentType, content.length);
        return new InMemoryMultipartFile("file", finalFileName, targetContentType, content);
    }

    private JsonNode fetchMetadata(String fileId, HttpEntity<Void> authEntity) {
        String url = DRIVE_API_BASE + fileId + "?fields=id,name,mimeType,size";
        try {
            ResponseEntity<String> response = restTemplate.exchange(url, HttpMethod.GET, authEntity, String.class);
            if (!response.getStatusCode().is2xxSuccessful() || response.getBody() == null) {
                throw new IllegalStateException("Could not read file details from Google Drive. Please try again.");
            }
            return objectMapper.readTree(response.getBody());
        } catch (HttpStatusCodeException ex) {
            log.warn("Google Drive metadata fetch failed for fileId={} status={}", fileId, ex.getStatusCode());
            throw mapDriveHttpError(ex);
        } catch (IOException ex) {
            log.error("Failed to parse Google Drive metadata for fileId={}", fileId, ex);
            throw new IllegalStateException("Could not read file details from Google Drive. Please try again.");
        }
    }

    private byte[] downloadBytes(String url, HttpEntity<Void> authEntity, String fileId) {
        try {
            ResponseEntity<byte[]> response = restTemplate.exchange(url, HttpMethod.GET, authEntity, byte[].class);
            if (!response.getStatusCode().is2xxSuccessful() || response.getBody() == null) {
                throw new IllegalStateException("Could not download the file from Google Drive. Please try again.");
            }
            return response.getBody();
        } catch (HttpStatusCodeException ex) {
            log.warn("Google Drive download failed for fileId={} status={}", fileId, ex.getStatusCode());
            throw mapDriveHttpError(ex);
        }
    }

    private RuntimeException mapDriveHttpError(HttpStatusCodeException ex) {
        int code = ex.getStatusCode().value();
        if (code == 401 || code == 403) {
            return new IllegalArgumentException(
                    "Google Drive session expired or access was denied. Please connect Google Drive and select the file again.");
        }
        if (code == 404) {
            return new IllegalArgumentException("The selected Google Drive file could not be found.");
        }
        return new IllegalStateException("Could not import the file from Google Drive. Please try again.");
    }

    private String normalizeFileName(String rawName, String contentType, boolean exportToPdf) {
        String name = rawName == null ? "drive-evidence" : rawName.trim();
        int sep = Math.max(name.lastIndexOf('/'), name.lastIndexOf('\\'));
        if (sep >= 0) {
            name = name.substring(sep + 1).trim();
        }
        if (name.isEmpty()) {
            name = "drive-evidence";
        }
        String requiredExt = switch (contentType) {
            case "application/pdf" -> ".pdf";
            case "image/png" -> ".png";
            case "image/jpeg" -> ".jpg";
            default -> "";
        };
        if (exportToPdf && !name.toLowerCase(Locale.ROOT).endsWith(".pdf")) {
            name = name + ".pdf";
        } else if (!requiredExt.isEmpty() && !name.contains(".")) {
            name = name + requiredExt;
        }
        if (name.length() > 255) {
            String ext = name.contains(".") ? name.substring(name.lastIndexOf('.')) : requiredExt;
            name = name.substring(0, Math.max(1, 255 - ext.length())) + ext;
        }
        return name;
    }

    private static final class InMemoryMultipartFile implements MultipartFile {
        private final String name;
        private final String originalFilename;
        private final String contentType;
        private final byte[] content;

        private InMemoryMultipartFile(String name, String originalFilename, String contentType, byte[] content) {
            this.name = name;
            this.originalFilename = originalFilename;
            this.contentType = contentType;
            this.content = content;
        }

        @Override
        public String getName() {
            return name;
        }

        @Override
        public String getOriginalFilename() {
            return originalFilename;
        }

        @Override
        public String getContentType() {
            return contentType;
        }

        @Override
        public boolean isEmpty() {
            return content.length == 0;
        }

        @Override
        public long getSize() {
            return content.length;
        }

        @Override
        public byte[] getBytes() {
            return content;
        }

        @Override
        public InputStream getInputStream() {
            return new ByteArrayInputStream(content);
        }

        @Override
        public void transferTo(File dest) throws IOException {
            Files.write(dest.toPath(), content);
        }
    }
}
