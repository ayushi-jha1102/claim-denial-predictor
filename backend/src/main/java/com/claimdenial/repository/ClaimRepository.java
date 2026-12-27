package com.claimdenial.repository;

import com.claimdenial.model.Claim;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;

public interface ClaimRepository extends JpaRepository<Claim, Long> {
    List<Claim> findAllByOrderByUpdatedAtDesc();
    List<Claim> findByPatientIdAndProcedureCodeAndServiceDate(Long patientId, String procedureCode, LocalDate serviceDate);
}
