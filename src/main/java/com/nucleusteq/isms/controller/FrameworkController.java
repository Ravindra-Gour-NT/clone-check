package com.nucleusteq.isms.controller;

import com.nucleusteq.isms.model.Framework;
import com.nucleusteq.isms.service.FileStorageService;
import com.nucleusteq.isms.service.FrameworkService;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@RestController
@RequestMapping("/api/frameworks")
@CrossOrigin("*")
public class FrameworkController {

    @Autowired
    FrameworkService service;
    @Autowired
    FileStorageService fileStorageService;

    @GetMapping
    public List<Framework> getAll() {
        return service.getAll();
    }

    @GetMapping("/{id}")
    public Framework getById(
            @PathVariable Long id) {
        return service.getById(id);
    }

    @PostMapping("/upload")
    public String uploadFrameworkDoc(
            @RequestParam MultipartFile file) throws Exception {

        return fileStorageService
                .saveFrameworkFile(file);
    }

    @PostMapping
    public Framework create(
            @RequestBody Framework framework) {

        return service.create(framework);
    }

    @PutMapping("/{id}")
    public Framework update(
            @PathVariable Long id,
            @RequestBody Framework framework) {

        return service.update(id, framework);
    }

    @DeleteMapping("/{id}")
    public void delete(
            @PathVariable Long id) {

        service.delete(id);
    }
}
