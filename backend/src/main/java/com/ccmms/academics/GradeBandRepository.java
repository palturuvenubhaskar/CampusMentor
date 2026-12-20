package com.ccmms.academics;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface GradeBandRepository extends JpaRepository<GradeBand, UUID> {

    List<GradeBand> findByPolicyIdOrderBySortOrderAsc(UUID policyId);

    void deleteByPolicyId(UUID policyId);
}
