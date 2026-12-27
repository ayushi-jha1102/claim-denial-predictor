package com.claimdenial.repository;

import com.claimdenial.model.Coverage;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface CoverageRepository extends JpaRepository<Coverage, Long> {
    List<Coverage> findByPatientId(Long patientId);
}
