package com.nucleusteq.isms.repository;

import com.nucleusteq.isms.model.ProjectTemplate;
import com.nucleusteq.isms.model.TemplateControl;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Collection;

@Repository
public interface TemplateControlRepository extends JpaRepository<TemplateControl, Long> {

    List<TemplateControl> findByTemplate(ProjectTemplate template);

    List<TemplateControl> findByTemplateId(Long templateId);

    void deleteByTemplateId(Long templateId);

    @Query("SELECT templateControl.template.id, COUNT(templateControl) "
            + "FROM TemplateControl templateControl "
            + "WHERE templateControl.template.id IN :templateIds "
            + "GROUP BY templateControl.template.id")
    List<Object[]> countControlsByTemplateIds(
            @Param("templateIds") Collection<Long> templateIds);
}
