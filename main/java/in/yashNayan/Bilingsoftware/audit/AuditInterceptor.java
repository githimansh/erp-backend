package in.yashNayan.Bilingsoftware.audit;

import in.yashNayan.Bilingsoftware.entity.RoleEntity;
import in.yashNayan.Bilingsoftware.entity.RolePermissionId;
import in.yashNayan.Bilingsoftware.entity.SystemAuditEventEntity;
import in.yashNayan.Bilingsoftware.entity.UserRoleEntity;
import in.yashNayan.Bilingsoftware.repository.RolePermissionRepository;
import in.yashNayan.Bilingsoftware.repository.RoleRepository;
import in.yashNayan.Bilingsoftware.repository.SystemAuditEventRepository;
import in.yashNayan.Bilingsoftware.repository.UserRoleRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.HandlerInterceptor;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;

@Component
@RequiredArgsConstructor
public class AuditInterceptor implements HandlerInterceptor {

    private final UserRoleRepository userRoleRepository;
    private final RoleRepository roleRepository;
    private final RolePermissionRepository rolePermissionRepository;
    private final SystemAuditEventRepository auditEventRepository;
    private final ObjectMapper objectMapper;

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        String path = request.getRequestURI();
        if (!path.startsWith("/api/") || path.contains("/api/erp/phase9")) return true;

        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !authentication.isAuthenticated()
                || "anonymousUser".equals(authentication.getName())) return true;

        List<UserRoleEntity> assignments = userRoleRepository.findAllByUsernameAndActiveTrue(authentication.getName());
        if (assignments.isEmpty()
                || authentication.getAuthorities().stream().anyMatch(a -> "ROLE_ADMIN".equals(a.getAuthority()))) {
            return true;
        }

        String permission = resolvePermission(path, request.getMethod());
        if (permission == null) return true;

        boolean allowed = assignments.stream().anyMatch(assignment -> {
            RoleEntity role = roleRepository.findById(assignment.getRoleCode()).orElse(null);
            return role != null && Boolean.TRUE.equals(role.getActive())
                    && rolePermissionRepository.existsById(new RolePermissionId(role.getRoleCode(), permission));
        });
        if (!allowed) throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Missing permission: " + permission);
        return true;
    }

    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response, Object handler, Exception exception) {
        String path = request.getRequestURI();
        if (!path.startsWith("/api/") || path.contains("/api/erp/phase9")) return;

        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        String username = authentication != null && authentication.isAuthenticated()
                && !"anonymousUser".equals(authentication.getName()) ? authentication.getName() : "anonymous";
        try {
            auditEventRepository.save(SystemAuditEventEntity.builder()
                    .username(username)
                    .actionType("API_REQUEST")
                    .httpMethod(request.getMethod())
                    .requestPath(path)
                    .responseStatus(response.getStatus())
                    .ipAddress(safeIp(request))
                    .entityType("HTTP")
                    .details(objectMapper.valueToTree(Map.of(
                            "queryPresent", request.getQueryString() != null,
                            "exception", exception == null ? "" : exception.getClass().getSimpleName())))
                    .createdAt(OffsetDateTime.now())
                    .build());
        } catch (Exception ignored) {
            // Audit failures must not turn a completed business request into a failed response.
        }
    }

    private String resolvePermission(String path, String method) {
        boolean write = HttpMethod.POST.matches(method);
        if (!(write || HttpMethod.GET.matches(method))) return "USER_MANAGE";
        if (path.matches(".*/(items|categories)(/.*)?")) return write ? "PRODUCT_MANAGE" : "PRODUCT_VIEW";
        if (path.matches(".*/orders(/.*)?")) return write ? "POS_CHECKOUT" : "SALES_VIEW";
        if (path.matches(".*/payments(/.*)?")) return write ? "POS_CHECKOUT" : "SALES_VIEW";
        if (path.matches(".*/dashboard(/.*)?")) return "DASHBOARD_VIEW";
        if (path.matches(".*/admin(/.*)?") || path.matches(".*/users(/.*)?")) return "USER_MANAGE";
        if (path.contains("/api/erp/")) {
            String[] parts = path.split("/");
            String module = parts.length > 5 ? parts[5] : "";
            return switch (module) {
                case "products", "categories" -> write ? "PRODUCT_MANAGE" : "PRODUCT_VIEW";
                case "customers" -> write ? "CUSTOMER_MANAGE" : "CUSTOMER_VIEW";
                case "suppliers", "purchase-workflow" -> "PURCHASE_MANAGE";
                case "pos" -> write ? "POS_CHECKOUT" : "SALES_VIEW";
                case "expenses" -> "ACCOUNTING_VIEW";
                case "phase4" -> {
                    if (path.contains("/customers")) yield write ? "CUSTOMER_MANAGE" : "CUSTOMER_VIEW";
                    if (path.contains("/gst")) yield "ACCOUNTING_VIEW";
                    yield write ? "POS_CHECKOUT" : "SALES_VIEW";
                }
                case "phase5" -> path.contains("/expenses") ? "EXPENSE_MANAGE" : "ACCOUNTING_VIEW";
                case "phase6" -> "ACCOUNTING_VIEW";
                case "phase7" -> {
                    if (path.contains("/branch-inventory")) yield "INVENTORY_MANAGE";
                    if (path.contains("/transfers") || path.contains("/stores")) yield "BRANCH_MANAGE";
                    if (path.contains("/employees")) yield "USER_MANAGE";
                    if (path.contains("/barcode")) yield "BARCODE_PRINT";
                    if (path.contains("/loyalty")) yield "LOYALTY_MANAGE";
                    yield "DASHBOARD_VIEW";
                }
                case "phase8" -> null;
                default -> null;
            };
        }
        return null;
    }

    private String safeIp(HttpServletRequest request) {
        String forwarded = request.getHeader("X-Forwarded-For");
        String ip = forwarded == null ? request.getRemoteAddr() : forwarded.split(",")[0].trim();
        return ip == null ? "" : ip.substring(0, Math.min(ip.length(), 64));
    }
}
