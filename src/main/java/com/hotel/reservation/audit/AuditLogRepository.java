package com.hotel.reservation.audit;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.repository.Repository;

/**
 * Insert and read only. It extends the empty Repository interface on purpose, so no update or delete
 * method exists. Do not change it to JpaRepository or CrudRepository.
 */
interface AuditLogRepository extends Repository<AuditLog, Long> {

    AuditLog save(AuditLog entry);

    Page<AuditLog> findAll(Pageable pageable);
}
