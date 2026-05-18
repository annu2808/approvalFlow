package com.demo.demo.service;

import com.demo.demo.entity.ApprovalRequestEntity;
import com.demo.demo.repository.ApprovalRequestRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.persistence.EntityManager;
import org.hibernate.engine.spi.EntityEntry;
import org.hibernate.engine.spi.SharedSessionContractImplementor;
import org.hibernate.persister.entity.EntityPersister;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.Instant;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/**
 * Service for tracking approval requests and entity changes.
 * Captures snapshots, detects changes (INSERT/UPDATE/DELETE), and saves audit data.
 */

@Service
public class ApprovalTrackingService {

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private EntityManager entityManager;

    @Autowired
    private ApprovalRequestRepository approvalRequestRepository;

    /**
     * Saves request payload to JSON file for audit trail.
     * Creates independent transaction to ensure persistence even if main transaction fails.
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void saveRequestPayload(
            final String className,
            final String methodName,
            final Object[] requestData
    ) {
        final Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("timestamp", DateTimeFormatter.ISO_INSTANT.format(Instant.now()));
        payload.put("className", className);
        payload.put("methodName", methodName);
        payload.put("requestData", requestData);

        // Generate unique filename to prevent collisions
        final String fileName = methodName + "-" + UUID.randomUUID() + "-request.json";
        final Path filePath = Path.of("approval-dry-runs", "requests", fileName);
        try {
            Files.createDirectories(filePath.getParent());
            Files.writeString(
                    filePath,
                    objectMapper.writerWithDefaultPrettyPrinter().writeValueAsString(payload) + System.lineSeparator(),
                    StandardOpenOption.CREATE,
                    StandardOpenOption.TRUNCATE_EXISTING
            );
        } catch (IOException e) {
            throw new RuntimeException("Unable to save request payload for playback.", e);
        }
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void saveRequestMetadata(final String className, final String methodName) {
        final ApprovalRequestEntity approvalRequestEntity = new ApprovalRequestEntity(className, methodName);
        approvalRequestRepository.saveAndFlush(approvalRequestEntity);
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void saveDirtyEntitiesPayload(
            final String className,
            final String methodName,
            final List<Map<String, Object>> dirtyEntities
    ) {
        final Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("timestamp", DateTimeFormatter.ISO_INSTANT.format(Instant.now()));
        payload.put("className", className);
        payload.put("methodName", methodName);
        payload.put("dirtyEntities", dirtyEntities);

        final String fileName = methodName + "-" + UUID.randomUUID() + "-dirty-entities.json";
        final Path filePath = Path.of("approval-dry-runs", "dirty-entities", fileName);
        try {
            Files.createDirectories(filePath.getParent());
            Files.writeString(
                    filePath,
                    objectMapper.writerWithDefaultPrettyPrinter().writeValueAsString(payload) + System.lineSeparator(),
                    StandardOpenOption.CREATE,
                    StandardOpenOption.TRUNCATE_EXISTING
            );
        } catch (IOException e) {
            throw new RuntimeException("Unable to save dirty entities payload for playback.", e);
        }
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public List<Map<String, Object>> collectDirtyEntities() {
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
            final boolean isNewEntity = !entityEntry.isExistsInDatabase();
            final boolean isDeletedEntity = entityEntry.getStatus() != null
                    && "DELETED".equals(entityEntry.getStatus().name());

            final int[] dirtyIndexes;
            if (isNewEntity || loadedState == null || isDeletedEntity) {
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
            dirtyEntity.put(
                    "dirtyFields",
                    buildDirtyFieldMap(propertyNames, currentState, loadedState, dirtyIndexes, isNewEntity, isDeletedEntity)
            );
            dirtyEntities.add(dirtyEntity);
        }

        return dirtyEntities;
    }

    public Map<String, Map<String, Object>> captureEntitySnapshot() {
        final SharedSessionContractImplementor session = entityManager.unwrap(SharedSessionContractImplementor.class);
        final Map<String, Map<String, Object>> snapshot = new LinkedHashMap<>();
        final Map.Entry<Object, EntityEntry>[] entityEntries = session.getPersistenceContext().reentrantSafeEntityEntries();

        for (Map.Entry<Object, EntityEntry> entry : entityEntries) {
            final Object entity = entry.getKey();
            final EntityEntry entityEntry = entry.getValue();
            final EntityPersister persister = entityEntry.getPersister();
            final Object[] currentState = persister.getPropertyValues(entity);
            final String[] propertyNames = persister.getPropertyNames();
            final Object entityId = entityEntry.getId();
            final String entityName = entity.getClass().getSimpleName();
            final String key = entityName + "#" + String.valueOf(entityId);

            final Map<String, Object> entityData = new LinkedHashMap<>();
            entityData.put("entity", entityName);
            entityData.put("entityId", entityId);
            entityData.put("status", entityEntry.getStatus() == null ? "UNKNOWN" : entityEntry.getStatus().name());
            entityData.put("fields", buildCurrentFieldMap(propertyNames, currentState));
            snapshot.put(key, entityData);
        }

        return snapshot;
    }

    public List<Map<String, Object>> collectEntityChanges(final Map<String, Map<String, Object>> beforeSnapshot) {
        final Map<String, Map<String, Object>> afterSnapshot = captureEntitySnapshot();
        final List<Map<String, Object>> changes = new ArrayList<>();
        final Set<String> keys = new HashSet<>();
        keys.addAll(beforeSnapshot.keySet());
        keys.addAll(afterSnapshot.keySet());

        for (String key : keys) {
            final Map<String, Object> beforeEntity = beforeSnapshot.get(key);
            final Map<String, Object> afterEntity = afterSnapshot.get(key);

            if (beforeEntity == null && afterEntity != null) {
                changes.add(buildChangeEntity(afterEntity, "INSERT", null, getFields(afterEntity)));
                continue;
            }

            if (beforeEntity != null && afterEntity == null) {
                changes.add(buildChangeEntity(beforeEntity, "DELETE", getFields(beforeEntity), null));
                continue;
            }

            final Map<String, Object> beforeFields = getFields(beforeEntity);
            final Map<String, Object> afterFields = getFields(afterEntity);
            if (hasFieldChanges(beforeFields, afterFields)) {
                // For UPDATE we only need the "after" values.
                changes.add(buildChangeEntity(afterEntity, "UPDATE", null, afterFields));
            }
        }

        return changes;
    }

    @SuppressWarnings("unchecked")
    public Map<String, Object> getFields(final Map<String, Object> entityData) {
        if (entityData == null || entityData.get("fields") == null) {
            return new LinkedHashMap<>();
        }
        return (Map<String, Object>) entityData.get("fields");
    }

    public Map<String, Object> buildCurrentFieldMap(final String[] propertyNames, final Object[] currentState) {
        final Map<String, Object> fields = new LinkedHashMap<>();
        for (int i = 0; i < propertyNames.length; i++) {
            fields.put(propertyNames[i], currentState[i]);
        }
        return fields;
    }

    public boolean hasFieldChanges(
            final Map<String, Object> beforeFields,
            final Map<String, Object> afterFields
    ) {
        if (beforeFields == null && afterFields == null) {
            return false;
        }
        if (beforeFields == null || afterFields == null) {
            return true;
        }

        final Set<String> fieldNames = new HashSet<>();
        fieldNames.addAll(beforeFields.keySet());
        fieldNames.addAll(afterFields.keySet());

        for (String fieldName : fieldNames) {
            final Object beforeValue = beforeFields.get(fieldName);
            final Object afterValue = afterFields.get(fieldName);
            if (!Objects.equals(beforeValue, afterValue)) {
                return true;
            }
        }
        return false;
    }

    public Map<String, Object> buildChangeEntity(
            final Map<String, Object> baseEntity,
            final String operationType,
            final Map<String, Object> beforeFields,
            final Map<String, Object> afterFields
    ) {
        final Map<String, Object> dirtyEntity = new LinkedHashMap<>();
        dirtyEntity.put("entity", baseEntity.get("entity"));
        dirtyEntity.put("entityId", baseEntity.get("entityId"));
        dirtyEntity.put("status", baseEntity.get("status"));
        dirtyEntity.put("operationType", operationType);

        final Map<String, Object> dirtyFields = new LinkedHashMap<>();
        final Set<String> fieldNames = new HashSet<>();
        if (afterFields != null) {
            fieldNames.addAll(afterFields.keySet());
        } else if (beforeFields != null) {
            fieldNames.addAll(beforeFields.keySet());
        }
        for (String fieldName : fieldNames) {
            final Map<String, Object> change = new LinkedHashMap<>();
            change.put("after", afterFields == null ? null : afterFields.get(fieldName));
            dirtyFields.put(fieldName, change);
        }

        dirtyEntity.put("dirtyFields", dirtyFields);
        return dirtyEntity;
    }

    public int[] allIndexes(final int size) {
        final int[] indexes = new int[size];
        for (int i = 0; i < size; i++) {
            indexes[i] = i;
        }
        return indexes;
    }

    public Map<String, Object> buildDirtyFieldMap(
            final String[] propertyNames,
            final Object[] currentState,
            final Object[] loadedState,
            final int[] dirtyIndexes,
            final boolean isNewEntity,
            final boolean isDeletedEntity
    ) {
        final Map<String, Object> dirtyFields = new LinkedHashMap<>();
        for (final int index : dirtyIndexes) {
            final Map<String, Object> change = new LinkedHashMap<>();
            final Object afterValue = isDeletedEntity ? null : currentState[index];
            change.put("after", afterValue);
            dirtyFields.put(propertyNames[index], change);
        }
        return dirtyFields;
    }
}





















