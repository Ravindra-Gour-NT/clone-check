package com.nucleusteq.isms.repository;

import com.nucleusteq.isms.model.ProjectTemplate;
import com.nucleusteq.isms.model.TemplateControl;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface TemplateControlRepository extends JpaRepository<TemplateControl, Long> {

    List<TemplateControl> findByTemplate(ProjectTemplate template);

    List<TemplateControl> findByTemplateId(Long templateId);

    void deleteByTemplateId(Long templateId);
}
