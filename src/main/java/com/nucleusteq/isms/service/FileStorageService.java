package com.nucleusteq.isms.service;

import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.File;
import java.io.IOException;
import java.util.UUID;

@Service
public class FileStorageService {

    private final String uploadDir =
            System.getProperty("user.dir") + File.separator +
                    "uploads" + File.separator +
                    "frameworks" + File.separator;

    public String saveFrameworkFile(MultipartFile file) throws IOException {
        if (file == null || file.isEmpty())
            throw new RuntimeException("File is empty");

    String filename = UUID.randomUUID() + "_" + file.getOriginalFilename();

    if (!(filename.endsWith(".pdf") || filename.endsWith(".docx")))
        throw new RuntimeException("Only PDF and DOCX allowed");

    File dir = new File(uploadDir);

    if (!dir.exists())
        dir.mkdirs();

    String path = uploadDir + filename;

    file.transferTo(new File(path));

    return "uploads/frameworks/" + filename;
}
}
