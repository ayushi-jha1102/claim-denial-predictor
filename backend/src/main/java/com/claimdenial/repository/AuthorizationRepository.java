package com.claimdenial.repository;

import com.claimdenial.model.Authorization;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface AuthorizationRepository extends JpaRepository<Authorization, Long> {
    List<Authorization> findByPatientIdAndProcedureCode(Long patientId, String procedureCode);
}
