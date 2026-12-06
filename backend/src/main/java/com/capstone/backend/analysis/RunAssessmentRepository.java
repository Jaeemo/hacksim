package com.capstone.backend.analysis;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface RunAssessmentRepository extends JpaRepository<RunAssessment, Long> {

    List<RunAssessment> findByDetonationRunIdOrderByCreatedAtDesc(Long runId);

    Optional<RunAssessment> findFirstByDetonationRunIdOrderByCreatedAtDesc(Long runId);

    Optional<RunAssessment> findFirstByDetonationRunIdAndStatusOrderByCreatedAtDesc(Long runId,
                                                                                    RunAssessment.Status status);
}
