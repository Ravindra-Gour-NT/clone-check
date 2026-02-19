package com.nucleusteq.isms.service;

import com.nucleusteq.isms.exceptionhandler.ResourceNotFoundException;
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

        String filename =
                UUID.randomUUID()
                        + "_"
                        + file.getOriginalFilename();

        if(!(filename.endsWith(".pdf") || filename.endsWith(".docx")))
            throw new ResourceNotFoundException("Only PDF/DOCX allowed");

        String path = uploadDir + filename;
        file.transferTo(new File(path));

        return "uploads/policies/" + filename;

    }
}
