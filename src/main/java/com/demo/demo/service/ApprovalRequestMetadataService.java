package com.demo.demo.service;

import com.demo.demo.entity.ApprovalRequestEntity;
import com.demo.demo.repository.ApprovalRequestRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ApprovalRequestMetadataService {

    @Autowired
    private ApprovalRequestRepository approvalRequestRepository;

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void saveMetadata(final String className, final String methodName) {
        final ApprovalRequestEntity approvalRequestEntity = new ApprovalRequestEntity(className, methodName);
        approvalRequestRepository.saveAndFlush(approvalRequestEntity);
    }
}






















