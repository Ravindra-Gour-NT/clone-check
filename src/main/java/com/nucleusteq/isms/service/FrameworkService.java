package com.nucleusteq.isms.service;

import com.nucleusteq.isms.model.Framework;
import com.nucleusteq.isms.repository.FrameworkRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class FrameworkService {

    @Autowired
    FrameworkRepository repo;

    public List<Framework> getAll() {
        return repo.findAll();
    }

    public Framework getById(Long id) {
        return repo.findById(id)
                .orElseThrow(() -> new RuntimeException("Framework not found"));
    }

    public Framework create(Framework framework) {
        return repo.save(framework);
    }

    public Framework update(Long id, Framework req) {

        Framework f = repo.findById(id)
                .orElseThrow();

        f.setName(req.getName());
        f.setVersion(req.getVersion());
        f.setDescription(req.getDescription());

        return repo.save(f);
    }

    public void delete(Long id) {
        repo.deleteById(id);
    }
}
