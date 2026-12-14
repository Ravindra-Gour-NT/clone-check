package com.nucleusteq.isms.service;

import com.nucleusteq.isms.exceptionhandler.ResourceNotFoundException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.io.Resource;
import org.springframework.core.io.UrlResource;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

@Service
public class FileStorageService {

    private static final Logger log = LoggerFactory.getLogger(FileStorageService.class);
    private static final Set<String> ALLOWED_POLICY_EXTENSIONS = Set.of(
            "pdf", "doc", "docx", "xls", "xlsx", "csv", "png", "jpg", "jpeg");

    @Autowired(required = false)
    private SupabaseStorageService supabaseStorageService;

    private final String uploadDir =
            System.getProperty("user.dir") + File.separator +
                    "uploads" + File.separator +
                    "policies" + File.separator;

    public String savePolicyFile(MultipartFile file) throws IOException {

        if (file == null || file.isEmpty())
            throw new RuntimeException("File is empty");

        if(file.getSize()>10_000_000)
            throw new RuntimeException("Too large");

        String uploadDir =
                System.getProperty("user.dir")
                        + "/uploads/policies/";

        File dir = new File(uploadDir);

        if (!dir.exists())
            dir.mkdirs();

        String originalFilename = file.getOriginalFilename();
        if (originalFilename != null) {
            int lastSeparator = Math.max(
                    originalFilename.lastIndexOf('/'),
                    originalFilename.lastIndexOf('\\'));
            originalFilename = originalFilename.substring(lastSeparator + 1).trim();
        }
        if (originalFilename == null || originalFilename.isEmpty()) {
            throw new ResourceNotFoundException("Invalid filename");
        }
        int extensionSeparator = originalFilename.lastIndexOf('.');
        String extension = extensionSeparator >= 0
                ? originalFilename.substring(extensionSeparator + 1).toLowerCase(Locale.ROOT)
                : "";
        if (!ALLOWED_POLICY_EXTENSIONS.contains(extension)) {
            throw new ResourceNotFoundException(
                    "Allowed policy file types: PDF, DOC, DOCX, XLS, XLSX, CSV, PNG, JPG, JPEG");
        }

        String filename = UUID.randomUUID() + "_" + originalFilename;

        String path = uploadDir + filename;
        file.transferTo(new File(path));

        return "uploads/policies/" + filename;

    }

    public Resource getPolicyFileResource(String key) throws IOException {
        if (key == null || key.isBlank()) {
            throw new ResourceNotFoundException("Policy file not found");
        }
        Path workingDirectory = Paths.get(System.getProperty("user.dir")).toRealPath();
        Path policyDirectory = workingDirectory.resolve("uploads")
                .resolve("policies").toRealPath();
        Path file = workingDirectory.resolve(key).toRealPath();
        if (!file.startsWith(policyDirectory) || !Files.isRegularFile(file)) {
            throw new ResourceNotFoundException("Policy file not found");
        }
        return new org.springframework.core.io.UrlResource(file.toUri());
    }

    /**
     * Save evidence attachment. If Supabase Storage is configured, uploads there and returns object path.
     * Otherwise saves to local disk and returns "uploads/evidence/...". Path is stored in control_evidence.attachment_file_key.
     */
    public String saveEvidenceFile(MultipartFile file, Long controlId, Long evidenceId) throws IOException {
        return saveEvidenceFile(file, "", controlId + "/" + evidenceId);
    }

    public String saveProjectEvidenceFile(
            MultipartFile file,
            Long organizationId,
            Long projectId,
            Long projectControlId,
            Long evidenceId
    ) throws IOException {
        String scope = "org/" + organizationId + "/project/" + projectId
                + "/control/" + projectControlId + "/evidence/" + evidenceId;
        return saveEvidenceFile(file, scope, scope);
    }

    private String saveEvidenceFile(
            MultipartFile file,
            String localScope,
            String remoteScope
    ) throws IOException {
        if (file == null || file.isEmpty())
            throw new ResourceNotFoundException("File is empty");
        if (file.getSize() > 10_000_000)
            throw new ResourceNotFoundException("File too large (max 10MB)");
        log.info("FileStorageService.saveEvidenceFile: scope={} originalFilename={} contentType={} size={}",
                remoteScope, file.getOriginalFilename(), file.getContentType(), file.getSize());
        if (supabaseStorageService != null && supabaseStorageService.isConfigured()) {
            log.info("FileStorageService.saveEvidenceFile: using SupabaseStorageService");
            return supabaseStorageService.upload(file, remoteScope);
        }
        log.info("FileStorageService.saveEvidenceFile: Supabase not configured, saving to local disk");
        String originalName = file.getOriginalFilename();
        if (originalName != null) {
            int lastSlash = Math.max(originalName.lastIndexOf('/'), originalName.lastIndexOf('\\'));
            if (lastSlash >= 0)
                originalName = originalName.substring(lastSlash + 1);
            originalName = originalName.trim();
        }
        if (originalName == null || originalName.isEmpty())
            originalName = "attachment";
        String ext = "";
        int dot = originalName.lastIndexOf('.');
        if (dot > 0 && dot < originalName.length() - 1) {
            ext = originalName.substring(dot).toLowerCase();
        }
        if (!ext.equals(".pdf") && !ext.equals(".docx") && !ext.equals(".png") && !ext.equals(".jpg") && !ext.equals(".jpeg")) {
            String contentType = file.getContentType();
            if (contentType != null && contentType.toLowerCase().contains("pdf"))
                ext = ".pdf";
            else
                throw new ResourceNotFoundException("Only PDF, DOCX, PNG, JPG allowed");
        }
        String safeName = originalName;
        if (!ext.isEmpty() && !originalName.toLowerCase().endsWith(ext))
            safeName = originalName + ext;
        String filename = UUID.randomUUID() + "_" + safeName;
        Path evidenceRoot = Paths.get(System.getProperty("user.dir"), "uploads", "evidence")
                .toAbsolutePath()
                .normalize();
        Path scopedDirectory = localScope.isBlank()
                ? evidenceRoot
                : evidenceRoot.resolve(localScope).normalize();
        if (!scopedDirectory.startsWith(evidenceRoot)) {
            throw new ResourceNotFoundException("Invalid evidence storage scope");
        }
        Files.createDirectories(scopedDirectory);
        Path destination = scopedDirectory.resolve(filename);
        file.transferTo(destination.toFile());
        return "uploads/evidence/" + (localScope.isBlank() ? "" : localScope + "/") + filename;
    }

    /**
     * Load evidence file as a Resource by key (value from attachment_file_key).
     * Key is either "uploads/evidence/..." (local) or "evidence/controlId/evidenceId/..." (Supabase).
     */
    public Resource getEvidenceFileResource(String key) throws IOException {
        if (key == null || key.trim().isEmpty())
            throw new ResourceNotFoundException("Evidence file not found");
        if (key.startsWith("uploads/")) {
            Path path = Paths.get(System.getProperty("user.dir")).resolve(key);
            UrlResource resource = new UrlResource(path.toUri());
            if (!resource.exists())
                throw new ResourceNotFoundException("Evidence file not found");
            return resource;
        }
        if (supabaseStorageService != null && supabaseStorageService.isConfigured())
            return supabaseStorageService.download(key);
        throw new ResourceNotFoundException("Evidence file not found");
    }

    /**
     * Delete an evidence file from storage (Supabase or local disk) by key.
     * Key is either "uploads/evidence/..." (local) or a Supabase object path. No-op if key is blank.
     */
    public void deleteEvidenceFile(String key) {
        if (key == null || key.trim().isEmpty()) return;
        String k = key.trim();
        if (k.startsWith("uploads/")) {
            Path path = Paths.get(System.getProperty("user.dir")).resolve(k);
            File file = path.toFile();
            if (file.exists() && file.isFile()) {
                if (file.delete()) {
                    log.info("FileStorageService.deleteEvidenceFile: deleted local file key={}", k);
                } else {
                    log.warn("FileStorageService.deleteEvidenceFile: failed to delete local file key={}", k);
                }
            } else {
                log.debug("FileStorageService.deleteEvidenceFile: local file not found key={}", k);
            }
            return;
        }
        if (supabaseStorageService != null && supabaseStorageService.isConfigured()) {
            supabaseStorageService.delete(k);
        }
    }
}
