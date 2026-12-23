package in.yashNayan.Bilingsoftware.service.impl;

import in.yashNayan.Bilingsoftware.dto.request.Mutation;
import in.yashNayan.Bilingsoftware.entity.ErpRecordEntity;
import in.yashNayan.Bilingsoftware.repository.ErpRecordRepository;
import in.yashNayan.Bilingsoftware.service.ErpRecordService;
import com.fasterxml.jackson.databind.JsonNode;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.OffsetDateTime;
import java.time.Year;
import java.util.*;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ErpRecordServiceImpl implements ErpRecordService {

    private static final Set<String> MODULES = Set.of(
            "products", "customers", "suppliers", "inventory", "purchases",
            "sales", "returns", "expenses", "payments", "employees",
            "stores", "accounts", "gst", "barcode", "settings"
    );

    private final ErpRecordRepository erpRecordRepository;

    @Override
    public List<Map<String, Object>> list(String module) {
        validateModule(module);
        return erpRecordRepository.findAllByModuleKeyOrderByUpdatedAtDesc(module)
                .stream()
                .map(this::toResponse)
                .toList();
    }

    @Override
    @Transactional
    public synchronized Map<String, Object> mutate(String module, Mutation request) {
        validateModule(module);
        if (request == null || request.getAction() == null || request.getAction().isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "action is required");
        }

        String action = request.getAction().trim().toUpperCase(Locale.ROOT);
        if ("DELETE".equals(action)) {
            if (request.getId() == null || request.getId().isBlank()) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "id is required");
            }
            long deleted = erpRecordRepository.deleteByModuleKeyAndRecordKey(module, request.getId());
            return Map.of("success", true, "deleted", deleted > 0, "id", request.getId());
        }

        if (!"UPSERT".equals(action)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Supported actions: UPSERT, DELETE");
        }
        JsonNode data = request.getData();
        if (data == null || !data.isObject()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "data must be a JSON object");
        }

        String recordKey = request.getId() == null || request.getId().isBlank()
                ? ("products".equals(module) ? nextProductId() : UUID.randomUUID().toString())
                : request.getId().trim();
        if ("products".equals(module) && request.getId() != null && !request.getId().isBlank()
                && erpRecordRepository.findForUpdate(module, recordKey).isEmpty()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Product no longer exists");
        }
        OffsetDateTime now = OffsetDateTime.now();

        ErpRecordEntity entity = erpRecordRepository
                .findByModuleKeyAndRecordKey(module, recordKey)
                .orElseGet(() -> ErpRecordEntity.builder()
                        .id(UUID.randomUUID().toString())
                        .moduleKey(module)
                        .recordKey(recordKey)
                        .createdAt(now)
                        .build());

        entity.setPayload(data);
        entity.setUpdatedAt(now);
        erpRecordRepository.save(entity);

        return Map.of("success", true, "id", recordKey, "data", data);
    }

    private Map<String, Object> toResponse(ErpRecordEntity entity) {
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("id", entity.getRecordKey());
        row.put("data", entity.getPayload());
        row.put("createdAt", entity.getCreatedAt());
        row.put("updatedAt", entity.getUpdatedAt());
        return row;
    }

    private final org.springframework.jdbc.core.JdbcTemplate numbers;

    private String nextProductId() {
        String candidate;
        do {
            candidate = numbers.queryForObject("SELECT nextval('retail_product_seq')::text", String.class);
        } while (Boolean.TRUE.equals(numbers.queryForObject(
                "SELECT EXISTS(SELECT 1 FROM erp_record WHERE module_key='products' AND record_key=?)", Boolean.class, candidate)));
        return candidate;
    }

    private void validateModule(String module) {
        if (module == null || !MODULES.contains(module)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Unknown ERP module");
        }
    }
}
