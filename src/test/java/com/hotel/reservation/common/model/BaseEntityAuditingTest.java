package com.hotel.reservation.common.model;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

import jakarta.persistence.Entity;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@Transactional
class BaseEntityAuditingTest {

    @Entity(name = "AuditProbe")
    static class AuditProbe extends BaseEntity {
    }

    @PersistenceContext
    private EntityManager em;

    @Test
    void auditFieldsAreFilledOnSave() {
        AuditProbe probe = new AuditProbe();
        em.persist(probe);
        em.flush();

        assertThat(probe.getId()).isNotNull();
        assertThat(probe.getCreatedAt()).isNotNull();
        assertThat(probe.getUpdatedAt()).isNotNull();
        assertThat(probe.getCreatedBy()).isEqualTo("system");
    }
}
