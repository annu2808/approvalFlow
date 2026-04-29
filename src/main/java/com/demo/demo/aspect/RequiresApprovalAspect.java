package com.demo.demo.aspect;

import com.demo.demo.annotation.RequiresApproval;
import com.demo.demo.service.ApprovalTrackingService;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.persistence.EntityManager;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import java.util.List;
import java.util.Map;



@Aspect
@Component
public class RequiresApprovalAspect {

    @Autowired



    private ApprovalTrackingService approvalTrackingService;

    @Autowired
    private EntityManager entityManager;

    @Around("(within(com.demo.demo.serviceImpl.UserServiceImpl) || within(com.demo.demo.serviceImpl.ProductServiceImpl)) && @annotation(requiresApproval)")
    @Transactional
    public Object around(final ProceedingJoinPoint joinPoint, final RequiresApproval requiresApproval) throws Throwable {
        final String className = joinPoint.getSignature().getDeclaringTypeName();
        final String methodName = joinPoint.getSignature().getName();
        final Object[] requestData = joinPoint.getArgs();
        final Map<String, Map<String, Object>> beforeSnapshot = approvalTrackingService.captureEntitySnapshot();

        // Capture request payload before method execution
        approvalTrackingService.saveRequestPayload(className, methodName, requestData);

        try {
            System.out.println("Method Invoked: " + className + "." + methodName);
            System.out.println("Request Data: " + java.util.Arrays.deepToString(requestData));
            // Execute the actual method
            final Object result = joinPoint.proceed();

            // Capture entity changes by comparing before/after persistence context snapshots.
            List<Map<String, Object>> dirtyEntities = approvalTrackingService.collectEntityChanges(beforeSnapshot);
            if (dirtyEntities.isEmpty()) {
                // Keep Hibernate dirty-check as a fallback.
                dirtyEntities = approvalTrackingService.collectDirtyEntities();
            }
            approvalTrackingService.saveDirtyEntitiesPayload(className, methodName, dirtyEntities);
            System.out.println("Dirty entities captured: " + dirtyEntities.size());
            return result;
        } catch (Throwable t) {
            System.out.println("Exception occurred: " + t.getMessage());
            throw t;
        } finally {
            System.out.println("Aspect finally block completed");
        }
    }
}
