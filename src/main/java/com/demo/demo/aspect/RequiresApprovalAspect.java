package com.demo.demo.aspect;

import com.demo.demo.annotation.RequiresApproval;
import com.demo.demo.dto.Response;
import com.demo.demo.service.ApprovalTrackingService;
import jakarta.persistence.EntityManager;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;

/**
 * AOP aspect to intercept and track methods marked with @RequiresApproval.
 * <p>
 * Workflow:
 * 1. Save request payload to JSON
 * 2. Save metadata to DB
 * 3. DRY-RUN: Execute in separate transaction to capture what WOULD change
 * 4. Capture dirty entities and save to JSON
 * 5. ROLLBACK the dry-run (don't persist to DB)
 * 6. Return "Pending Approval" response
 */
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

        // Capture state BEFORE
        final Map<String, Map<String, Object>> beforeSnapshot = approvalTrackingService.captureEntitySnapshot();

        // Execute dry-run
        joinPoint.proceed();

        // Save approval tracking data in ONE independent transaction
        approvalTrackingService.trackApprovalRequest(
                extractClassName(className),
                methodName,
                requestData,
                beforeSnapshot
        );

        // Explicit exception throw - rollbacks dry-run transaction
        throw new RuntimeException("DRY_RUN_COMPLETE_ROLLBACK");
    }

    private Response createPendingApprovalResponse(final String methodName) {
        Response response = new Response();
        response.setStatus("PENDING_APPROVAL");
        response.setMessage("Operation pending approval");
        return response;
    }

    private String extractClassName(final String fullyQualifiedName) {
        return fullyQualifiedName.substring(fullyQualifiedName.lastIndexOf('.') + 1);
    }
}



// @Aspect
// @Component
// public class RequiresApprovalAspect {

//     @Autowired
//     private ApprovalTrackingService approvalTrackingService;

//     @Autowired
//     private EntityManager entityManager;

//     /**
//      * Intercepts methods annotated with @RequiresApproval.
//      * <p>
//      * Does NOT save data to DB immediately.
//      * Instead: Captures changes in JSON for approval workflow.
//      */
//     @Around("(within(com.demo.demo.serviceImpl.UserServiceImpl) || within(com.demo.demo.serviceImpl.ProductServiceImpl)) && @annotation(requiresApproval)")
//     @Transactional
//     public Object around(final ProceedingJoinPoint joinPoint, final RequiresApproval requiresApproval) throws Throwable {
//         final String className = joinPoint.getSignature().getDeclaringTypeName();
//         final String methodName = joinPoint.getSignature().getName();
//         final Object[] requestData = joinPoint.getArgs(); //get all method agrs and store in array

//         // Step 1: Save request payload to JSON file
//         approvalTrackingService.saveRequestPayload(className, methodName, requestData);
//         System.out.println("✅ Step 1: Request payload saved to JSON");

//         // Step 2: Save metadata to DB (this persists)
//         approvalTrackingService.saveRequestMetadata(extractClassName(className), methodName);
//         System.out.println("✅ Step 2: Metadata saved to DB");

//         // Step 3: DRY-RUN the operation in a separate transaction that will ROLLBACK
//         executeDryRun(joinPoint, className, methodName);

//         // Return response indicating pending approval
//         return createPendingApprovalResponse(methodName);
//     }

//     /**
//      * Executes the business logic in a DRY-RUN mode (separate transaction).
//      * Captures dirty entities and rolls back.
//      */
//     private void executeDryRun(final ProceedingJoinPoint joinPoint, final String className, final String methodName) throws Throwable {

//         // Capture state BEFORE the operation
//         final Map<String, Map<String, Object>> beforeSnapshot = approvalTrackingService.captureEntitySnapshot();

//         // Execute the operation (within this dry-run transaction)
//         joinPoint.proceed();

//         // Capture state AFTER the operation
//         final Map<String, Map<String, Object>> afterSnapshot = approvalTrackingService.captureEntitySnapshot();

//         // Detect what WOULD have changed
//         List<Map<String, Object>> dirtyEntities = approvalTrackingService.collectEntityChanges(beforeSnapshot);
//         if (dirtyEntities.isEmpty()) {
//             dirtyEntities = approvalTrackingService.collectDirtyEntities();
//         }

//         // Save dirty entities to JSON for approval review
//         approvalTrackingService.saveDirtyEntitiesPayload(className, methodName, dirtyEntities);

//         throw new RuntimeException("DRY_RUN_COMPLETE_ROLLBACK");
//     }

//     /**
//      * Creates a Response object indicating the operation is pending approval.
//      */
//     private Response createPendingApprovalResponse(final String methodName) {
//         Response response = new Response();
//         response.setStatus("PENDING_APPROVAL");
//         response.setMessage(
//                 "Operation pending approval.\n" +
//                         "Request saved to: approval-dry-runs/requests/\n" +
//                         "Expected changes saved to: approval-dry-runs/dirty-entities/\n" +
//                         "Awaiting approval to persist to database."
//         );
//         return response;
//     }

//     /**
//      * Extracts simple class name from fully qualified name.
//      * e.g., "com.demo.demo.serviceImpl.UserServiceImpl" → "UserServiceImpl"
//      */
//     private String extractClassName(final String fullyQualifiedName) {
//         return fullyQualifiedName.substring(fullyQualifiedName.lastIndexOf('.') + 1);
//     }
// }

