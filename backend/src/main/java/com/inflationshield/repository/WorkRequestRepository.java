package com.inflationshield.repository;

import com.inflationshield.workrequest.WorkRequest;
import com.inflationshield.workrequest.WorkRequestStatus;
import com.inflationshield.workrequest.WorkRequestType;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;

public interface WorkRequestRepository extends JpaRepository<WorkRequest, Long> {

    List<WorkRequest> findByParentIdOrderByIdAsc(Long parentId);

    List<WorkRequest> findByReceiverOrganizationIdOrderByCreatedAtDescIdDesc(Long organizationId);

    List<WorkRequest> findByPortfolioIdOrderByCreatedAtDescIdDesc(Long portfolioId);

    List<WorkRequest> findBySenderIdOrderByCreatedAtDescIdDesc(Long senderId);

    List<WorkRequest> findTop200ByOrderByCreatedAtDescIdDesc();

    boolean existsByPortfolioIdAndTypeAndStatusIn(Long portfolioId, WorkRequestType type,
                                                  Collection<WorkRequestStatus> statuses);
}
