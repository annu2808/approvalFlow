package com.demo.demo.aspect;

import com.demo.demo.annotation.RequiresApproval;
import com.demo.demo.service.ApprovalRequestMetadataService;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.persistence.EntityManager;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.hibernate.engine.spi.EntityEntry;
import org.hibernate.engine.spi.SharedSessionContractImplementor;
import org.hibernate.persister.entity.EntityPersister;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.interceptor.TransactionAspectSupport;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.Instant;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Aspect
@Component
public class RequiresApprovalAspect {

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private ApprovalRequestMetadataService approvalRequestMetadataService;

    @Autowired
    private EntityManager entityManager;

    @Around("(within(com.demo.demo.serviceImpl.UserServiceImpl) || within(com.demo.demo.serviceImpl.ProductServiceImpl)) && @annotation(requiresApproval)")
    @Transactional
    public Object around(final ProceedingJoinPoint joinPoint, final RequiresApproval requiresApproval) throws Throwable {
        final String className = joinPoint.getSignature().getDeclaringTypeName();
        final String methodName = joinPoint.getSignature().getName();
        final Object[] requestData = joinPoint.getArgs();
        saveRequestPayload(className, methodName, requestData);
        saveRequestMetadata(className, methodName);

        try {
            System.out.println("Method Invoked");
            final Object result = joinPoint.proceed();
            saveDirtyEntitiesPayload(className, methodName);
            return result;
        } finally {
            TransactionAspectSupport.currentTransactionStatus().setRollbackOnly();
        }
    }

    private void saveRequestPayload(
            final String className,
            final String methodName,
            final Object[] requestData
    ) {
        final Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("timestamp", DateTimeFormatter.ISO_INSTANT.format(Instant.now()));
        payload.put("className", className);
        payload.put("methodName", methodName);
        payload.put("requestData", requestData);

        final String fileName = methodName + "-" + UUID.randomUUID() + "-request.json";
        final Path filePath = Path.of("approval-dry-runs", fileName);
        try {
            Files.createDirectories(filePath.getParent());
            Files.writeString(
                    filePath,
                    objectMapper.writeValueAsString(payload),
                    StandardOpenOption.CREATE,
                    StandardOpenOption.TRUNCATE_EXISTING
            );
        } catch (IOException e) {
            throw new RuntimeException("Unable to save request payload for playback.", e);
        }
    }

    private void saveRequestMetadata(final String className, final String methodName) {
        approvalRequestMetadataService.saveMetadata(className, methodName);
    }

    private void saveDirtyEntitiesPayload(final String className, final String methodName) {
        final Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("timestamp", DateTimeFormatter.ISO_INSTANT.format(Instant.now()));
        payload.put("className", className);
        payload.put("methodName", methodName);
        payload.put("dirtyEntities", collectDirtyEntities());

        final String fileName = methodName + "-" + UUID.randomUUID() + "-dirty-entities.json";
        final Path filePath = Path.of("approval-dry-runs", fileName);
        try {
            Files.createDirectories(filePath.getParent());
            Files.writeString(
                    filePath,
                    objectMapper.writeValueAsString(payload),
                    StandardOpenOption.CREATE,
                    StandardOpenOption.TRUNCATE_EXISTING
            );
        } catch (IOException e) {
            throw new RuntimeException("Unable to save dirty entities payload for playback.", e);
        }
    }

    private List<Map<String, Object>> collectDirtyEntities() {
        final SharedSessionContractImplementor session = entityManager.unwrap(SharedSessionContractImplementor.class);
        final List<Map<String, Object>> dirtyEntities = new ArrayList<>();
        final Map.Entry<Object, EntityEntry>[] entityEntries = session.getPersistenceContext().reentrantSafeEntityEntries();

        for (Map.Entry<Object, EntityEntry> entry : entityEntries) {
            final Object entity = entry.getKey();
            final EntityEntry entityEntry = entry.getValue();
            final EntityPersister persister = entityEntry.getPersister();
            final Object[] currentState = persister.getPropertyValues(entity);
            final Object[] loadedState = entityEntry.getLoadedState();
            final String[] propertyNames = persister.getPropertyNames();

            final int[] dirtyIndexes;
            if (loadedState == null) {
                dirtyIndexes = allIndexes(propertyNames.length);
            } else {
                dirtyIndexes = persister.findDirty(currentState, loadedState, entity, session);
            }

            if (dirtyIndexes == null || dirtyIndexes.length == 0) {
                continue;
            }

            final Map<String, Object> dirtyEntity = new LinkedHashMap<>();
            dirtyEntity.put("entity", entity.getClass().getSimpleName());
            dirtyEntity.put("entityId", entityEntry.getId());
            dirtyEntity.put("status", entityEntry.getStatus().name());
            dirtyEntity.put("dirtyFields", buildDirtyFieldMap(propertyNames, currentState, loadedState, dirtyIndexes));
            dirtyEntities.add(dirtyEntity);
        }

        return dirtyEntities;
    }

    private int[] allIndexes(final int size) {
        final int[] indexes = new int[size];
        for (int i = 0; i < size; i++) {
            indexes[i] = i;
        }
        return indexes;
    }

    private Map<String, Object> buildDirtyFieldMap(
            final String[] propertyNames,
            final Object[] currentState,
            final Object[] loadedState,
            final int[] dirtyIndexes
    ) {
        final Map<String, Object> dirtyFields = new LinkedHashMap<>();
        for (final int index : dirtyIndexes) {
            final Map<String, Object> change = new LinkedHashMap<>();
            change.put("before", loadedState == null ? null : loadedState[index]);
            change.put("after", currentState[index]);
            dirtyFields.put(propertyNames[index], change);
        }
        return dirtyFields;
    }

}
