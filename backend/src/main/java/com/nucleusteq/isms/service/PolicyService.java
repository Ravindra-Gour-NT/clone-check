package com.nucleusteq.isms.service;

import com.nucleusteq.isms.exceptionhandler.ResourceNotFoundException;
import com.nucleusteq.isms.model.Policy;
import com.nucleusteq.isms.model.User;
import com.nucleusteq.isms.repository.UserRepository;
import com.nucleusteq.isms.repository.PolicyRepository;
import com.nucleusteq.isms.utils.SecurityUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.dao.DataIntegrityViolationException;

import java.util.List;

@Service
public class PolicyService {

    @Autowired
    private PolicyRepository repo;

    @Autowired
    private UserRepository userRepository;
    public List<Policy> getAll() {
        return repo.findAll();
    }

    public Policy getById(Long id) {
        return repo.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Policy not found"));
    }

    public Policy create(Policy policy) {
        if(repo.findByNameAndVersion(policy.getName(), policy.getVersion()).isPresent())
            throw new ResourceNotFoundException("Policy already exists");

        String email = SecurityUtils.getCurrentUserEmail();

        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        policy.setCreatedBy(user);
        policy.setUpdatedBy(user);
        return repo.save(policy);
    }

    public Policy update(Long id, Policy req) {

        Policy policy = repo.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Policy not found"));

        String email = SecurityUtils.getCurrentUserEmail();

        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        if (req.getName() != null)
            policy.setName(req.getName());

        if (req.getVersion() != null)
            policy.setVersion(req.getVersion());

        if (req.getDescription() != null)
            policy.setDescription(req.getDescription());

        if (req.getStatus() != null)
            policy.setStatus(req.getStatus());

        if (req.getFilePath() != null)
            policy.setFilePath(req.getFilePath());

        policy.setUpdatedBy(user);
        return repo.save(policy);
    }

    @Transactional
    public void delete(Long id) {
        Policy policy = repo.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Policy not found"));
        try {
            repo.delete(policy);
        } catch (DataIntegrityViolationException ex) {
            throw new RuntimeException("Policy cannot be deleted because it is mapped to control families.");
        }
    }
}