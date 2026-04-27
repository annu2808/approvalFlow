package com.demo.demo.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Data;

@Entity
@Table(name = "approval_requests")
@Data
public class ApprovalRequestEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String type;
    private String methodName;

    ApprovalRequestEntity() {
        super();
    }

    public ApprovalRequestEntity(final String type, final String methodName) {
        this.type = type;
        this.methodName = methodName;
    }
}
