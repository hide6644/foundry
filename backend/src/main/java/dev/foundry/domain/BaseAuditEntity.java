package dev.foundry.domain;

import jakarta.persistence.Column;
import jakarta.persistence.EntityListeners;
import jakarta.persistence.MappedSuperclass;
import java.time.Instant;
import org.springframework.data.annotation.CreatedBy;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.LastModifiedBy;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

@MappedSuperclass
@EntityListeners(AuditingEntityListener.class)
public abstract class BaseAuditEntity {

    @CreatedBy
    @Column(name = "create_user", length = 32, updatable = false)
    private String createUser;

    @CreatedDate
    @Column(name = "create_date", updatable = false)
    private Instant createDate;

    @LastModifiedBy
    @Column(name = "update_user", length = 32)
    private String updateUser;

    @LastModifiedDate
    @Column(name = "update_date")
    private Instant updateDate;

    public String getCreateUser() {
        return createUser;
    }

    public Instant getCreateDate() {
        return createDate;
    }

    public String getUpdateUser() {
        return updateUser;
    }

    public Instant getUpdateDate() {
        return updateDate;
    }
}
