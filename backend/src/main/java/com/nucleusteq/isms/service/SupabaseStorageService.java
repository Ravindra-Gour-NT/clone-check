package com.nucleusteq.isms.service;

import com.nucleusteq.isms.exceptionhandler.ResourceNotFoundException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.Resource;
import org.springframework.http.*;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.UUID;

/**
 * Uploads and downloads evidence files (e.g. PDFs) to/from Supabase Storage.
 * When configured (supabase.url and supabase.service-role-key), the backend stores
 * files in a Supabase Storage bucket and saves the object path in control_evidence.attachment_file_key.
 */
@Service
public class SupabaseStorageService {

    private final RestTemplate restTemplate = new RestTemplate();

    @Value("${supabase.url:}")
    private String supabaseUrl;

    @Value("${supabase.service-role-key:}")
    private String supabaseServiceRoleKey;

    @Value("${supabase.storage-bucket:evidence}")
    private String bucket;

    public boolean isConfigured() {
        return supabaseUrl != null && !supabaseUrl.trim().isEmpty()
                && supabaseServiceRoleKey != null && !supabaseServiceRoleKey.trim().isEmpty();
    }

    /**
     * Upload file to Supabase Storage. Object path in bucket: {controlId}/{evidenceId}/{uuid}_{filename}.
     *
     * @return Object path (e.g. "1/2/uuid_file.pdf") to store in control_evidence.attachment_file_key.
     */
    public String upload(MultipartFile file, Long controlId, Long evidenceId) throws IOException {
        if (!isConfigured())
            throw new IllegalStateException("Supabase Storage is not configured");
        String originalName = file.getOriginalFilename();
        if (originalName != null) {
            int last = Math.max(originalName.lastIndexOf('/'), originalName.lastIndexOf('\\'));
            if (last >= 0) originalName = originalName.substring(last + 1);
            originalName = originalName.trim();
        }
        if (originalName == null || originalName.isEmpty()) originalName = "attachment";
        String ext = "";
        int dot = originalName != null ? originalName.lastIndexOf('.') : -1;
        if (dot > 0 && originalName != null && dot < originalName.length() - 1)
            ext = originalName.substring(dot).toLowerCase();
        if (!ext.equals(".pdf") && !ext.equals(".docx") && !ext.equals(".png") && !ext.equals(".jpg") && !ext.equals(".jpeg")) {
            String ct = file.getContentType();
            if (ct != null && ct.toLowerCase().contains("pdf")) ext = ".pdf";
            else throw new ResourceNotFoundException("Only PDF, DOCX, PNG, JPG allowed");
        }
        if (ext.isEmpty() || (originalName != null && !originalName.toLowerCase().endsWith(ext)))
            originalName = (originalName != null ? originalName : "attachment") + ext;
        String objectPath = controlId + "/" + evidenceId + "/" + UUID.randomUUID() + "_" + originalName;

        String baseUrl = supabaseUrl.replaceAll("/$", "");
        String url = baseUrl + "/storage/v1/object/" + bucket + "/" + objectPath;

        HttpHeaders headers = new HttpHeaders();
        headers.set("Authorization", "Bearer " + supabaseServiceRoleKey.trim());
        headers.set("x-upsert", "true");
        String contentType = file.getContentType() != null && !file.getContentType().isBlank()
                ? file.getContentType() : "application/pdf";
        headers.setContentType(MediaType.parseMediaType(contentType));

        HttpEntity<byte[]> entity = new HttpEntity<>(file.getBytes(), headers);
        ResponseEntity<String> response = restTemplate.exchange(url, HttpMethod.POST, entity, String.class);
        if (!response.getStatusCode().is2xxSuccessful())
            throw new ResourceNotFoundException("Supabase upload failed: " + (response.getBody() != null ? response.getBody() : response.getStatusCode()));
        return objectPath;
    }

    /**
     * Download file from Supabase Storage by object path (the value stored in attachment_file_key).
     */
    public Resource download(String objectPath) {
        if (!isConfigured())
            throw new IllegalStateException("Supabase Storage is not configured");
        String url = supabaseUrl.replaceAll("/$", "") + "/storage/v1/object/" + bucket + "/" + objectPath;
        HttpHeaders headers = new HttpHeaders();
        headers.set("Authorization", "Bearer " + supabaseServiceRoleKey.trim());
        HttpEntity<Void> entity = new HttpEntity<>(headers);
        ResponseEntity<byte[]> response = restTemplate.exchange(url, HttpMethod.GET, entity, byte[].class);
        if (!response.getStatusCode().is2xxSuccessful() || response.getBody() == null)
            throw new ResourceNotFoundException("Evidence file not found");
        return new ByteArrayResource(response.getBody());
    }
}
