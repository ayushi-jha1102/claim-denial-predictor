package com.claimdenial.repository;

import com.claimdenial.model.CheckHistory;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface CheckHistoryRepository extends JpaRepository<CheckHistory, Long> {
    List<CheckHistory> findByClaimIdOrderByCheckedAtDesc(Long claimId);
}
