package com.webappfoundation.site.orderahead;

import com.webappfoundation.site.common.DetailsStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface PickupDetailsRepository extends JpaRepository<PickupDetails, Long> {

    Optional<PickupDetails> findByToken(String token);

    Optional<PickupDetails> findFirstByOrderId(Long orderId);

    List<PickupDetails> findByStatusOrderByCreatedAtDesc(DetailsStatus status);
}
