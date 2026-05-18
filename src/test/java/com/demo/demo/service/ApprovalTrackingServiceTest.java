package com.demo.demo.service;

import com.demo.demo.entity.ApprovalRequestEntity;
import com.demo.demo.repository.ApprovalRequestRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Proxy;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Unit tests for ApprovalTrackingService.
 * Tests entity snapshot capture, change detection (INSERT/UPDATE/DELETE), and file I/O.
 */
class ApprovalTrackingServiceTest {

    private ApprovalTrackingService approvalTrackingService;
    private AtomicInteger saveAndFlushCalls;
    private AtomicReference<ApprovalRequestEntity> lastSavedEntity;

    private Path tempDir;
    private String originalUserDir;
    private final Path requestsDir = Path.of("approval-dry-runs", "requests");
    private final Path dirtyEntitiesDir = Path.of("approval-dry-runs", "dirty-entities");

    /**
     * Setup before each test. Creates isolated temp directory and initializes service.
     */
    @BeforeEach
    void setUp() throws Exception {
        originalUserDir = System.getProperty("user.dir");
        tempDir = Files.createTempDirectory("approval-tests-");
        System.setProperty("user.dir", tempDir.toString());

        saveAndFlushCalls = new AtomicInteger(0);
        lastSavedEntity = new AtomicReference<>();

        approvalTrackingService = new ApprovalTrackingService();
        setPrivateField(approvalTrackingService, "objectMapper", new ObjectMapper());
        setPrivateField(approvalTrackingService, "approvalRequestRepository", createRepositoryProxy());
    }

    /**
     * Cleanup after each test. Restores original directory and removes temp files.
     */
    @AfterEach
    void tearDown() throws IOException {
        System.setProperty("user.dir", originalUserDir);
        if (tempDir != null && Files.exists(tempDir)) {
            try (Stream<Path> walk = Files.walk(tempDir)) {
                walk.sorted((a, b) -> b.compareTo(a))
                        .forEach(path -> {
                            try {
                                Files.deleteIfExists(path);
                            } catch (IOException ignored) {
                                // Ignore best-effort cleanup errors.
                            }
                        });
            }
        }
    }

    /**
     * Test: Verify saveRequestMetadata saves entity with correct className and methodName.
     */
    @Test
    void saveRequestMetadata_savesEntity() {
        approvalTrackingService.saveRequestMetadata("ProductServiceImpl", "create");
        assertEquals(1, saveAndFlushCalls.get());
        assertNotNull(lastSavedEntity.get());
        assertEquals("ProductServiceImpl", lastSavedEntity.get().getType());
        assertEquals("create", lastSavedEntity.get().getMethodName());
    }

    @Test
    void save_Meta_Data_entry(){

    }
    /**
     * Test: Verify saveRequestPayload creates JSON file with correct content.
     */
    @Test
    void saveRequestPayload_writesRequestFile() throws IOException {
        int filesBefore = countFiles(requestsDir, "-request.json");

        approvalTrackingService.saveRequestPayload(
                "com.demo.demo.serviceImpl.ProductServiceImpl",
                "create",
                new Object[]{Map.of("name", "Laptop", "price", 999.99)}
        );

        assertTrue(Files.exists(requestsDir));
        int filesAfter = countFiles(requestsDir, "-request.json");
        assertEquals(filesBefore + 1, filesAfter);

        Path latestFile = latestFile(requestsDir, "-request.json");
        assertNotNull(latestFile);
        String content = Files.readString(latestFile);
        assertTrue(content.contains("\"className\""));
        assertTrue(content.contains("\"methodName\""));
        assertTrue(content.contains("\"requestData\""));
        assertTrue(content.contains("\"create\""));
    }

    /**
     * Test: Verify saveDirtyEntitiesPayload creates JSON file with dirty entities.
     */

    @Test
    void saveDirtyEntitiesPayload_writesDirtyEntitiesFile() throws IOException {
        int filesBefore = countFiles(dirtyEntitiesDir, "-dirty-entities.json");

        List<Map<String, Object>> dirtyEntities = List.of(
                Map.of("entity", "Product", "entityId", 1L, "dirtyFields", Map.of("name", Map.of("after", "Updated")))
        );

        approvalTrackingService.saveDirtyEntitiesPayload("ProductServiceImpl", "update", dirtyEntities);

        assertTrue(Files.exists(dirtyEntitiesDir));
        int filesAfter = countFiles(dirtyEntitiesDir, "-dirty-entities.json");
        assertEquals(filesBefore + 1, filesAfter);

        Path latestFile = latestFile(dirtyEntitiesDir, "-dirty-entities.json");
        assertNotNull(latestFile);
        String content = Files.readString(latestFile);
        assertTrue(content.contains("\"dirtyEntities\""));
        assertTrue(content.contains("\"update\""));
    }

    /**
     * Test: Verify collectEntityChanges detects INSERT, UPDATE, DELETE operations.
     */
    @Test
    void collectEntityChanges_returnsInsertUpdateDelete() {
        Map<String, Map<String, Object>> beforeSnapshot = new LinkedHashMap<>();
        beforeSnapshot.put("Product#1", entity("Product", 1L, "MANAGED", Map.of("name", "Old")));
        beforeSnapshot.put("Product#2", entity("Product", 2L, "MANAGED", Map.of("name", "DeleteMe")));

        Map<String, Map<String, Object>> afterSnapshot = new LinkedHashMap<>();
        afterSnapshot.put("Product#1", entity("Product", 1L, "MANAGED", Map.of("name", "New")));
        afterSnapshot.put("Product#3", entity("Product", 3L, "TRANSIENT", Map.of("name", "Inserted")));

        ApprovalTrackingService service = new ApprovalTrackingService() {
            @Override
            public Map<String, Map<String, Object>> captureEntitySnapshot() {
                return afterSnapshot;
            }
        };

        List<Map<String, Object>> changes = service.collectEntityChanges(beforeSnapshot);

        assertEquals(3, changes.size());
        List<String> operationTypes = changes.stream()
                .map(change -> String.valueOf(change.get("operationType")))
                .toList();
        assertTrue(operationTypes.contains("UPDATE"));
        assertTrue(operationTypes.contains("DELETE"));
        assertTrue(operationTypes.contains("INSERT"));
    }

    /**
     * Test: Verify getFields returns empty map when input is null.
     */
    @Test
    void getFields_returnsEmptyMapWhenEntityDataIsNull() {
        assertTrue(approvalTrackingService.getFields(null).isEmpty());
    }

    /**
     * Test: Verify getFields correctly extracts fields when present.
     */
    @Test
    void getFields_returnsFieldsWhenPresent() {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("fields", Map.of("name", "Test"));
        Map<String, Object> fields = approvalTrackingService.getFields(data);
        assertEquals("Test", fields.get("name"));
    }

    /**
     * Test: Verify buildCurrentFieldMap correctly pairs property names with values.
     */
    @Test
    void buildCurrentFieldMap_buildsExpectedMap() {
        Map<String, Object> fields = approvalTrackingService.buildCurrentFieldMap(
                new String[]{"name", "price"},
                new Object[]{"Phone", 450.00}
        );

        assertEquals(2, fields.size());
        assertEquals("Phone", fields.get("name"));
        assertEquals(450.00, fields.get("price"));
    }

    /**
     * Test: Verify buildCurrentFieldMap throws NullPointerException when property names are null.
     */
    @Test
    void buildCurrentFieldMap_throwsWhenPropertyNamesNull() {
        assertThrows(
                NullPointerException.class,
                () -> approvalTrackingService.buildCurrentFieldMap(null, new Object[]{})
        );
    }

    /**
     * Test: Verify hasFieldChanges returns false when values are identical.
     */
    @Test
    void hasFieldChanges_returnsFalseWhenSame() {
        Map<String, Object> beforeFields = Map.of("name", "Test");
        Map<String, Object> afterFields = Map.of("name", "Test");
        assertFalse(approvalTrackingService.hasFieldChanges(beforeFields, afterFields));
    }

    /**
     * Test: Verify hasFieldChanges returns true when values differ.
     */
    @Test
    void hasFieldChanges_returnsTrueWhenDifferent() {
        Map<String, Object> beforeFields = Map.of("name", "Old");
        Map<String, Object> afterFields = Map.of("name", "New");
        assertTrue(approvalTrackingService.hasFieldChanges(beforeFields, afterFields));
    }

    /**
     * Test: Verify buildChangeEntity constructs change object with correct fields.
     */
    @Test
    void buildChangeEntity_buildsExpectedPayload() {
        Map<String, Object> result = approvalTrackingService.buildChangeEntity(
                entity("Product", 1L, "MANAGED", Map.of("name", "AfterName")),
                "UPDATE",
                null,
                Map.of("name", "AfterName")
        );

        assertEquals("Product", result.get("entity"));
        assertEquals(1L, result.get("entityId"));
        assertEquals("UPDATE", result.get("operationType"));
        assertNotNull(result.get("dirtyFields"));
    }

    /**
     * Test: Verify allIndexes generates sequential array [0, 1, 2, ...].
     */
    @Test
    void allIndexes_returnsSequentialIndexes() {
        assertArrayEquals(new int[]{0, 1, 2, 3}, approvalTrackingService.allIndexes(4));
    }

    /**
     * Test: Verify buildDirtyFieldMap correctly identifies changed fields.
     */
    @Test
    void buildDirtyFieldMap_buildsMapForUpdatedEntity() {
        Map<String, Object> dirtyFields = approvalTrackingService.buildDirtyFieldMap(
                new String[]{"name", "price"},
                new Object[]{"Product1", 250.0},
                new Object[]{"Product1", 150.0},
                new int[]{1},
                false,
                false
        );

        assertEquals(1, dirtyFields.size());
        assertTrue(dirtyFields.containsKey("price"));
    }

    /**
     * Test: Verify buildDirtyFieldMap sets after value to null for deleted entities.
     */
    @Test
    void buildDirtyFieldMap_setsAfterNullForDeletedEntity() {
        Map<String, Object> dirtyFields = approvalTrackingService.buildDirtyFieldMap(
                new String[]{"name"},
                new Object[]{"Deleted"},
                new Object[]{"Deleted"},
                new int[]{0},
                false,
                true
        );

        @SuppressWarnings("unchecked")
        Map<String, Object> nameChange = (Map<String, Object>) dirtyFields.get("name");
        assertNotNull(nameChange);
        assertEquals(null, nameChange.get("after"));
    }

    private Map<String, Object> entity(String name, Long id, String status, Map<String, Object> fields) {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("entity", name);
        data.put("entityId", id);
        data.put("status", status);
        data.put("fields", new LinkedHashMap<>(fields));
        return data;
    }

    private ApprovalRequestRepository createRepositoryProxy() {
        InvocationHandler handler = (proxy, method, args) -> {
            if ("saveAndFlush".equals(method.getName())) {
                saveAndFlushCalls.incrementAndGet();
                if (args != null && args.length > 0 && args[0] instanceof ApprovalRequestEntity entity) {
                    lastSavedEntity.set(entity);
                    return entity;
                }
                return null;
            }
            if (Objects.equals(method.getName(), "toString")) {
                return "ApprovalRequestRepositoryProxy";
            }
            if (method.getReturnType().isPrimitive()) {
                if (boolean.class.equals(method.getReturnType())) {
                    return false;
                }
                if (char.class.equals(method.getReturnType())) {
                    return '\0';
                }
                return 0;
            }
            if (List.class.isAssignableFrom(method.getReturnType())) {
                return List.of();
            }
            return null;
        };

        return (ApprovalRequestRepository) Proxy.newProxyInstance(
                ApprovalRequestRepository.class.getClassLoader(),
                new Class[]{ApprovalRequestRepository.class},
                handler
        );
    }

    private void setPrivateField(Object target, String fieldName, Object value) throws Exception {
        Field field = target.getClass().getDeclaredField(fieldName);
        field.setAccessible(true);
        field.set(target, value);
    }

    private int countFiles(Path directory, String suffix) throws IOException {
        if (!Files.exists(directory)) {
            return 0;
        }
        try (Stream<Path> stream = Files.list(directory)) {
            return (int) stream
                    .filter(Files::isRegularFile)
                    .filter(path -> path.getFileName().toString().endsWith(suffix))
                    .count();
        }
    }

    private Path latestFile(Path directory, String suffix) throws IOException {
        if (!Files.exists(directory)) {
            return null;
        }
        try (Stream<Path> stream = Files.list(directory)) {
            return stream
                    .filter(Files::isRegularFile)
                    .filter(path -> path.getFileName().toString().endsWith(suffix))
                    .max((a, b) -> {
                        try {
                            return Files.getLastModifiedTime(a).compareTo(Files.getLastModifiedTime(b));
                        } catch (IOException e) {
                            return 0;
                        }
                    })
                    .orElse(null);
        }
    }
}