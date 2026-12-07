package com.webappfoundation.site.group;

import com.webappfoundation.site.common.DetailsStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface GroupRequestDetailsRepository extends JpaRepository<GroupRequestDetails, Long> {

    Optional<GroupRequestDetails> findByToken(String token);

    Optional<GroupRequestDetails> findFirstByOrderId(Long orderId);

    List<GroupRequestDetails> findByStatusOrderByCreatedAtDesc(DetailsStatus status);

    List<GroupRequestDetails> findByUserIdAndStatusOrderByCreatedAtDesc(Integer userId, DetailsStatus status);
}
